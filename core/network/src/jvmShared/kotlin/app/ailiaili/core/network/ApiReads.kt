package app.ailiaili.core.network

import app.ailiaili.core.model.Session
import app.ailiaili.core.model.epochMs
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

internal class ApiReads(
    private val session: () -> Session,
    private val clock: () -> Long = ::epochMs,
    private val fetch: (suspend (String, Map<String, String>) -> HttpResponse)? = null,
) {
    private data class CacheKey(
        val account: String?,
        val url: String,
        val params: Map<String, String>,
        val referer: String,
        val signed: Boolean,
    )

    private data class FlightKey(
        val session: Session,
        val url: String,
        val referer: String,
        val transportRetry: Boolean,
        val raceSlowResponse: Boolean,
        val group: Any?,
    )

    private class SigningKey(val value: String, val createdAt: Long)

    private val signingKey = AtomicReference<SigningKey?>()
    private val keyFlight = SingleFlight<Unit, SigningKey?>()
    private val requests = SingleFlight<FlightKey, String?>()
    private val cache = ShortTtlCache<CacheKey, String>(clock = clock)

    data class Resp(
        val code: Int,
        val message: String?,
        val data: JSONObject?,
        val scalar: Long? = null,
    )

    suspend fun get(
        url: String,
        params: Map<String, String>,
        sign: Boolean = false,
        referer: String = REFERER,
        bodyKey: String = "data",
        cacheTtlMs: Long = 0L,
        transportRetry: Boolean = true,
        requestSession: Session = session(),
        fresh: Boolean = false,
        requestGroup: Any? = null,
        raceSlowResponse: Boolean = false,
    ): Resp {
        val cacheKey = if (cacheTtlMs > 0) {
            CacheKey(requestSession.accountKey, url, params.toMap(), referer, sign)
        } else null
        val generation = cacheKey?.let { cache.generation(it, fresh) }
        if (cacheKey != null && !fresh) {
            cache.get(cacheKey)?.let { return parseResp(it, bodyKey) }
        }
        val group = requestGroup ?: generation ?: if (fresh) Any() else null
        var retrySignature = sign
        while (true) {
            currentCoroutineContext().ensureActive()
            val key = if (sign) signingKey(requestSession) ?: return Resp(-400, "WBI 密钥获取失败", null) else null
            val query = if (key == null) params else params.toMutableMap().apply { signParams(this, key.value) }
            val full = if (query.isEmpty()) url else url + "?" + query.entries.joinToString("&") {
                val value = if (sign) wbiEnc(it.value) else urlEncode(it.value)
                "${it.key}=$value"
            }
            val flight = FlightKey(requestSession, full, referer, transportRetry, raceSlowResponse, group)
            val raw = requests.run(flight) {
                val cookie = requestSession.cookieHeader()
                if (!raceSlowResponse) text(full, referer, transportRetry, cookie)
                else readOpening(full, referer, cookie) ?: if (transportRetry) {
                    delay(retryBackoffMs(1, kotlin.random.Random.nextDouble(-0.2, 0.2)))
                    textOnce(full, referer, cookie, ReadPriority.Recovery)
                } else null
            } ?: return Resp(-1, "网络请求失败", null)
            val response = parseResp(raw, bodyKey)
            if (retrySignature && response.code == -403) {
                signingKey.compareAndSet(key, null)
                retrySignature = false
                continue
            }
            if (cacheKey != null && response.code == 0) {
                cache.put(cacheKey, raw, cacheTtlMs, generation)
            }
            return response
        }
    }

    private suspend fun readOpening(url: String, referer: String, cookie: String): String? = coroutineScope<String?> {
        val first = async(start = CoroutineStart.LAZY) { textOnce(url, referer, cookie, ReadPriority.Playback) }
        withTimeoutOrNull(260) { first.await() }?.let { return@coroutineScope it }
        val retry = async { textOnce(url, referer, cookie, ReadPriority.Recovery) }
        try {
            select<String?> {
                first.onAwait { it ?: retry.await() }
                retry.onAwait { it ?: first.await() }
            }
        } finally {
            first.cancel()
            retry.cancel()
        }
    }

    private fun parseResp(text: String, bodyKey: String): Resp {
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return Resp(-412, "请求被拦截，请稍后重试", null)
        }
        val root = runCatching { JSONObject(trimmed) }.getOrElse { return Resp(-2, "响应解析失败", null) }
        val code = root.optInt("code", -999)
        val msg = root.optString("message").ifBlank { null }
        val data = root.opt(bodyKey)
        val obj = when (data) {
            is JSONObject -> data
            is JSONArray -> JSONObject().put("list", data)
            else -> null
        }
        val scalar = when (data) {
            is Number -> data.toLong()
            is String -> data.toLongOrNull()
            else -> null
        }
        return Resp(code, msg, obj, scalar)
    }

    suspend fun text(
        url: String,
        referer: String,
        transportRetry: Boolean = true,
        cookie: String = session().cookieHeader(),
    ): String? {
        val attempts = if (transportRetry) 3 else 1
        repeat(attempts) { attempt ->
            currentCoroutineContext().ensureActive()
            val outcome = textOnce(url, referer, cookie)
            if (outcome != null) return outcome
            if (attempt < attempts - 1) {
                delay(retryBackoffMs(attempt, kotlin.random.Random.nextDouble(-0.2, 0.2)))
            }
        }
        return null
    }

    private suspend fun textOnce(
        url: String,
        referer: String,
        cookie: String,
        priority: ReadPriority = ReadPriority.Normal,
    ): String? {
        val response = try {
            val headers = defaultHeaders(referer, cookie)
            fetch?.invoke(url, headers) ?: SharedHttp.api.read(url, headers, priority = priority)
        } catch (_: IOException) {
            return null
        }
        val body = response.bodyText
        return when {
            response.isSuccessful || body.trimStart().startsWith("{") -> body
            isTransientHttpStatus(response.code) -> null
            else -> body
        }
    }

    private fun validKey() = signingKey.get()?.takeIf { clock() - it.createdAt in 0 until 20L * 60 * 60 * 1000 }

    private suspend fun signingKey(account: Session): SigningKey? {
        validKey()?.let { return it }
        return keyFlight.run(Unit) {
            validKey()?.let { return@run it }
            val data = get("https://api.bilibili.com/x/web-interface/nav", emptyMap(), requestSession = account).data
            val images = data?.obj("wbi_img") ?: return@run null
            val img = fileNameOnly(images.str("img_url"))
            val sub = fileNameOnly(images.str("sub_url"))
            if (img.isBlank() || sub.isBlank()) return@run null
            SigningKey(mixinKey(img, sub), clock()).also(signingKey::set)
        }
    }
}
