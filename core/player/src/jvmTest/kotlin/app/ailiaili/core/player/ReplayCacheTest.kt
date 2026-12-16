package app.ailiaili.core.player

import com.sun.net.httpserver.HttpServer
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ReplayCacheTest {
    @Test
    fun cannotReopenTracksAfterRelease() {
        val cache = ReplayCache.open()
        val origin = "http://127.0.0.1/media"
        try {
            assertNotEquals(origin, cache.wrap(origin))
        } finally {
            cache.close()
        }
        assertEquals(origin, cache.wrap(origin))
        cache.close()
    }

    @Test
    fun onlyRequestsHolesBetweenPreviouslyReadRanges() {
        val data = ByteArray(96) { it.toByte() }
        val requests = CopyOnWriteArrayList<String>()
        val upstream = server { range ->
            val bounds = checkNotNull(range).removePrefix("bytes=").split('-')
            requests += range
            val start = bounds.first().toInt()
            val end = bounds.last().toInt()
            Triple(206, "bytes $start-$end/96", data.copyOfRange(start, end + 1))
        }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(upstream))
                for (range in listOf("bytes=16-31", "bytes=48-63", "bytes=80-95")) get(url, range)
                requests.clear()
                assertContentEquals(data, get(url, "bytes=0-95").third)
                assertContentEquals(data, get(url).third)
                assertEquals(listOf("bytes=0-15", "bytes=32-47", "bytes=64-79"), requests.toList())
            }
        } finally {
            upstream.stop(0)
        }
    }

    @Test
    fun malformedPartialReplyIsNotPublishedOrCached() {
        val upstream = server { Triple(206, "bytes 6-8/12", byteArrayOf(1, 2, 3)) }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(upstream))
                assertEquals(502, get(url, "bytes=0-2").first)
                assertEquals(206, get(url, "bytes=6-8").first)
            }
        } finally {
            upstream.stop(0)
        }
    }

    @Test
    fun cachedLengthRemainsAvailableToHeadWhenDisconnected() {
        val upstream = server { Triple(200, null, byteArrayOf(7, 8, 9)) }
        ReplayCache.open().use { cache ->
            val url = cache.wrap(originUrl(upstream))
            try {
                assertEquals(200, get(url).first)
            } finally {
                upstream.stop(0)
            }
            val head = URI(url).toURL().openConnection() as HttpURLConnection
            try {
                head.requestMethod = "HEAD"
                head.readTimeout = 2000
                assertEquals(200, head.responseCode)
                assertEquals(3L, head.contentLengthLong)
            } finally {
                head.disconnect()
            }
        }
    }

    @Test
    fun replaysFullyCachedBytesAndFetchesOnlyAnUncachedRemainder() {
        val data = ByteArray(256) { it.toByte() }
        val requests = CopyOnWriteArrayList<String>()
        val upstream = server { range ->
            requests += range.orEmpty()
            val bounds = range!!.removePrefix("bytes=").split('-')
            val first = bounds[0].toInt()
            val last = bounds[1].toIntOrNull() ?: data.lastIndex
            val bytes = data.copyOfRange(first, last + 1)
            Triple(206, "bytes $first-$last/${data.size}", bytes)
        }
        try {
            ReplayCache.open().use { cache ->
                val origin = originUrl(upstream)
                val url = cache.wrap(origin)
                assertNotEquals(origin, url)
                assertEquals(url, cache.wrap(origin))
                assertContentEquals(data.copyOfRange(24, 96), get(url, "bytes=24-95").third)
                assertContentEquals(data.copyOfRange(64, 80), get(url, "bytes=64-79").third)
                val (status, header, body) = get(url, "bytes=80-")
                assertEquals(206, status)
                assertEquals("bytes 80-255/256", header)
                assertContentEquals(data.copyOfRange(80, 256), body)
                assertContentEquals(data.copyOfRange(248, 256), get(url, "bytes=-8").third)
                assertEquals(listOf("bytes=24-95", "bytes=96-255"), requests.toList())
                cache.retain(emptySet())
                assertEquals(404, get(url, "bytes=64-79").first)
                assertNotEquals(url, cache.wrap(origin))
            }
        } finally {
            upstream.stop(0)
        }
    }

    @Test
    fun fullOriginResponseCanBeReadAsARangeAfterOriginCloses() {
        val data = byteArrayOf(6, 10, 12, 17, 20)
        val upstream = server { Triple(200, null, data) }
        ReplayCache.open().use { cache ->
            val url = cache.wrap(originUrl(upstream))
            try {
                assertContentEquals(data, get(url).third)
            } finally {
                upstream.stop(0)
            }
            val (status, header, body) = get(url, "bytes=1-2")
            assertEquals(206, status)
            assertEquals("bytes 1-2/5", header)
            assertContentEquals(byteArrayOf(10, 12), body)
        }
    }

    private fun server(reply: (String?) -> Triple<Int, String?, ByteArray>): HttpServer =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/media") { exchange ->
                try {
                    val (status, range, body) = reply(exchange.requestHeaders.getFirst("Range"))
                    if (range != null) exchange.responseHeaders.set("Content-Range", range)
                    exchange.sendResponseHeaders(status, body.size.toLong())
                    exchange.responseBody.write(body)
                } finally {
                    exchange.close()
                }
            }
            start()
        }

    private fun originUrl(server: HttpServer) = "http://127.0.0.1:${server.address.port}/media"

    private fun get(url: String, range: String? = null): Triple<Int, String?, ByteArray> {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.connectTimeout = 2_000
        conn.readTimeout = 2_000
        range?.let { conn.setRequestProperty("Range", it) }
        return try {
            val status = conn.responseCode
            val stream = if (status < 400) conn.inputStream else conn.errorStream
            Triple(status, conn.getHeaderField("Content-Range"), stream?.use { it.readBytes() } ?: byteArrayOf())
        } finally {
            conn.disconnect()
        }
    }
}
