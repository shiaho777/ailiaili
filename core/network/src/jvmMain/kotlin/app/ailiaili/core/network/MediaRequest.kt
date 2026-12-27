package app.ailiaili.core.network

import app.ailiaili.core.model.effectiveUserAgent
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

private val mediaClient by lazy {
    sharedHttpClient.newBuilder()
        .followSslRedirects(false)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
}

private val warmClient by lazy {
    mediaClient.newBuilder().followRedirects(false).callTimeout(1, TimeUnit.SECONDS).build()
}

private fun mediaRequest(url: String, method: String) = Request.Builder()
    .url(url)
    .method(method, null)
    .header("Referer", "https://www.bilibili.com/")
    .header("User-Agent", effectiveUserAgent())
    .header("Accept-Encoding", "identity")

internal actual suspend fun warmMediaConnection(url: String) = suspendCancellableCoroutine<Unit> { continuation ->
    val call = warmClient.newCall(mediaRequest(url, "HEAD").build())
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = continuation.resumeWith(Result.success(Unit))

        override fun onResponse(call: Call, response: Response) {
            response.close()
            continuation.resumeWith(Result.success(Unit))
        }
    })
}

class MediaRequest(
    val url: String,
    method: String,
    range: String?,
    validator: String? = null,
    private val independent: Boolean = false,
) {
    private val call = (if (independent) {
        mediaClient.newBuilder().connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS)).build()
    } else mediaClient).newCall(
        mediaRequest(url, method)
            .apply {
                if (range != null) header("Range", range)
                if (validator != null && !validator.startsWith("W/")) header("If-Range", validator)
            }
            .build()
    )

    fun execute(): MediaResponse {
        val started = System.currentTimeMillis()
        val response = call.execute()
        val setup = if (!independent && response.protocol == okhttp3.Protocol.HTTP_2 && response.priorResponse == null) {
            response.sentRequestAtMillis - started
        } else 0L
        return MediaResponse(this, response, setup)
    }

    fun cancel() = call.cancel()
}

class MediaResponse internal constructor(
    val request: MediaRequest,
    private val response: Response,
    val connectionSetupMs: Long,
) : AutoCloseable {
    val status: Int get() = response.code
    val length: Long = response.header("Content-Length")?.toLongOrNull() ?: -1L
    val input: InputStream get() = checkNotNull(response.body).byteStream()
    fun header(name: String): String? = response.header(name)
    override fun close() = response.close()
}
