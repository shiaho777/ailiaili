package app.ailiaili.core.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NetPolicyTest {
    @Test
    fun cancelledWaiterDoesNotLoadAgain() = runBlocking {
        val cache = SingleFlight<String, String>()
        val release = CompletableDeferred<Unit>()
        val owner = async(start = CoroutineStart.UNDISPATCHED) {
            cache.run("key") { release.await(); "loaded" }
        }
        var attempts = 0
        val waiter = launch(start = CoroutineStart.UNDISPATCHED) {
            cache.run("key") { attempts++; "loaded" }
        }
        waiter.cancel()
        waiter.join()
        release.complete(Unit)
        owner.await()
        assertEquals(0, attempts)
    }

    @Test
    fun leavingTheFirstPageDoesNotRestartTheOtherReadersRequest() = runBlocking {
        val flight = SingleFlight<String, Int>()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var count = 0
        suspend fun read() = flight.run("shared") {
            count++
            started.complete(Unit)
            release.await()
            42
        }
        val first = async { read() }
        started.await()
        val others = List(6) { async(start = CoroutineStart.UNDISPATCHED) { read() } }
        first.cancel()
        first.join()
        release.complete(Unit)
        assertEquals(List(6) { 42 }, others.map { it.await() })
        assertEquals(1, count)
        assertEquals(57, flight.run("shared") { 57 })
    }

    @Test
    fun refreshChangesTheRequestGroupAndRejectsLateCacheWrites() = runBlocking {
        val cache = ShortTtlCache<String, String>()
        val original = cache.generation("key", false)
        assertTrue(original === cache.generation("key", false))
        cache.put("key", "cached", 1000, original)
        val fresh = cache.generation("key", true)
        assertNull(cache.get("key"))
        cache.put("key", "new", 1000, fresh)
        cache.put("key", "old", 1000, original)
        assertEquals("new", cache.get("key"))
        cache.clear()
        cache.put("key", "late", 1000, fresh)
        assertNull(cache.get("key"))
    }

    @Test
    fun transientStatusOnly() {
        assertTrue(isTransientHttpStatus(500))
        assertTrue(isTransientHttpStatus(502))
        assertTrue(isTransientHttpStatus(429))
        assertTrue(isTransientHttpStatus(408))
        assertFalse(isTransientHttpStatus(200))
        assertFalse(isTransientHttpStatus(304))
        assertFalse(isTransientHttpStatus(403))
        assertFalse(isTransientHttpStatus(404))
        assertFalse(isTransientHttpStatus(412))
    }

    @Test
    fun backoffGrowsWithJitterBounds() {
        assertTrue(retryBackoffMs(0) < retryBackoffMs(1))
        assertTrue(retryBackoffMs(1) < retryBackoffMs(2))
        assertTrue(retryBackoffMs(0, 0.2) <= 360)
        assertTrue(retryBackoffMs(0, -0.2) >= 240)
    }

    @Test
    fun singleFlightMergesConcurrentCalls() = runBlocking {
        val flight = SingleFlight<String, Int>()
        val calls = AtomicInteger(0)
        val (a, b) = coroutineScope {
            val first = async {
                flight.run("k") {
                    calls.incrementAndGet()
                    delay(50)
                    42
                }
            }
            val second = async {
                delay(10)
                flight.run("k") {
                    calls.incrementAndGet()
                    99
                }
            }
            first.await() to second.await()
        }
        assertEquals(42, a)
        assertEquals(42, b)
        assertEquals(1, calls.get())
    }

    @Test
    fun singleFlightAllowsRetryAfterFailure() = runBlocking {
        val flight = SingleFlight<String, Int>()
        val result = runCatching { flight.run("k") { error("boom") } }
        assertTrue(result.isFailure)
        // 失败后不留残留：下一次调用正常执行。
        assertEquals(7, flight.run("k") { 7 })
    }

    @Test
    fun singleFlightOwnerCancellationDoesNotPoisonKey() = runBlocking {
        val flight = SingleFlight<String, Int>()
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        // 独立作用域：不能挂在 runBlocking 下，否则取消前要先等子协程。
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
        val job = scope.launch {
            flight.run("k") {
                started.complete(Unit)
                delay(10_000)
                1
            }
        }
        started.await()
        job.cancel()
        job.join()
        scope.cancel()
        // 取消路径的清理必须执行，否则该 key 的单飞永久失效。
        assertEquals(7, flight.run("k") { 7 })
    }

    @Test
    fun shortTtlCacheExpiresAndEvicts() = runBlocking {
        var now = 0L
        val cache = ShortTtlCache<String, String>(maxEntries = 2, clock = { now })
        cache.put("a", "1", ttlMs = 100)
        assertEquals("1", cache.get("a"))
        now = 101
        assertNull(cache.get("a"))
        cache.put("b", "2", ttlMs = 1000)
        cache.put("c", "3", ttlMs = 1000)
        cache.put("d", "4", ttlMs = 1000)
        // 容量 2：最老的 b 被淘汰。
        assertNull(cache.get("b"))
        assertEquals("3", cache.get("c"))
        assertEquals("4", cache.get("d"))
    }
}
