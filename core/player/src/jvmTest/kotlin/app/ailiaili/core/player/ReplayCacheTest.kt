package app.ailiaili.core.player

import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReplayCacheTest {
    @Test
    fun playbackReportsOnlyObservedStallSignalsAndKeepsTheFirstFrameTime() {
        val metrics = PlaybackDiagnostics()
        assertEquals(null, metrics.stall)
        metrics.stoppedAdvancing(false, 0, 8000)
        assertEquals(PlaybackStall.Unknown, metrics.stall)
        metrics.stoppedAdvancing(true, null, 8000)
        assertEquals(PlaybackStall.Buffering, metrics.stall)
        metrics.stoppedAdvancing(true, 8500, 8000)
        assertEquals(PlaybackStall.Buffering, metrics.stall)
        metrics.stoppedAdvancing(true, 8000, 8000)
        assertEquals(PlaybackStall.WaitingForData, metrics.stall)
        metrics.rendered()
        val first = checkNotNull(metrics.firstFrameMs)
        metrics.rendered()
        assertEquals(first, metrics.firstFrameMs)
        assertEquals(null, PlaybackDiagnostics().firstFrameMs)
    }

    @Test
    fun openingMeasurementFinishesBeforeWaitingForThePlayerAndPreservesEveryByte() {
        val bytes = ByteArray(192 * 1024) { it.toByte() }
        val pool = Executors.newSingleThreadExecutor()
        try {
            for (capacity in listOf(16, 128)) {
                val input = ByteArrayInputStream(bytes)
                val sampled = CountDownLatch(1)
                val positions = CopyOnWriteArrayList<Int>()
                TrackBuffer(input, bytes.size.toLong(), capacity * 1024).use { buffer ->
                    buffer.start(pool, sampleBytes = 32 * 1024) {
                        positions.add(bytes.size - input.available())
                        sampled.countDown()
                    }
                    assertTrue(sampled.await(2, TimeUnit.SECONDS))
                    val output = ByteArrayOutputStream()
                    buffer.transfer(output, capacity * 1024) { _, _, _ -> }
                    assertContentEquals(bytes, output.toByteArray())
                    assertEquals(listOf(minOf(capacity, 32) * 1024), positions.toList())
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun firstBytesReachPlayerBeforeTheReadAheadWindowIsFull() {
        val resume = CountDownLatch(1)
        val data = ByteArray(256 * 1024) { it.toByte() }
        val origin = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/media") { exchange ->
                exchange.use {
                    exchange.sendResponseHeaders(200, data.size.toLong())
                    exchange.responseBody.write(data, 0, 4096)
                    exchange.responseBody.flush()
                    resume.await(5, TimeUnit.SECONDS)
                    exchange.responseBody.write(data, 4096, data.size - 4096)
                }
            }
            start()
        }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(origin), prebufferFraction = 1.0, prime = true)
                val conn = URI(url).toURL().openConnection() as HttpURLConnection
                conn.readTimeout = 2_000
                try {
                    conn.inputStream.use { input ->
                        assertContentEquals(data.copyOfRange(0, 4096), input.readNBytes(4096))
                        resume.countDown()
                        assertContentEquals(data.copyOfRange(4096, data.size), input.readBytes())
                        val packet = checkNotNull(cache.opening(originUrl(origin))?.packet)
                        assertTrue(packet.elapsedMs >= 0)
                        assertEquals(false, packet.alternate)
                    }
                } finally {
                    resume.countDown()
                    conn.disconnect()
                }
            }
        } finally {
            resume.countDown()
            origin.stop(0)
        }
    }

    @Test
    fun seekStartsBothIndexedTracksAndSharesConnectionsWithThePlayer() {
        val opened = CountDownLatch(2)
        val ranges = CopyOnWriteArrayList<String?>()
        val bytes = indexedTrack()
        fun track() = server { range ->
            ranges += range
            when (range) {
                "bytes=0-55" -> Triple(206, "bytes 0-55/256", bytes.copyOfRange(0, 56))
                else -> {
                    opened.countDown()
                    Triple(206, "bytes 156-255/256", bytes.copyOfRange(156, 256))
                }
            }
        }
        val video = track()
        val audio = track()
        try {
            ReplayCache.open().use { cache ->
                val urls = listOf(video, audio).map { originUrl(it) }
                val wrapped = urls.map { cache.wrap(it) }
                for (url in wrapped) get(url, "bytes=0-55")
                for (url in urls) cache.prepareSeek(url, 3500)
                assertTrue(opened.await(2, TimeUnit.SECONDS))
                for (url in wrapped) assertContentEquals(bytes.copyOfRange(156, 256), get(url, "bytes=156-").third)
                for (url in urls) cache.prepareSeek(url, 2000)
                for (url in wrapped) assertContentEquals(bytes.copyOfRange(156, 256), get(url, "bytes=156-").third)
                assertEquals(listOf("bytes=0-55", "bytes=0-55", "bytes=156-", "bytes=156-"), ranges.toList())
            }
        } finally {
            video.stop(0)
            audio.stop(0)
        }
    }

    private fun indexedTrack(): ByteArray = ByteBuffer.allocate(256)
            .putInt(56).putInt(0x73696478).putInt(0).putInt(1).putInt(1000)
            .putInt(0).putInt(0).putInt(2)
            .putInt(100).putInt(2000).putInt(0)
            .putInt(100).putInt(3000).putInt(0).array()

    @Test
    fun stalledSeekIsCancelledBeforePlaybackRecoveryAndReopensOnlyTheRequestedRange() {
        val data = indexedTrack()
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        val hold = CountDownLatch(1)
        val attempts = AtomicInteger()
        val ranges = CopyOnWriteArrayList<String?>()
        val origin = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        origin.executor = executor
        origin.createContext("/media") { exchange ->
            exchange.use {
                val range = exchange.requestHeaders.getFirst("Range")
                ranges.add(range)
                val header = range == "bytes=0-55"
                if (!header && attempts.incrementAndGet() == 1) {
                    hold.await(4, TimeUnit.SECONDS)
                    return@use
                }
                val first = if (header) 0 else 156
                val last = if (header) 55 else 255
                exchange.responseHeaders.set("Content-Range", "bytes $first-$last/256")
                exchange.sendResponseHeaders(206, (last - first + 1).toLong())
                exchange.responseBody.write(data, first, last - first + 1)
            }
        }
        origin.start()
        try {
            ReplayCache.open().use { cache ->
                val source = originUrl(origin)
                val url = cache.wrap(source)
                get(url, "bytes=0-55")
                cache.prepareSeek(source, 3500)
                assertContentEquals(data.copyOfRange(156, 256), get(url, "bytes=156-").third)
                assertEquals(listOf("bytes=0-55", "bytes=156-", "bytes=156-"), ranges.toList())
            }
        } finally {
            hold.countDown()
            origin.stop(0)
            executor.shutdownNow()
        }
    }

    @Test
    fun longDashTimesAndInvalidReferencesAreHandledWithoutGuessingOffsets() {
        val header = ByteBuffer.allocate(60)
            .putInt(8).putInt(0x66747970)
            .putInt(52).putInt(0x73696478).putInt(1 shl 24).putInt(1).putInt(1000)
            .putLong(1_000).putLong(12).putInt(1)
            .putInt(40).putInt(2000).putInt(0).flip()
        val index = checkNotNull(DashIndex.parse(header, 112))
        assertNull(index.offsetAt(999))
        assertEquals(72L, index.offsetAt(1000))
        assertNull(index.offsetAt(3000))
        assertNull(DashIndex.parse(header, 111))
        assertNull(DashIndex.parse(header.putInt(48, -1), 112))
        assertNull(DashIndex.parse(header.limit(44), 112))
    }

    @Test
    fun preparesBothTracksBeforePlaybackAndContinuesThroughTheSameConnections() {
        val video = ByteArray(890_000) { (it % 127).toByte() }
        val audio = ByteArray(38_000) { (it % 43).toByte() }
        val opened = CountDownLatch(2)
        val release = CountDownLatch(1)
        val requests = CopyOnWriteArrayList<String?>()
        fun track(data: ByteArray) = server { range ->
            requests += range
            opened.countDown()
            release.await(3, TimeUnit.SECONDS)
            Triple(206, "bytes 0-${data.lastIndex}/${data.size}", data)
        }
        val first = track(video)
        val second = track(audio)
        try {
            ReplayCache.open().use { cache ->
                val (picture, audioUrl) = cache.wrapPair(originUrl(first), originUrl(second), 0.01, true, null, null)
                val sound = checkNotNull(audioUrl)
                assertTrue(opened.await(2, TimeUnit.SECONDS))
                release.countDown()
                val full = get(picture)
                assertEquals(200, full.first)
                assertNull(full.second)
                assertContentEquals(video, full.third)
                val partial = get(sound, "bytes=0-")
                assertEquals(206, partial.first)
                assertEquals("bytes 0-${audio.lastIndex}/${audio.size}", partial.second)
                assertContentEquals(audio, partial.third)
                assertContentEquals(video.copyOfRange(4000, 120000), get(picture, "bytes=4000-119999").third)
                assertContentEquals(audio, get(sound).third)
                assertEquals(listOf("bytes=0-", "bytes=0-"), requests.toList())
            }
        } finally {
            release.countDown()
            first.stop(0)
            second.stop(0)
        }
    }

    @Test
    fun fullCdnResponseWithAnExactRangeWorksWithAndWithoutPriming() {
        val data = ByteArray(91_283) { (it % 237).toByte() }
        val calls = AtomicInteger()
        val origin = server {
            calls.incrementAndGet()
            Triple(200, "bytes 0-${data.lastIndex}/${data.size}", data)
        }
        try {
            for (prime in listOf(false, true)) {
                ReplayCache.open().use { cache ->
                    val url = cache.wrap(originUrl(origin), prime = prime)
                    val result = get(url, "bytes=0-")
                    assertEquals(206, result.first)
                    assertEquals("bytes 0-${data.lastIndex}/${data.size}", result.second)
                    assertContentEquals(data, result.third)
                    assertContentEquals(data.copyOfRange(104, 116), get(url, "bytes=104-115").third)
                }
            }
            ReplayCache.open().use { cache ->
                val full = get(cache.wrap(originUrl(origin)))
                assertEquals(200, full.first)
                assertNull(full.second)
                assertContentEquals(data, full.third)
            }
            assertEquals(3, calls.get())
        } finally {
            origin.stop(0)
        }
    }

    @Test
    fun acceptsOnlyTheRequestedBytesFromNonstandardCdnReplies() {
        val data = ByteArray(8) { it.toByte() }
        val origin = server { range ->
            when (range) {
                "bytes=0-3" -> Triple(200, "bytes 0-3/8", data.copyOfRange(0, 4))
                "bytes=4-7" -> Triple(200, "bytes 4-7/8", data.copyOfRange(4, 8))
                "bytes=1-3" -> Triple(200, "bytes 0-3/8", data.copyOfRange(0, 4))
                else -> Triple(200, "bytes 0-7/8", data.copyOfRange(0, 4))
            }
        }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(origin))
                assertEquals(502, get(url).first)
                assertEquals(502, get(url, "bytes=1-3").first)
                assertContentEquals(data.copyOfRange(0, 4), get(url, "bytes=0-3").third)
                assertContentEquals(data, get(url).third)
            }
        } finally {
            origin.stop(0)
        }
    }

    @Test
    fun rejectsAnInvalidWarmResponseAndFetchesNormally() {
        val requests = AtomicInteger()
        val data = byteArrayOf(4, 5, 6, 7)
        val source = server {
            if (requests.incrementAndGet() == 1) Triple(206, "bytes 1-3/4", byteArrayOf(1, 2, 3))
            else Triple(200, null, data)
        }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(source), prime = true)
                assertContentEquals(data, get(url).third)
                assertContentEquals(data, get(url).third)
                assertEquals(2, requests.get())
            }
        } finally {
            source.stop(0)
        }
    }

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

    @Test
    fun laterPlayersReuseAnIdleConnectionWithoutSharingMediaBytes() {
        val ports = CopyOnWriteArrayList<Int>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/media") { exchange ->
                exchange.use {
                    ports.add(exchange.remoteAddress.port)
                    exchange.sendResponseHeaders(200, 1)
                    exchange.responseBody.write(ports.size)
                }
            }
            start()
        }
        try {
            repeat(2) { index ->
                ReplayCache.open().use { cache ->
                    val url = cache.wrap(originUrl(server), prime = true)
                    assertContentEquals(byteArrayOf((index + 1).toByte()), get(url).third)
                }
            }
            assertEquals(2, ports.size)
            assertEquals(ports.first(), ports.last())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun singleNodeKeepsTheSignedUrlAndDiscardsPartialBytesWhenANewConnectionWins() {
        val data = ByteArray(32 * 1024) { (it % 47).toByte() }
        fun Socket.readRequest() {
            soTimeout = 2500
            val input = getInputStream().bufferedReader()
            assertEquals("GET /video?sig=abc%2F123 HTTP/1.1", input.readLine())
            val headers = generateSequence { input.readLine()?.takeIf(String::isNotBlank) }.toList()
            assertTrue(headers.any { it.equals("Range: bytes=0-", ignoreCase = true) })
        }
        val headers = ("HTTP/1.1 206 Partial Content\r\nContent-Length: ${data.size}\r\n" +
            "Content-Range: bytes 0-${data.lastIndex}/${data.size}\r\n\r\n").encodeToByteArray()
        ServerSocket(0, 2, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 2500
            ReplayCache.open().use { cache ->
                val url = cache.wrap("http://127.0.0.1:${server.localPort}/video?sig=abc%2F123",
                    prime = true, retrySlowConnection = true)
                server.accept().use { primary ->
                    primary.readRequest()
                    primary.getOutputStream().apply {
                        write(headers)
                        write(ByteArray(4096) { -1 })
                        flush()
                    }
                    server.accept().use { retry ->
                        retry.readRequest()
                        retry.getOutputStream().apply {
                            write(headers)
                            write(data)
                            flush()
                        }
                        assertContentEquals(data, get(url).third)
                        assertTrue(try { primary.getInputStream().read() == -1 } catch (_: SocketException) { true })
                        assertContentEquals(data.copyOfRange(200, 300), get(url, "bytes=200-299").third)
                    }
                }
            }
        }
    }

    @Test
    fun stalledTracksShareOneRefreshAndReconnectToTheirOwnServerAssignedSources() {
        val release = CountDownLatch(1)
        val started = CountDownLatch(2)
        val calls = AtomicInteger()
        fun stuck() = server {
            started.countDown()
            release.await(5, TimeUnit.SECONDS)
            Triple(200, null, ByteArray(4096))
        }
        val picture = ByteArray(12288) { 2 }
        val sound = ByteArray(9216) { 3 }
        val first = stuck()
        val second = stuck()
        val videoBackup = server { Triple(200, null, picture) }
        val audioBackup = server { Triple(200, null, sound) }
        try {
            ReplayCache.open().use { cache ->
                val (video, audio) = cache.wrapPair(originUrl(first), originUrl(second), 0.01, true, null, null, true) {
                    calls.incrementAndGet()
                    mapOf(originUrl(first) to originUrl(videoBackup), originUrl(second) to originUrl(audioBackup))
                }
                assertTrue(started.await(2, TimeUnit.SECONDS))
                assertContentEquals(picture, get(video).third)
                assertContentEquals(sound, get(checkNotNull(audio)).third)
                assertEquals(1, calls.get())
            }
        } finally {
            release.countDown()
            listOf(first, second, videoBackup, audioBackup).forEach { it.stop(0) }
        }
    }

    @Test
    fun abandoningBothTracksCancelsAnInFlightLookup() {
        val ready = CountDownLatch(1)
        val done = CountDownLatch(1)
        val stop = CountDownLatch(1)
        val server = server {
            stop.await(5, TimeUnit.SECONDS)
            Triple(200, null, ByteArray(1))
        }
        try {
            ReplayCache.open().use { cache ->
                val url = originUrl(server)
                cache.wrapPair("$url?v", "$url?a", 0.01, true, null, null, true) {
                    ready.countDown()
                    try {
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        done.countDown()
                    }
                }
                assertTrue(ready.await(2, TimeUnit.SECONDS))
                cache.retain(emptySet())
                assertTrue(done.await(1, TimeUnit.SECONDS))
            }
        } finally {
            stop.countDown()
            server.stop(0)
        }
    }

    @Test
    fun unavailableNodeCanUseAFreshAddressWithoutPublishingTheErrorPage() {
        val reads = AtomicInteger()
        val payload = ByteArray(16384) { 61 }
        val offline = server { reads.incrementAndGet(); Triple(503, null, "unavailable".encodeToByteArray()) }
        val online = server { Triple(200, null, payload) }
        try {
            ReplayCache.open().use { cache ->
                val (video, _) = cache.wrapPair(originUrl(offline), null, 0.0, true, null, null, true) {
                    mapOf(originUrl(offline) to originUrl(online))
                }
                assertContentEquals(payload, get(video).third)
                assertEquals(1, reads.get())
            }
        } finally {
            offline.stop(0)
            online.stop(0)
        }
    }

    @Test
    fun healthySingleNodeUsesOneRequestAndAnInvalidResponseIsNotRaced() {
        val bytes = ByteArray(8192) { it.toByte() }
        for (valid in listOf(true, false)) {
            val requests = CopyOnWriteArrayList<String?>()
            val origin = server { range ->
                requests += range
                if (range != null && !valid) Triple(403, null, byteArrayOf(1)) else Triple(200, null, bytes)
            }
            try {
                ReplayCache.open().use { cache ->
                    val url = cache.wrap(originUrl(origin), prime = true, retrySlowConnection = true)
                    assertContentEquals(bytes, get(url).third)
                    assertEquals(if (valid) listOf("bytes=0-") else listOf("bytes=0-", null), requests.toList())
                }
            } finally {
                origin.stop(0)
            }
        }
    }

    @Test
    fun slowFirstByteUsesValidatedStandbyAndCancelsStalledConnection() {
        val bytes = byteArrayOf(10, 20, 30, 40)
        val requests = CopyOnWriteArrayList<String?>()
        val standby = server { range ->
            requests.add(range)
            if (range == "bytes=0-") Triple(206, "bytes 0-3/4", bytes)
            else Triple(206, "bytes 2-3/4", bytes.copyOfRange(2, 4))
        }
        try {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { primary ->
                primary.soTimeout = 3000
                ReplayCache.open(maxStoredOffset = 2).use { cache ->
                    val url = cache.wrap("http://127.0.0.1:${primary.localPort}/media", prime = true, standby = originUrl(standby))
                    primary.accept().use { socket ->
                        socket.soTimeout = 2000
                        val reader = socket.getInputStream().bufferedReader()
                        while (!reader.readLine().isNullOrEmpty()) Unit
                        socket.getOutputStream().apply {
                            write("HTTP/1.1 200 OK\r\nContent-Length: 4\r\n\r\n".encodeToByteArray())
                            flush()
                        }
                        assertContentEquals(bytes, get(url).third)
                        assertTrue(try { reader.read() == -1 } catch (_: SocketException) { true })
                        assertContentEquals(bytes, get(url).third)
                        assertEquals(listOf("bytes=0-", "bytes=2-3"), requests.toList())
                    }
                }
            }
        } finally {
            standby.stop(0)
        }
    }

    @Test
    fun aShortStalledPrefixCannotWinAgainstTheStandby() {
        val release = CountDownLatch(1)
        val data = ByteArray(24 * 1024) { 9 }
        val stalled = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/media") { exchange ->
                exchange.use {
                    exchange.sendResponseHeaders(200, data.size.toLong())
                    exchange.responseBody.write(ByteArray(1024))
                    exchange.responseBody.flush()
                    release.await(3, TimeUnit.SECONDS)
                    exchange.responseBody.write(ByteArray(data.size - 1024))
                }
            }
            start()
        }
        val standby = server { Triple(200, null, data) }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(stalled), prime = true, standby = originUrl(standby))
                assertContentEquals(data, get(url).third)
            }
        } finally {
            release.countDown()
            stalled.stop(0)
            standby.stop(0)
        }
    }

    @Test
    fun abandoningAnOpeningCancelsTheRequestBeforeResponseHeaders() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { primary ->
            primary.soTimeout = 3000
            ReplayCache.open().use { cache ->
                cache.wrap("http://127.0.0.1:${primary.localPort}/media", prime = true)
                primary.accept().use { socket ->
                    socket.soTimeout = 1500
                    val reader = socket.getInputStream().bufferedReader()
                    while (!reader.readLine().isNullOrEmpty()) Unit
                    cache.retain(emptySet())
                    assertTrue(try { reader.read() == -1 } catch (_: SocketException) { true })
                }
            }
        }
    }

    @Test
    fun mismatchedStandbyRangeCannotBeatAValidPrimary() {
        val release = CountDownLatch(1)
        val primary = server {
            release.await(3, TimeUnit.SECONDS)
            Triple(200, null, byteArrayOf(1, 2))
        }
        val standby = server {
            release.countDown()
            Triple(206, "bytes 1-2/3", byteArrayOf(3, 4))
        }
        try {
            ReplayCache.open().use { cache ->
                val url = cache.wrap(originUrl(primary), prime = true, standby = originUrl(standby))
                assertContentEquals(byteArrayOf(1, 2), get(url).third)
            }
        } finally {
            release.countDown()
            primary.stop(0)
            standby.stop(0)
        }
    }

    @Test
    fun rollingRangesKeepTheHeaderAndRecentBlocksAndRefillOnlyMissingBytes() {
        val block = 256 * 1024
        val requests = CopyOnWriteArrayList<String>()
        fun bytes(start: Int, end: Int) = ByteArray(end - start) { ((start + it) % 251).toByte() }
        val source = server { range ->
            requests += requireNotNull(range)
            val (first, last) = range.removePrefix("bytes=").split('-').map { it.toInt() }
            Triple(206, "bytes $first-$last/1073741824", bytes(first, last + 1))
        }
        try {
            ReplayCache.open(maxStoredOffset = 3L * block).use { cache ->
                val url = cache.wrap(originUrl(source))
                fun read(start: Int, end: Int) {
                    assertContentEquals(bytes(start, end), get(url, "bytes=$start-" + (end - 1)).third)
                }
                read(0, 3 * block)
                read(2 * block, 2 * block + 10)
                val distant = 768 * 1024 * 1024
                read(distant, distant + 65536)
                requests.clear()
                read(distant, distant + 65536)
                read(0, block)
                read(2 * block, 3 * block)
                assertTrue(requests.isEmpty())
                read(block - 10, 2 * block + 10)
                assertEquals(listOf("bytes=262144-524287"), requests.toList())
                requests.clear()
                read(3 * block - 10, 3 * block + 10)
                read(3 * block - 10, 3 * block + 10)
                assertEquals(listOf("bytes=786432-786441"), requests.toList())
            }
        } finally {
            source.stop(0)
        }
    }

    @Test
    fun concurrentReadersNeverSeeBytesFromRecycledSlots() {
        val block = 256 * 1024
        fun bytes(start: Int, end: Int) = ByteArray(end - start) { ((start + it) % 251).toByte() }
        val source = server { range ->
            val (first, last) = requireNotNull(range).removePrefix("bytes=").split('-').map { it.toInt() }
            Triple(206, "bytes $first-$last/1073741824", bytes(first, last + 1))
        }
        val workers = Executors.newFixedThreadPool(3)
        try {
            ReplayCache.open(maxStoredOffset = 2L * block).use { cache ->
                val url = cache.wrap(originUrl(source))
                val jobs = (1..3).map { i ->
                    workers.submit {
                        repeat(6) { n ->
                            val start = (1 + (n + i) % 3) * block - 183
                            val end = start + block
                            assertContentEquals(bytes(start, end), get(url, "bytes=$start-" + (end - 1)).third)
                        }
                    }
                }
                jobs.forEach { it.get(10, TimeUnit.SECONDS) }
            }
        } finally {
            workers.shutdownNow()
            source.stop(0)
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
