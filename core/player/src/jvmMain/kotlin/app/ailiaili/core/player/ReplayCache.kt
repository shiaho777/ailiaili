package app.ailiaili.core.player

import app.ailiaili.core.model.effectiveUserAgent
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URI
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.TreeMap
import java.util.UUID
import java.util.concurrent.Executors

internal class ReplayCache private constructor(private val server: HttpServer, private val maxStoredOffset: Long) : AutoCloseable {
    private val workers = Executors.newFixedThreadPool(6) { task ->
        Thread(task, "ailiaili-replay-cache").apply { isDaemon = true }
    }
    private val tracks = mutableMapOf<String, ReplayTrack>()

    init {
        server.executor = workers
        server.start()
    }

    fun retain(sources: Set<String>) {
        val retired = tracks.keys.filter { it !in sources }
        for (source in retired) {
            val track = tracks.remove(source) ?: continue
            server.removeContext(track.path)
            track.close()
        }
    }

    fun wrap(source: String, prebufferFraction: Double = 0.0): String {
        val uri = runCatching { URI(source) }.getOrNull() ?: return source
        if (uri.scheme !in setOf("https", "http") || uri.host.isNullOrBlank()) return source
        val track = tracks[source] ?: runCatching {
            val newTrack = ReplayTrack(uri, maxStoredOffset, prebufferFraction)
            try {
                server.createContext(newTrack.path, newTrack::handle)
            } catch (error: Exception) {
                newTrack.close()
                throw error
            }
            tracks[source] = newTrack
            newTrack
        }.getOrNull() ?: return source
        return "http://127.0.0.1:${server.address.port}${track.path}"
    }

    override fun close() {
        server.stop(0)
        workers.shutdownNow()
        tracks.values.forEach(ReplayTrack::close)
        tracks.clear()
    }

    companion object {
        fun open(maxStoredOffset: Long = 512L * 1024 * 1024): ReplayCache =
            ReplayCache(HttpServer.create(InetSocketAddress("127.0.0.1", 0), 16), maxStoredOffset)
    }
}

private data class SourceInfo(val length: Long, val contentType: String, val validator: String?)

private data class ContentRange(val first: Long, val last: Long, val size: Long)

private val contentRangePattern = Regex("bytes (\\d+)-(\\d+)/(\\d+)", RegexOption.IGNORE_CASE)
private val rangePattern = Regex("bytes=(\\d*)-(\\d*)", RegexOption.IGNORE_CASE)

private fun HttpURLConnection.hasIdentityBody(): Boolean =
    getHeaderField("Content-Encoding")?.equals("identity", ignoreCase = true) != false

private fun contentRange(value: String?): ContentRange? {
    val parts = value?.let(contentRangePattern::matchEntire)?.groupValues ?: return null
    val first = parts[1].toLongOrNull() ?: return null
    val last = parts[2].toLongOrNull() ?: return null
    val size = parts[3].toLongOrNull() ?: return null
    return ContentRange(first, last, size).takeIf { first <= last && last < size }
}

private fun requestRange(value: String?, size: Long): LongRange? {
    if (value == null) return 0L until size
    val parts = rangePattern.matchEntire(value)?.groupValues ?: return null
    if (parts[1].isEmpty()) {
        val suffix = parts[2].toLongOrNull()?.takeIf { it > 0 } ?: return null
        return (size - suffix).coerceAtLeast(0L) until size
    }
    val first = parts[1].toLongOrNull()?.takeIf { it < size } ?: return null
    val last = if (parts[2].isEmpty()) size - 1 else parts[2].toLongOrNull()?.coerceAtMost(size - 1) ?: return null
    return (first..last).takeUnless { it.isEmpty() }
}

private class ReplayTrack(
    private val origin: URI,
    private val maxStoredOffset: Long,
    private val prebufferFraction: Double,
) : AutoCloseable {
    val path = "/${UUID.randomUUID()}"
    private val lock = Any()
    private val stored = TreeMap<Long, Long>()
    private val file = Files.createTempFile("ailiaili-replay-", ".bin").let { temporary ->
        try {
            FileChannel.open(temporary, StandardOpenOption.READ, StandardOpenOption.WRITE, StandardOpenOption.DELETE_ON_CLOSE)
        } catch (error: Exception) {
            Files.deleteIfExists(temporary)
            throw error
        }
    }
    private var sourceInfo: SourceInfo? = null
    private var writable = true

    fun handle(exchange: HttpExchange) {
        try {
            if (exchange.requestURI.path != path) {
                exchange.sendResponseHeaders(404, -1)
                return
            }
            val method = exchange.requestMethod
            if (method != "GET" && method != "HEAD") {
                exchange.responseHeaders.set("Allow", "GET, HEAD")
                exchange.sendResponseHeaders(405, -1)
                return
            }
            val range = exchange.requestHeaders.getFirst("Range")
            val known = synchronized(lock) { sourceInfo.takeIf { writable } }
            val request = known?.let { requestRange(range, it.length) }
            val cachedEnd = request?.let { portion ->
                synchronized(lock) { stored.floorEntry(portion.first)?.value?.coerceAtMost(portion.last + 1) }
            }
            if (method == "GET" && known != null && request != null && cachedEnd != null && cachedEnd > request.first) {
                serveCached(exchange, range, known, request, cachedEnd)
            } else {
                proxyOrigin(exchange, method, range)
            }
        } catch (_: IOException) {
            runCatching { exchange.sendResponseHeaders(502, -1) }
        } finally {
            exchange.close()
        }
    }

    private fun proxyOrigin(exchange: HttpExchange, method: String, range: String?) {
        val upstream = open(method, range)
        try {
            val status = upstream.responseCode
            val size = upstream.contentLengthLong
            val interval = contentRange(upstream.getHeaderField("Content-Range"))
            val payload = when {
                !upstream.hasIdentityBody() -> null
                status == 206 && interval != null && (size < 0 || size == interval.last - interval.first + 1) -> interval
                status == 200 && size > 0 -> ContentRange(0, size - 1, size)
                else -> null
            }
            val cacheable = payload?.let { establishOrigin(upstream, it.size) } == true
            for (header in listOf("Accept-Ranges", "Content-Range", "Content-Type", "Content-Encoding", "Content-Length")) {
                upstream.getHeaderField(header)?.let { exchange.responseHeaders.set(header, it) }
            }
            if (method == "HEAD" || status == 204 || status == 304 || size == 0L) {
                exchange.sendResponseHeaders(status, -1)
                return
            }
            exchange.sendResponseHeaders(status, if (size > 0) size else 0)
            val body = if (status >= 400) upstream.errorStream else upstream.inputStream
            body?.use { copyUpstream(it, exchange.responseBody, payload.takeIf { cacheable }) }
        } finally {
            upstream.disconnect()
        }
    }

    private fun serveCached(exchange: HttpExchange, range: String?, known: SourceInfo, request: LongRange, cachedEnd: Long) {
        exchange.responseHeaders.set("Content-Type", known.contentType)
        exchange.responseHeaders.set("Accept-Ranges", "bytes")
        if (range != null) exchange.responseHeaders.set("Content-Range", "bytes ${request.first}-${request.last}/${known.length}")
        exchange.sendResponseHeaders(if (range == null) 200 else 206, request.last - request.first + 1)
        val output = exchange.responseBody
        val bytes = ByteArray(64 * 1024)
        var cursor = request.first
        while (cursor < cachedEnd) {
            val read = file.read(ByteBuffer.wrap(bytes, 0, minOf(bytes.size.toLong(), cachedEnd - cursor).toInt()), cursor)
            if (read <= 0) throw IOException("Replay cache ended early")
            output.write(bytes, 0, read)
            cursor += read
        }
        if (cursor > request.last) return
        output.flush()
        val upstream = open("GET", "bytes=$cursor-${request.last}")
        try {
            val interval = contentRange(upstream.getHeaderField("Content-Range"))
            val size = upstream.contentLengthLong
            if (upstream.responseCode != 206 || interval?.first != cursor || interval.last != request.last ||
                interval.size != known.length || !upstream.hasIdentityBody() ||
                (size >= 0 && size != request.last - cursor + 1) || !establishOrigin(upstream, interval.size)
            ) throw IOException("Upstream did not return the requested range")
            upstream.inputStream.use { copyUpstream(it, output, interval) }
        } finally {
            upstream.disconnect()
        }
    }

    private fun open(method: String, range: String?): HttpURLConnection = (origin.toURL().openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 5_000
        readTimeout = 8_000
        setRequestProperty("Referer", "https://www.bilibili.com/")
        setRequestProperty("User-Agent", effectiveUserAgent())
        setRequestProperty("Accept-Encoding", "identity")
        range?.let { setRequestProperty("Range", it) }
    }

    private fun establishOrigin(upstream: HttpURLConnection, size: Long): Boolean = synchronized(lock) {
        val validator = upstream.getHeaderField("ETag") ?: upstream.getHeaderField("Last-Modified")
        val previous = sourceInfo
        if (previous != null && (previous.length != size ||
                previous.validator != null && validator != null && previous.validator != validator)
        ) {
            writable = false
            stored.clear()
        }
        if (writable && previous == null) {
            sourceInfo = SourceInfo(size, upstream.contentType ?: "application/octet-stream", validator)
        }
        writable
    }

    private fun copyUpstream(input: InputStream, output: OutputStream, interval: ContentRange?) {
        val chunk = 64 * 1024
        val initial = interval?.let {
            (it.size * prebufferFraction).toLong().coerceIn(0, minOf(it.last - it.first + 1, 4L * 1024 * 1024)).toInt()
        } ?: 0
        val buffer = ByteArray(maxOf(chunk, initial))
        var position = interval?.first ?: 0L
        var priming = initial > 0
        while (true) {
            val available = interval?.let { (it.last + 1 - position).coerceAtMost(chunk.toLong()).toInt() } ?: chunk
            if (available == 0) return
            val count = if (priming) {
                priming = false
                input.readNBytes(buffer, 0, initial)
            } else input.read(buffer, 0, available)
            if (count <= 0) return
            if (interval != null && position < maxStoredOffset) {
                store(buffer, minOf(count.toLong(), maxStoredOffset - position).toInt(), position)
            }
            output.write(buffer, 0, count)
            position += count
        }
    }

    private fun store(bytes: ByteArray, count: Int, position: Long) = synchronized(lock) {
        if (!writable) return@synchronized
        try {
            val buffer = ByteBuffer.wrap(bytes, 0, count)
            var current = position
            while (buffer.hasRemaining()) {
                val written = file.write(buffer, current)
                if (written == 0) throw IOException("Replay cache write stalled")
                current += written
            }
            val previous = stored.floorEntry(position)
            val start = if (previous != null && previous.value >= position) previous.key else position
            var end = maxOf(current, stored[start] ?: current)
            var next = stored.higherEntry(start)
            while (next != null && next.key <= end) {
                end = maxOf(next.value, end)
                stored.remove(next.key)
                next = stored.higherEntry(start)
            }
            stored[start] = end
        } catch (_: IOException) {
            writable = false
            stored.clear()
        }
    }

    override fun close() {
        synchronized(lock) {
            writable = false
            stored.clear()
            runCatching { file.close() }
        }
    }
}
