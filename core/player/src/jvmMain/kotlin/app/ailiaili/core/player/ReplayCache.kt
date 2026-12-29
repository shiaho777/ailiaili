package app.ailiaili.core.player

import app.ailiaili.core.model.playbackDispatcher
import app.ailiaili.core.network.CdnPicker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import app.ailiaili.core.network.MediaRequest
import app.ailiaili.core.network.MediaResponse
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.URI
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.TreeMap
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

internal class OpeningLookup(refresh: OpeningRefresh) : AutoCloseable {
    private val users = AtomicInteger(1)
    private val request = CoroutineScope(playbackDispatcher).async(start = CoroutineStart.LAZY) {
        withTimeoutOrNull(320) { refresh() }.orEmpty()
    }

    fun attach(result: CompletableFuture<*>) {
        users.incrementAndGet()
        result.whenComplete { _, _ -> close() }
    }

    fun replacement(source: String): String? = try {
        runBlocking { request.await()[source] }
    } catch (_: Exception) {
        null
    }

    override fun close() {
        if (users.decrementAndGet() == 0) request.cancel()
    }
}

internal class ReplayCache private constructor(private val server: HttpServer, private val maxStoredOffset: Long) : AutoCloseable {
    private val workers = Executors.newFixedThreadPool(6) { task ->
        Thread(task, "ailiaili-replay-cache").apply { isDaemon = true }
    }
    private val starters = Executors.newScheduledThreadPool(4) { task ->
        Thread(task, "ailiaili-track-start").apply { isDaemon = true }
    }
    private val readers = ThreadPoolExecutor(0, 4, 15, TimeUnit.SECONDS, SynchronousQueue()) { task ->
        Thread(task, "ailiaili-track-buffer").apply { isDaemon = true }
    }
    private val tracks = mutableMapOf<String, ReplayTrack>()
    private var closed = false

    init {
        server.executor = workers
        server.start()
    }

    @Synchronized
    fun retain(sources: Set<String>) {
        val retired = tracks.keys.filter { it !in sources }
        for (source in retired) {
            val track = tracks.remove(source) ?: continue
            server.removeContext(track.path)
            track.close()
        }
    }

    @Synchronized
    fun wrapPair(
        video: String,
        audio: String?,
        prebufferFraction: Double,
        prime: Boolean,
        videoStandby: String?,
        audioStandby: String?,
        retrySlowConnection: Boolean = false,
        refresh: OpeningRefresh? = null,
    ): Pair<String, String?> {
        val opening = if (prime && audio != null && video != audio && video !in tracks && audio !in tracks) CountDownLatch(2) else null
        val lookup = if (prime && retrySlowConnection && refresh != null &&
            (video !in tracks || audio != null && audio !in tracks)
        ) OpeningLookup(refresh) else null
        return lookup.use {
            val first = wrap(video, prebufferFraction, prime, videoStandby, opening, retrySlowConnection, lookup)
            val second = audio?.let { wrap(it, prebufferFraction, prime, audioStandby, opening, retrySlowConnection, lookup, audio = true) }
            if (first == video || second == audio) opening?.countDown()
            first to second
        }
    }

    @Synchronized
    fun wrap(
        source: String,
        prebufferFraction: Double = 0.0,
        prime: Boolean = false,
        standby: String? = null,
        opening: CountDownLatch? = null,
        retrySlowConnection: Boolean = false,
        lookup: OpeningLookup? = null,
        audio: Boolean = false,
    ): String {
        if (closed) return source
        val uri = runCatching { URI(source) }.getOrNull() ?: return source
        if (uri.scheme !in setOf("https", "http") || uri.host.isNullOrBlank()) return source
        val track = tracks[source] ?: runCatching {
            val newTrack = ReplayTrack(source, maxStoredOffset, prebufferFraction, readers, audio)
            try {
                if (prime) newTrack.prime(
                    starters, standby = standby, opening = opening, retrySlowConnection = retrySlowConnection, lookup = lookup,
                )
                server.createContext(newTrack.path, newTrack::handle)
            } catch (error: Exception) {
                newTrack.close()
                throw error
            }
            tracks[source] = newTrack
            newTrack
        }.getOrNull() ?: return source
        track.prebufferFraction = prebufferFraction
        return "http://127.0.0.1:${server.address.port}${track.path}"
    }

    @Synchronized
    fun opening(source: String): MediaOpening? = tracks[source]?.opening

    @Synchronized
    fun prepareSeek(source: String?, positionMs: Long) {
        tracks[source]?.prepareSeek(positionMs, starters)
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        server.stop(0)
        workers.shutdownNow()
        starters.shutdownNow()
        readers.shutdownNow()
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

private fun MediaResponse.hasIdentityBody(): Boolean =
    header("Content-Encoding")?.equals("identity", ignoreCase = true) != false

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

private fun MediaResponse.replayStatus(range: String?): Int {
    if (status != 200) return status
    val header = header("Content-Range") ?: return status
    val interval = contentRange(header) ?: throw IOException("Invalid upstream range")
    if (!hasIdentityBody() || length != interval.last - interval.first + 1) {
        throw IOException("Inconsistent upstream length")
    }
    if (range != null && requestRange(range, interval.size) == interval.first..interval.last) return 206
    if (interval.first == 0L && interval.last == interval.size - 1) return 200
    throw IOException("Unexpected partial body")
}

private class InitialRead(val upstream: MediaResponse, val buffer: TrackBuffer)

private const val HeaderBytes = 256L * 1024

private class ReplayTrack(
    @Volatile private var origin: String,
    private val maxStoredOffset: Long,
    @Volatile var prebufferFraction: Double,
    private val readers: ExecutorService,
    private val audio: Boolean,
) : AutoCloseable {
    val opening = MediaOpening()
    val path = "/${UUID.randomUUID()}"
    private val lock = Any()
    private val stored = TreeMap<Long, Long>()
    private val slots = LinkedHashMap<Long, Long>(16, 0.75f, true)
    private val blockSize = (maxStoredOffset - HeaderBytes).coerceIn(0, HeaderBytes)
    private var allocated = HeaderBytes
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

    private val active = mutableSetOf<MediaRequest>()
    private var closed = false

    private inner class Pending(val offset: Long, standby: String?, val opening: CountDownLatch?, retrySlowConnection: Boolean) {
        val result = CompletableFuture<InitialRead?>()
        val generation = CdnPicker.measurementGeneration()
        val started = System.nanoTime()
        val primary = MediaRequest(origin, "GET", "bytes=$offset-")
        val alternate = standby?.takeIf { it != origin && offset == 0L }
        val reconnect = retrySlowConnection && offset == 0L && alternate == null
        val secondary = AtomicReference<MediaRequest?>()
        val remaining = AtomicInteger(if (alternate != null || reconnect) 2 else 1)

        fun discard() {
            primary.cancel()
            secondary.get()?.cancel()
            if (!result.complete(null)) result.thenAccept { it?.discard() }
        }
    }

    private val initial = AtomicReference<Pending?>()
    private var index: DashIndex? = null
    private var checkedHeader = 0

    fun prepareSeek(positionMs: Long, starters: ScheduledExecutorService) {
        val offset = synchronized(lock) {
            if (!writable) return
            val length = sourceInfo?.length ?: return
            val available = minOf(stored[0L] ?: 0L, HeaderBytes).toInt()
            if (index == null && available > checkedHeader) {
                val header = ByteBuffer.allocate(available)
                if (file.read(header, 0) != available) return
                index = DashIndex.parse(header.flip(), length)
                checkedHeader = available
            }
            val target = index?.offsetAt(positionMs) ?: return
            target.takeUnless { (stored.floorEntry(it)?.value ?: 0L) > it }
        }
        if (offset == null) {
            discardInitial()
        } else if (initial.get()?.offset != offset) {
            prime(starters, offset)
        }
    }

    fun prime(
        starters: ScheduledExecutorService,
        offset: Long = 0,
        standby: String? = null,
        opening: CountDownLatch? = null,
        retrySlowConnection: Boolean = false,
        lookup: OpeningLookup? = null,
    ) {
        val pending = Pending(offset, standby, opening, retrySlowConnection)
        if (pending.reconnect) lookup?.attach(pending.result)
        if (opening != null) pending.result.whenComplete { _, _ -> opening.countDown() }
        initial.getAndSet(pending)?.discard()
        fun trySecondary() {
            if (pending.result.isDone || initial.get() !== pending || pending.secondary.get() != null) return
            if (pending.alternate == null && !pending.reconnect) return
            val url = pending.alternate ?: lookup?.replacement(pending.primary.url) ?: pending.primary.url
            if (pending.result.isDone || initial.get() !== pending) return
            val sameHost = pending.reconnect && URI(url).host.equals(URI(pending.primary.url).host, true)
            val call = MediaRequest(url, "GET", "bytes=0-", independent = sameHost)
            if (pending.secondary.compareAndSet(null, call)) attempt(pending, call)
        }
        starters.execute {
            attempt(pending, pending.primary)
            if (!pending.result.isDone) trySecondary()
        }
        if (pending.alternate != null || pending.reconnect) {
            val delay = if (pending.reconnect) CdnPicker.connectionRetryDelayMs(pending.primary.url, audio)
                else CdnPicker.standbyDelayMs(pending.primary.url, audio)
            starters.schedule(::trySecondary, delay, TimeUnit.MILLISECONDS)
        }
        starters.schedule({
            if (initial.compareAndSet(pending, null)) pending.discard()
        }, if (offset == 0L) 8L else 3L, TimeUnit.SECONDS)
    }

    private fun attempt(pending: Pending, call: MediaRequest) {
        if (initial.get() !== pending || pending.result.isDone) return
        val started = System.nanoTime()
        val sample = if (pending.offset == 0L) CompletableFuture<Long>() else null
        var transportFailure = false
        val read = try {
            readStart(pending, call, sample)
        } catch (_: IOException) {
            transportFailure = true
            null
        } catch (_: Exception) {
            null
        }
        val elapsed = (System.nanoTime() - started) / 1_000_000
        if (read != null) {
            val accepted = synchronized(lock) {
                if (initial.get() !== pending || pending.result.isDone || (origin != call.url && sourceInfo != null)) {
                    false
                } else if (establishOrigin(read.upstream, read.upstream.length + pending.offset)) {
                    origin = call.url
                    pending.result.complete(read)
                } else false
            }
            if (accepted) {
                if (pending.offset == 0L && opening.packet == null) {
                    opening.packet = FirstPacket(elapsed, call !== pending.primary)
                }
                if (call === pending.primary) {
                    pending.secondary.get()?.cancel()
                } else {
                    pending.primary.cancel()
                    if (!URI(call.url).host.equals(URI(pending.primary.url).host, true) && pending.remaining.get() == 2) {
                        val waited = (System.nanoTime() - pending.started) / 1_000_000
                        CdnPicker.recordStartup(pending.primary.url, waited, false, pending.generation, overtaken = true, audio = audio)
                    }
                }
                sample?.thenAccept { completed ->
                    val readyMs = (completed - started) / 1_000_000
                    CdnPicker.recordStartup(
                        call.url, readyMs, false, pending.generation, audio = audio, setupMs = read.upstream.connectionSetupMs,
                    )
                }
            } else {
                read.discard()
            }
        } else if (pending.offset == 0L && initial.get() === pending && !pending.result.isDone) {
            if (pending.reconnect && !transportFailure && call === pending.primary && pending.secondary.get() == null) {
                pending.result.complete(null)
            }
            if (!pending.reconnect || pending.remaining.get() == 1 || pending.result.isDone) {
                CdnPicker.recordStartup(call.url, elapsed, true, pending.generation, audio = audio)
            }
        }
        if (pending.remaining.decrementAndGet() == 0) pending.result.complete(null)
    }

    private fun readStart(pending: Pending, call: MediaRequest, sample: CompletableFuture<Long>?): InitialRead? {
        val offset = pending.offset
        val opening = pending.opening
        val request = "bytes=$offset-"
        val upstream = open(call)
        var retained = false
        try {
            if (upstream.status == 408 || upstream.status in 500..599) throw IOException("Temporary media failure")
            val size = upstream.length
            val type = upstream.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
            if (type?.startsWith("text/") == true || type == "application/json") return null
            if (size <= 0 || size > Long.MAX_VALUE - offset || !upstream.hasIdentityBody()) return null
            val range = upstream.header("Content-Range")
            val length = size + offset
            when (upstream.replayStatus(request)) {
                206 -> if (contentRange(range) != ContentRange(offset, length - 1, length)) return null
                200 -> if (offset != 0L || range != null) return null
                else -> return null
            }
            val ahead = aheadBytes(ContentRange(offset, length - 1, length))
            val initialBytes = if (opening == null) ahead else maxOf(ahead, 128 * 1024)
            val buffer = TrackBuffer(upstream.input, size, initialBytes).start(
                readers, opening, pending.reconnect || pending.alternate != null,
                sampleBytes = if (audio) 32 * 1024 else 128 * 1024,
                onSample = if (sample != null) ({ sample.complete(System.nanoTime()) }) else null,
            )
            val result = InitialRead(upstream, buffer)
            retained = true
            return result
        } finally {
            if (!retained) {
                call.cancel()
                release(upstream)
            }
        }
    }

    private fun InitialRead.discard() {
        upstream.request.cancel()
        buffer.close()
        release(upstream)
    }

    private fun discardInitial() {
        initial.getAndSet(null)?.discard()
    }

    private fun takeInitial(range: String?): InitialRead? {
        val pending = initial.get() ?: return null
        if (range == null && pending.offset != 0L ||
            range != null && !range.equals("bytes=${pending.offset}-", ignoreCase = true)
        ) return null
        val read = try {
            if (pending.offset == 0L) pending.result.get()
            else pending.result.get(1_100, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            if (initial.compareAndSet(pending, null)) pending.discard()
            return null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Replay request interrupted")
        }
        return if (initial.compareAndSet(pending, null)) read else null
    }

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
            if (method == "GET") {
                val prepared = takeInitial(range)
                if (prepared != null) {
                    proxyOrigin(exchange, method, range, prepared)
                    return
                }
            }
            val known = synchronized(lock) { sourceInfo.takeIf { writable } }
            val request = known?.let { requestRange(range, it.length) }
            if (known != null && request != null && (method == "HEAD" || overlaps(request))) {
                serveCached(exchange, range, known, request)
            } else {
                proxyOrigin(exchange, method, range)
            }
        } catch (_: IOException) {
            runCatching { exchange.sendResponseHeaders(502, -1) }
        } finally {
            exchange.close()
        }
    }

    private fun proxyOrigin(exchange: HttpExchange, method: String, range: String?, prepared: InitialRead? = null) {
        val started = if (prepared == null && opening.packet == null) System.nanoTime() else 0L
        val upstream = prepared?.upstream ?: open(MediaRequest(origin, method, range))
        try {
            val status = if (prepared != null && range == null) 200 else upstream.replayStatus(range)
            val size = upstream.length
            val interval = contentRange(upstream.header("Content-Range"))
            val payload = when {
                status == 206 -> {
                    val requested = interval?.let { requestRange(range, it.size) }
                    if (interval == null || requested == null || interval.first != requested.first ||
                        interval.last > requested.last || !upstream.hasIdentityBody() ||
                        (size >= 0 && size != interval.last - interval.first + 1)
                    ) throw IOException("Invalid upstream range")
                    interval
                }
                status == 200 && size > 0 && upstream.hasIdentityBody() -> ContentRange(0, size - 1, size)
                else -> null
            }
            val cacheable = payload != null && synchronized(lock) { upstream.request.url == origin && establishOrigin(upstream, payload.size) }
            for (header in listOf("Accept-Ranges", "Content-Range", "Content-Type", "Content-Encoding", "Content-Length")) {
                if (status == 200 && header == "Content-Range") continue
                upstream.header(header)?.let { exchange.responseHeaders.set(header, it) }
            }
            if (method == "HEAD" || status == 204 || status == 304 || size == 0L) {
                exchange.sendResponseHeaders(status, -1)
                return
            }
            exchange.sendResponseHeaders(status, if (size > 0) size else 0)
            copyUpstream(upstream.input, exchange.responseBody, payload.takeIf { cacheable }, prepared?.buffer, started)
        } catch (error: Exception) {
            upstream.request.cancel()
            throw error
        } finally {
            prepared?.buffer?.close()
            release(upstream)
        }
    }

    private fun overlaps(request: LongRange): Boolean = synchronized(lock) {
        (stored.floorEntry(request.last)?.value ?: 0L) > request.first
    }

    private fun serveCached(exchange: HttpExchange, range: String?, known: SourceInfo, request: LongRange) {
        val length = request.last - request.first + 1
        exchange.responseHeaders.set("Content-Type", known.contentType)
        exchange.responseHeaders.set("Accept-Ranges", "bytes")
        if (range != null) exchange.responseHeaders.set("Content-Range", "bytes ${request.first}-${request.last}/${known.length}")
        val status = if (range == null) 200 else 206
        if (exchange.requestMethod == "HEAD") {
            exchange.responseHeaders.set("Content-Length", length.toString())
            exchange.sendResponseHeaders(status, -1)
            return
        }
        exchange.sendResponseHeaders(status, length)
        val output = exchange.responseBody
        val bytes = ByteArray(64 * 1024)
        val end = request.last + 1
        var cursor = request.first
        var gaps = 0
        while (cursor < end) {
            var next = end
            val read = synchronized(lock) {
                if (!writable) throw IOException("Replay track retired")
                val cachedEnd = minOf(stored.floorEntry(cursor)?.value ?: 0L, end)
                if (cachedEnd > cursor) {
                    val offset = fileOffset(cursor, false)
                    val count = minOf(bytes.size.toLong(), cachedEnd - cursor, contiguous(cursor)).toInt()
                    file.read(ByteBuffer.wrap(bytes, 0, count), offset).also {
                        if (it <= 0) throw IOException("Replay cache ended early")
                    }
                } else {
                    next = minOf(stored.higherKey(cursor) ?: end, end)
                    0
                }
            }
            if (read > 0) {
                output.write(bytes, 0, read)
                cursor += read
            } else {
                val until = if (++gaps >= 8) end else next
                output.flush()
                fetchRange(output, known, cursor, until - 1)
                cursor = until
            }
        }
    }

    private fun fetchRange(output: OutputStream, known: SourceInfo, start: Long, last: Long) {
        val upstream = open(MediaRequest(origin, "GET", "bytes=$start-$last", known.validator))
        try {
            val interval = contentRange(upstream.header("Content-Range"))
            val size = upstream.length
            val status = upstream.replayStatus("bytes=$start-$last")
            if (status == 200 || status == 416) {
                synchronized(lock) {
                    writable = false
                    stored.clear()
                }
                throw IOException("Replay source no longer supports this range")
            }
            if (status != 206 || interval?.first != start || interval.last != last ||
                interval.size != known.length || !upstream.hasIdentityBody() ||
                (size >= 0 && size != last - start + 1) || !establishOrigin(upstream, interval.size)
            ) throw IOException("Upstream did not return the requested range")
            copyUpstream(upstream.input, output, interval)
        } catch (error: Exception) {
            upstream.request.cancel()
            throw error
        } finally {
            release(upstream)
        }
    }

    private fun open(request: MediaRequest): MediaResponse {
        synchronized(lock) {
            if (closed) throw IOException("Replay track retired")
            active.add(request)
        }
        return try {
            request.execute()
        } catch (failure: Exception) {
            synchronized(lock) { active.remove(request) }
            throw failure
        }
    }

    private fun release(response: MediaResponse) {
        synchronized(lock) { active.remove(response.request) }
        response.close()
    }

    private fun establishOrigin(upstream: MediaResponse, size: Long): Boolean = synchronized(lock) {
        val validator = upstream.header("ETag") ?: upstream.header("Last-Modified")
        val previous = sourceInfo
        if (previous != null && (previous.length != size ||
                previous.validator != validator)
        ) {
            writable = false
            stored.clear()
        }
        if (writable && previous == null) {
            sourceInfo = SourceInfo(size, upstream.header("Content-Type") ?: "application/octet-stream", validator)
        }
        writable
    }

    private fun aheadBytes(interval: ContentRange): Int =
        minOf(interval.last - interval.first + 1, (interval.size * prebufferFraction).toLong(), 4L * 1024 * 1024).toInt()

    private fun buffer(input: InputStream, interval: ContentRange): TrackBuffer =
        TrackBuffer(input, interval.last - interval.first + 1, aheadBytes(interval)).start(readers)

    private fun copyUpstream(input: InputStream, output: OutputStream, interval: ContentRange?, prepared: TrackBuffer? = null, started: Long = 0L) {
        if (interval == null && prepared == null) {
            input.copyTo(output, 32 * 1024)
            return
        }
        (prepared ?: buffer(input, checkNotNull(interval))).use { buffer ->
            if (started != 0L && opening.packet == null) {
                opening.packet = FirstPacket((System.nanoTime() - started) / 1_000_000)
            }
            buffer.transfer(output, interval?.let(::aheadBytes) ?: 0) { bytes, count, read ->
                val position = (interval?.first ?: return@transfer) + read
                store(bytes, count, position)
            }
        }
    }

    private fun contiguous(position: Long): Long = when {
        sourceInfo!!.length <= maxStoredOffset -> maxStoredOffset - position
        position < HeaderBytes -> minOf(HeaderBytes, maxStoredOffset) - position
        blockSize == 0L -> 0L
        else -> blockSize - (position - HeaderBytes) % blockSize
    }

    private fun fileOffset(position: Long, writing: Boolean): Long {
        if (position < HeaderBytes || sourceInfo!!.length <= maxStoredOffset) return position
        val within = (position - HeaderBytes) % blockSize
        val base = position - within
        slots[base]?.let { return it + within }
        if (!writing) throw IOException("Replay slot missing")
        val slot = if (allocated <= maxStoredOffset - blockSize) {
            allocated.also { allocated += blockSize }
        } else {
            val oldest = slots.entries.first()
            val start = oldest.key
            val end = start + blockSize
            val left = stored.lowerEntry(start)
            val right = stored.lowerEntry(end)
            stored.subMap(start, true, end, false).clear()
            if (left != null && left.value > start) stored[left.key] = start
            if (right != null && right.value > end) stored[end] = right.value
            slots.remove(start)
            oldest.value
        }
        slots[base] = slot
        return slot + within
    }

    private fun store(bytes: ByteArray, count: Int, position: Long) = synchronized(lock) {
        if (!writable) return@synchronized
        try {
            val buffer = ByteBuffer.wrap(bytes, 0, count)
            while (buffer.position() < count) {
                val start = position + buffer.position()
                val length = minOf((count - buffer.position()).toLong(), contiguous(start)).toInt()
                if (length <= 0) break
                buffer.limit(buffer.position() + length)
                var offset = fileOffset(start, true)
                while (buffer.hasRemaining()) {
                    val written = file.write(buffer, offset)
                    if (written == 0) throw IOException("Replay cache write stalled")
                    offset += written
                }
                record(start, start + length)
            }
        } catch (_: IOException) {
            writable = false
            stored.clear()
        }
    }

    private fun record(position: Long, current: Long) {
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
    }

    override fun close() {
        val requests = synchronized(lock) {
            closed = true
            slots.clear()
            writable = false
            stored.clear()
            runCatching { file.close() }
            active.toList()
        }
        requests.forEach(MediaRequest::cancel)
        discardInitial()
    }
}
