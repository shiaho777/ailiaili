package app.ailiaili.core.network

import app.ailiaili.core.model.PathLocks
import app.ailiaili.core.model.proxyProvider
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CancellationException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DownloadTransferTest {
    @Test
    fun cancellingAnActiveReadStopsAllRetriesAndKeepsTheDestination() {
        val dir = Files.createTempDirectory("download-cancel").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = AtomicInteger()
        val control = DownloadCancellation()
        server.createContext("/") { exchange ->
            exchange.use {
                requests.incrementAndGet()
                control.cancel()
                it.sendResponseHeaders(503, -1)
            }
        }
        server.start()
        try {
            val target = dir.resolve("video").apply { writeText("previous") }
            val url = "http://127.0.0.1:${server.address.port}/video"
            assertFailsWith<CancellationException> {
                HttpEngine(1500, 1500).downloadTo(url, emptyMap(), target.path, control) { _, _ -> }
            }
            assertEquals(1, requests.get())
            assertEquals("previous", target.readText())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun lostValidatorRestartsInsteadOfSplicingDifferentVersions() {
        val dir = Files.createTempDirectory("download-validator").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<String>()
        server.createContext("/") { exchange ->
            exchange.use {
                val range = it.requestHeaders.getFirst("Range").orEmpty()
                requests += range
                if (range.isNotEmpty()) {
                    it.responseHeaders.add("Content-Range", "bytes 3-5/6")
                    it.sendResponseHeaders(206, 3)
                    it.responseBody.write("456".toByteArray())
                } else {
                    it.sendResponseHeaders(200, 6)
                    it.responseBody.write("123456".toByteArray())
                }
            }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/video"
            dir.resolve("video.part").writeText("abc")
            dir.resolve("video.part.meta").writeText("$url\n6\n\"v1\"")
            val target = dir.resolve("video")
            HttpEngine(1500, 1500).downloadTo(url, emptyMap(), target.path) { _, _ -> }
            assertEquals(listOf("bytes=3-", ""), requests.toList())
            assertEquals("123456", target.readText())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun interruptedResponseResumesAtTheLastWrittenByte() {
        val dir = Files.createTempDirectory("download-interrupted").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<Pair<String?, String?>>()
        server.createContext("/") { exchange ->
            exchange.use {
                val range = it.requestHeaders.getFirst("Range")
                requests += range to it.requestHeaders.getFirst("If-Range")
                it.responseHeaders.add("ETag", "\"v1\"")
                if (range == null) {
                    it.responseHeaders.add("Connection", "close")
                    it.sendResponseHeaders(200, 6)
                    it.responseBody.write("abc".toByteArray())
                    it.responseBody.flush()
                } else {
                    it.responseHeaders.add("Content-Range", "bytes 3-5/6")
                    it.sendResponseHeaders(206, 3)
                    it.responseBody.write("def".toByteArray())
                }
            }
        }
        server.start()
        try {
            val target = dir.resolve("video")
            val url = "http://127.0.0.1:${server.address.port}/video"
            HttpEngine(2000, 1000).downloadTo(url, emptyMap(), target.path) { _, _ -> }
            assertEquals("abcdef", target.readText())
            assertEquals(listOf<Pair<String?, String?>>(null to null, "bytes=3-" to "\"v1\""), requests.toList())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun retryBudgetDoesNotApplyToPermanentFailuresOrWrites() {
        val dir = Files.createTempDirectory("download-budget").toFile()
        val calls = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val path = it.requestURI.path
                calls += path
                if (path == "/later") it.responseHeaders.add("Retry-After", "60")
                it.sendResponseHeaders(if (path == "/missing") 404 else 503, -1)
            }
        }
        server.start()
        try {
            val root = "http://127.0.0.1:${server.address.port}"
            val target = dir.resolve("video").apply { writeText("old") }
            val engine = HttpEngine(1500, 1500)
            for (path in listOf("missing", "busy", "later")) {
                assertFailsWith<IllegalStateException> {
                    engine.downloadTo("$root/$path", emptyMap(), target.path) { _, _ -> }
                }
            }
            assertEquals(503, engine.postJson("$root/write", "{}", emptyMap()).code)
            assertEquals(listOf("/missing", "/busy", "/busy", "/busy", "/later", "/write"), calls.toList())
            assertEquals("old", target.readText())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun apiAndDownloadsSwitchProxyTogether() {
        fun endpoint(body: String) = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                exchange.use {
                    val bytes = body.toByteArray()
                    it.sendResponseHeaders(200, bytes.size.toLong())
                    it.responseBody.write(bytes)
                }
            }
            start()
        }
        val previous = proxyProvider
        val dir = Files.createTempDirectory("proxy-switch").toFile()
        val direct = endpoint("direct")
        val proxy = endpoint("proxy")
        try {
            val engine = HttpEngine(3000, 3000)
            val url = "http://127.0.0.1:${direct.address.port}/file"
            for ((index, expected) in listOf("direct", "proxy", "direct").withIndex()) {
                proxyProvider = { if (expected == "proxy") "127.0.0.1:${proxy.address.port}" else "" }
                val target = dir.resolve("video-$index")
                engine.downloadTo(url, emptyMap(), target.path) { _, _ -> }
                assertEquals(expected, target.readText())
                assertEquals(expected, engine.execute("GET", url, emptyMap(), null, null, null).bodyText)
            }
        } finally {
            proxyProvider = previous
            proxy.stop(0)
            direct.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun targetLocksAreReleasedAfterFailuresAndSerializeConcurrentWriters() {
        val targets = PathLocks()
        repeat(10000) { index -> targets.withLock("video-$index") { assertEquals(1, targets.size) } }
        assertFailsWith<IllegalStateException> { targets.withLock("broken") { error("interrupted") } }
        assertEquals(0, targets.size)
        val pool = Executors.newFixedThreadPool(8)
        val inside = AtomicInteger()
        try {
            val writes = List(500) {
                pool.submit {
                    targets.withLock("video") {
                        assertEquals(1, inside.incrementAndGet())
                        Thread.yield()
                        assertEquals(0, inside.decrementAndGet())
                    }
                }
            }
            writes.forEach { it.get(5, TimeUnit.SECONDS) }
            assertEquals(0, targets.size)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun wrongLengthRestartsWithoutAppendingAndInvalidFullResponsePreservesDestination() {
        val tmp = Files.createTempDirectory("download-length").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<String>()
        server.createContext("/file") { exchange ->
            exchange.use {
                val range = it.requestHeaders.getFirst("Range").orEmpty()
                requests += range
                if (range.isNotEmpty()) {
                    it.responseHeaders.add("Content-Range", "bytes 3-5/6")
                    it.sendResponseHeaders(206, 2)
                    it.responseBody.write("xy".toByteArray())
                } else {
                    it.sendResponseHeaders(200, 6)
                    it.responseBody.write("abcdef".toByteArray())
                }
            }
        }
        server.createContext("/invalid") { exchange ->
            exchange.use {
                it.responseHeaders.add("Content-Range", "bytes 3-5/6")
                it.sendResponseHeaders(200, 3)
                it.responseBody.write("def".toByteArray())
            }
        }
        server.start()
        try {
            val root = "http://127.0.0.1:${server.address.port}"
            val file = tmp.resolve("video")
            tmp.resolve("video.part").writeText("old")
            tmp.resolve("video.part.meta").writeText("$root/file\n6\n")
            val engine = HttpEngine(3000, 3000)
            engine.downloadTo("$root/file", emptyMap(), file.path) { _, _ -> }
            assertEquals(listOf("bytes=3-", ""), requests.toList())
            assertEquals("abcdef", file.readText())
            assertFailsWith<IllegalStateException> {
                engine.downloadTo("$root/invalid", emptyMap(), file.path) { _, _ -> }
            }
            assertEquals("abcdef", file.readText())
        } finally {
            server.stop(0)
            tmp.deleteRecursively()
        }
    }

    @Test
    fun renewedSignatureKeepsThePrefixWhenTheResourceAndValidatorMatch() {
        val tmp = Files.createTempDirectory("ailiaili-signed-url").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<Pair<String?, String?>>()
        server.createContext("/video") { exchange ->
            try {
                requests += exchange.requestHeaders.getFirst("Range") to exchange.requestHeaders.getFirst("If-Range")
                exchange.responseHeaders.add("ETag", "\"same-media\"")
                exchange.responseHeaders.add("Content-Range", "bytes 3-5/6")
                exchange.sendResponseHeaders(206, 3)
                exchange.responseBody.use { it.write("def".toByteArray()) }
            } finally {
                exchange.close()
            }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/video"
            tmp.resolve("video.m4s.part").writeText("abc")
            tmp.resolve("video.m4s.part.meta").writeText("$url?sign=old\n6\n\"same-media\"")
            val destination = tmp.resolve("video.m4s")
            HttpEngine(3_000, 3_000).downloadTo("$url?sign=new", emptyMap(), destination.absolutePath) { _, _ -> }
            assertEquals(listOf<Pair<String?, String?>>("bytes=3-" to "\"same-media\""), requests.toList())
            assertEquals("abcdef", destination.readText())
        } finally {
            server.stop(0)
            tmp.deleteRecursively()
        }
    }

    @Test
    fun rejectsMismatchedRangesAndSafelyRestarts() {
        val data = ByteArray(128 * 1024) { (it * 7).toByte() }
        val requests = CopyOnWriteArrayList<String>()
        val tmp = Files.createTempDirectory("ailiaili-transfer").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/video") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range").orEmpty()
            requests += range
            try {
                if (range.isNotEmpty()) exchange.responseHeaders.add("Content-Range", "bytes 1-100/999")
                exchange.responseHeaders.add("ETag", "\"fixture\"")
                exchange.sendResponseHeaders(if (range.isEmpty()) 200 else 206, data.size.toLong())
                exchange.responseBody.use { it.write(data) }
            } finally {
                exchange.close()
            }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/video"
            val destination = tmp.resolve("video.m4s")
            val engine = HttpEngine(3_000, 3_000)
            val control = DownloadCancellation()
            assertFailsWith<CancellationException> {
                engine.downloadTo(url, emptyMap(), destination.absolutePath, control) { done, _ ->
                    if (done > 0) {
                        control.cancel()
                        control.check()
                    }
                }
            }
            val partial = tmp.resolve("video.m4s.part").length()
            engine.downloadTo(url, emptyMap(), destination.absolutePath) { _, _ -> }
            assertEquals(listOf("", "bytes=$partial-", ""), requests)
            assertContentEquals(data, destination.readBytes())
        } finally {
            server.stop(0)
            tmp.deleteRecursively()
        }
    }
}
