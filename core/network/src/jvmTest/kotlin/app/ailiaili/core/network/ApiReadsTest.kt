package app.ailiaili.core.network

import app.ailiaili.core.model.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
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
