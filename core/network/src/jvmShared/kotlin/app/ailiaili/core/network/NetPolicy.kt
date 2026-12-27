package app.ailiaili.core.network

import app.ailiaili.core.model.epochMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 传输层瞬时失败才值得重试：连接抖动、网关 5xx、限流 429。
 * B 站业务错误码（-412 风控 / -101 未登录等）重试只会更糟，一律不重试。
 */
fun isTransientHttpStatus(code: Int): Boolean =
    code == 408 || code == 429 || code in 500..599

/** 指数退避：300ms → 900ms，带 ±20% 抖动防止同步重试风暴。 */
fun retryBackoffMs(attempt: Int, jitter: Double = 0.0): Long {
    val base = when (attempt) {
        0 -> 300L
        1 -> 900L
        else -> 2_000L
    }
    val factor = 1.0 + jitter.coerceIn(-0.2, 0.2)
    return (base * factor).toLong().coerceAtLeast(50L)
}

class SingleFlight<K : Any, V> {
    private class Flight<V>(val request: Deferred<V>, var readers: Int = 0)

    private val inFlight = HashMap<K, Flight<V>>()

    suspend fun run(key: K, load: suspend () -> V): V {
        val context = currentCoroutineContext()
        context.ensureActive()
        val flight = synchronized(inFlight) {
            val existing = inFlight[key]?.takeUnless { it.request.isCompleted }
            val next = existing ?: Flight(
                CoroutineScope(context.minusKey(Job)).async(start = CoroutineStart.LAZY) { load() }
            ).also { inFlight[key] = it }
            next.readers++
            next
        }
        return try {
            flight.request.await()
        } finally {
            val last = synchronized(inFlight) {
                flight.readers--
                if (flight.readers == 0 && inFlight[key] === flight) inFlight.remove(key)
                flight.readers == 0
            }
            if (last) flight.request.cancel()
        }
    }
}

/**
 * 只读接口的小容量 TTL 缓存。只存成功值；过期条目写入时顺手清理。
 * 与数据层 TtlCache 同一语义，放在网络层供客户端内部使用（不反向依赖数据层）。
 */
class ShortTtlCache<K : Any, V : Any>(
    private val maxEntries: Int = 96,
    private val clock: () -> Long = ::epochMs,
) {
    private data class Entry<V>(val value: V, val expireAt: Long)

    private val lock = Mutex()
    private val entries = LinkedHashMap<K, Entry<V>>()
    private val generations = LinkedHashMap<K, Any>()

    internal suspend fun generation(key: K, fresh: Boolean): Any = lock.withLock {
        if (fresh) {
            entries.remove(key)
            generations.remove(key)
        }
        val token = generations.getOrPut(key) { Any() }
        if (generations.size > maxEntries) generations.remove(generations.keys.first())
        token
    }

    suspend fun get(key: K): V? = lock.withLock {
        val hit = entries[key] ?: return@withLock null
        if (clock() < hit.expireAt) hit.value else {
            entries.remove(key)
            null
        }
    }

    suspend fun put(key: K, value: V, ttlMs: Long, generation: Any? = null) {
        val now = clock()
        lock.withLock {
            if (generation != null && generations[key] !== generation) return
            entries.keys.removeAll { k -> entries[k]?.let { now >= it.expireAt } ?: true }
            entries.remove(key)
            entries[key] = Entry(value, now + ttlMs)
            while (entries.size > maxEntries) {
                val oldest = entries.keys.firstOrNull() ?: break
                entries.remove(oldest)
            }
        }
    }

    suspend fun clear() {
        lock.withLock {
            entries.clear()
            generations.clear()
        }
    }
}
