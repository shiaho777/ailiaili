package app.ailiaili.core.network

import app.ailiaili.core.model.Session
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ApiReadsTest {
    private val guest = Session()
    private val nav = """{"code":0,"data":{"wbi_img":{"img_url":"a.png","sub_url":"b.png"}}}"""
    private fun json(body: String, status: Int = 200) = HttpResponse(status, body.encodeToByteArray(), emptyMap())
    private fun ok(value: Int) = json("""{"code":0,"data":$value}""")

    @Test
    fun openingCanBypassABusyApiQueueAndRecoverOnAFreshConnection() = runBlocking {
        val capacity = sharedHttpClient.dispatcher.maxRequestsPerHost
        val busy = CountDownLatch(capacity)
        val release = CountDownLatch(1)
        val workers = Executors.newCachedThreadPool()
        val ports = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = workers
            createContext("/") { exchange ->
                exchange.use {
                    if (exchange.requestURI.path == "/busy") {
                        busy.countDown()
                        release.await(10, TimeUnit.SECONDS)
                    } else {
                        ports.add(exchange.remoteAddress.port)
                    }
                    val retry = exchange.requestURI.path == "/retry" && ports.size == 2
                    val body = if (retry) "busy".encodeToByteArray() else ok(42).body
                    exchange.sendResponseHeaders(if (retry) 503 else 200, body.size.toLong())
                    exchange.responseBody.write(body)
                }
            }
            start()
        }
        val url = "http://127.0.0.1:${server.address.port}"
        val background = List(capacity) { async(start = CoroutineStart.UNDISPATCHED) {
            SharedHttp.api.read("$url/busy", emptyMap())
        } }
        try {
            assertTrue(busy.await(5, TimeUnit.SECONDS))
            val reads = ApiReads({ guest })
            withTimeout(3000) {
                for (path in listOf("fast", "retry")) {
                    assertEquals(42L, reads.get("$url/$path", emptyMap(), transportRetry = false, raceSlowResponse = true).scalar)
                }
            }
            assertEquals(3, ports.size)
            assertEquals(ports[0], ports[1])
            assertTrue(ports[2] != ports[1])
        } finally {
            release.countDown()
            background.forEach { it.cancel() }
            server.stop(0)
            workers.shutdownNow()
        }
    }

    @Test
    fun delayedPlaybackAddressSharesOneRetryAndCancelsTheSlowerRequest() = runBlocking {
        var calls = 0
        val cancelled = CompletableDeferred<Unit>()
        val reads = ApiReads({ guest }) { _, _ ->
            if (++calls == 1) {
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
            ok(42)
        }
        suspend fun load() = reads.get("play", emptyMap(), transportRetry = false, raceSlowResponse = true).scalar
        val first = async { load() }
        val duplicate = async { load() }
        assertEquals(42L, first.await())
        assertEquals(42L, duplicate.await())
        assertTrue(cancelled.isCompleted)
        assertEquals(2, calls)
        assertEquals(42L, load())
        assertEquals(3, calls)
    }

    @Test
    fun playbackDeadlineIncludesTimeSpentStartingTheRequest() = runBlocking {
        val calls = AtomicInteger()
        val retryStarted = CountDownLatch(1)
        val reads = ApiReads({ guest }) { _, _ ->
            if (calls.incrementAndGet() == 1) {
                if (retryStarted.await(3, TimeUnit.SECONDS)) json("busy", 503) else ok(1)
            } else {
                retryStarted.countDown()
                ok(42)
            }
        }
        val response = withContext(Dispatchers.IO) {
            reads.get("play", emptyMap(), transportRetry = false, raceSlowResponse = true)
        }
        assertEquals(42L, response.scalar)
        assertEquals(2, calls.get())
    }

    @Test
    fun transientPlaybackFailureCannotCancelAnAlreadyRunningRetry() = runBlocking {
        val retryStarted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val reads = ApiReads({ guest }) { _, _ ->
            when (++calls) {
                1 -> {
                    retryStarted.await()
                    json("busy", 503)
                }
                2 -> {
                    retryStarted.complete(Unit)
                    release.await()
                    ok(42)
                }
                else -> json("""{"code":-412}""", 503)
            }
        }
        suspend fun load() = reads.get("play", emptyMap(), transportRetry = false, raceSlowResponse = true)
        val waiting = async { load() }
        retryStarted.await()
        kotlinx.coroutines.yield()
        release.complete(Unit)
        assertEquals(42L, waiting.await().scalar)
        assertEquals(-412, load().code)
        assertEquals(3, calls)
    }

    @Test
    fun cacheSeparatesParametersAccountsAndReferers() = runBlocking {
        var user = guest
        var count = 0
        val reads = ApiReads({ user }) { _, _ -> ok(++count) }
        suspend fun lookup(params: Map<String, String>, from: String = "site") =
            reads.get("test", params, referer = from, cacheTtlMs = 60000).scalar
        val separate = mapOf("a" to "x", "b" to "y")
        assertEquals(1L, lookup(separate))
        assertEquals(1L, lookup(separate.toList().reversed().toMap()))
        assertEquals(2L, lookup(mapOf("a" to "x&b=y")))
        assertEquals(3L, lookup(separate, "other"))
        user = Session(sessData = "synthetic")
        assertEquals(4L, lookup(separate))
        user = Session(sessData = "another")
        assertEquals(5L, lookup(separate))
    }

    @Test
    fun cacheHitNeedsNoSignatureAndForbiddenResponseRetriesOnce() = runBlocking {
        var now = 0L
        var keys = 0
        var requests = 0
        val reads = ApiReads({ guest }, { now }) { url, _ ->
            if (url.endsWith("/nav")) {
                keys++
                json(nav)
            } else {
                assertTrue("w_rid=" in url)
                if (++requests == 2) ok(42) else json("""{"code":-403}""")
            }
        }
        suspend fun read(fresh: Boolean) = reads.get(
            "test", emptyMap(), sign = true, fresh = fresh, cacheTtlMs = 86_400_000,
        )
        assertEquals(42L, read(false).scalar)
        now = 75_000_000
        assertEquals(42L, read(false).scalar)
        assertEquals(2, keys)
        assertEquals(-403, read(true).code)
        assertEquals(4, keys)
        assertEquals(4, requests)
    }

    @Test
    fun refreshWinsEvenWhenInitialResponseArrivesLast() = runBlocking {
        var count = 0
        val release = CompletableDeferred<Unit>()
        val reads = ApiReads({ guest }) { _, _ ->
            val id = ++count
            if (id == 1) release.await()
            ok(id)
        }
        suspend fun load(fresh: Boolean = false) = reads.get("test", emptyMap(), fresh = fresh, cacheTtlMs = 60000).scalar
        val first = async(start = CoroutineStart.UNDISPATCHED) { load() }
        val second = async(start = CoroutineStart.UNDISPATCHED) { load() }
        val refresh = async(start = CoroutineStart.UNDISPATCHED) { load(true) }
        release.complete(Unit)
        assertEquals(2L, refresh.await())
        assertEquals(1L, first.await())
        assertEquals(1L, second.await())
        assertEquals(2L, load())
        assertEquals(2, count)
    }

    @Test
    fun realtimeReadsDoNotInheritAnotherCallersRetries() = runBlocking {
        var count = 0
        val release = CompletableDeferred<Unit>()
        val reads = ApiReads({ guest }) { _, _ ->
            if (++count == 1) {
                release.await()
                ok(1)
            } else json("busy", 503)
        }
        val normal = async(start = CoroutineStart.UNDISPATCHED) { reads.get("test", emptyMap()) }
        val live = async(start = CoroutineStart.UNDISPATCHED) { reads.get("test", emptyMap(), transportRetry = false) }
        release.complete(Unit)
        assertEquals(-1, live.await().code)
        assertEquals(1L, normal.await().scalar)
        assertEquals(2, count)
    }

    @Test
    fun cancellationAndBusinessErrorsNeverTriggerTransportRetry() = runBlocking {
        var count = 0
        val reads = ApiReads({ guest }) { _, _ ->
            if (++count == 1) throw CancellationException()
            json("""{"code":-412}""", 503)
        }
        assertFailsWith<CancellationException> { reads.get("test", emptyMap()) }
        assertEquals(-412, reads.get("test", emptyMap()).code)
        assertEquals(2, count)
    }
}
