package app.ailiaili.core.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

private fun RequestBody.singleUse() = object : RequestBody() {
    override fun contentType() = this@singleUse.contentType()
    override fun contentLength() = this@singleUse.contentLength()
    override fun writeTo(sink: BufferedSink) = this@singleUse.writeTo(sink)
    override fun isOneShot() = true
}

internal val sharedHttpClient by lazy {
    OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(12, 5, TimeUnit.MINUTES))
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequests = 48
            maxRequestsPerHost = 12
        })
        .build()
}

actual class HttpEngine actual constructor(
    connectTimeoutMs: Long,
    readTimeoutMs: Long,
) {
    private val baseClient = sharedHttpClient.newBuilder()
        .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
        .callTimeout(readTimeoutMs + connectTimeoutMs, TimeUnit.MILLISECONDS)
        .build()

    /**
     * HTTP 代理热切换：设置变化后下一次请求即用新代理，无需重启。
     * 解析失败（用户填了非法地址）按直连兜底，不让整个网络层瘫痪。
     * newBuilder 复用连接池与调度器；代理不同的连接在池里按地址区分。
     */
    private class Clients(val key: String, val api: OkHttpClient) {
        val playback by lazy {
            api.newBuilder().dispatcher(okhttp3.Dispatcher().apply {
                maxRequests = 6
                maxRequestsPerHost = 6
            }).build()
        }
        val recovery by lazy {
            api.newBuilder().dispatcher(okhttp3.Dispatcher().apply {
                maxRequests = 3
                maxRequestsPerHost = 3
            }).connectionPool(okhttp3.ConnectionPool(0, 1, TimeUnit.SECONDS)).build()
        }
        val download by lazy { api.newBuilder().callTimeout(0, TimeUnit.MILLISECONDS).build() }
    }

    @Volatile private var active: Clients? = null

    private fun buildProxied(base: OkHttpClient, raw: String): OkHttpClient {
        val addr = runCatching { app.ailiaili.core.model.parseProxyAddress(raw) }.getOrNull()
            ?: return base
        return base.newBuilder()
            .proxy(java.net.Proxy(java.net.Proxy.Type.HTTP, java.net.InetSocketAddress(addr.host, addr.port)))
            .build()
    }

    private fun clients(): Clients {
        val key = app.ailiaili.core.model.effectiveProxy()
        active?.takeIf { it.key == key }?.let { return it }
        return synchronized(this) {
            val latest = app.ailiaili.core.model.effectiveProxy()
            active?.takeIf { it.key == latest }
                ?: Clients(latest, buildProxied(baseClient, latest)).also { active = it }
        }
    }

    private fun client(): OkHttpClient = clients().api

    /** 大文件下载不能受 API 的 callTimeout 限制。 */
    private fun downloadClient(): OkHttpClient = clients().download


    internal actual suspend fun read(
        url: String,
        headers: Map<String, String>,
        maxBytes: Int?,
        priority: ReadPriority,
    ): HttpResponse =
        suspendCancellableCoroutine { continuation ->
            val client = when (priority) {
                ReadPriority.Normal -> clients().api
                ReadPriority.Playback -> clients().playback
                ReadPriority.Recovery -> clients().recovery
            }
            val builder = Request.Builder().url(url)
            headers.forEach { (key, value) -> builder.header(key, value) }
            val call = client.newCall(builder.build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    continuation.resumeWith(runCatching { response.use { readResponse(it, maxBytes) } })
                }
            })
        }

    actual fun redirectLocation(url: String): String? {
        val request = Request.Builder().url(url).header("User-Agent", app.ailiaili.core.model.USER_AGENT).build()
        val redirects = client().newBuilder().followRedirects(false).build()
        return redirects.newCall(request).execute().use { response ->
            response.header("Location")?.takeIf { response.isRedirect }
        }
    }

    actual fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        form: Map<String, String>?,
        range: String?,
        maxBytes: Int?,
    ): HttpResponse {
        val builder = Request.Builder().url(url)
        headers.forEach { (key, value) -> builder.header(key, value) }
        if (range != null) builder.header("Range", range)
        if (form != null) {
            val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
            builder.post(body.singleUse())
        } else {
            builder.method(method, null)
        }
        client().newCall(builder.build()).execute().use { resp ->
            return readResponse(resp, maxBytes)
        }
    }

    actual fun postJson(
        url: String,
        json: String,
        headers: Map<String, String>,
    ): HttpResponse {
        val builder = Request.Builder()
            .url(url)
            .post(json.toRequestBody("application/json; charset=utf-8".toMediaType()).singleUse())
        headers.forEach { (key, value) -> builder.header(key, value) }
        client().newCall(builder.build()).execute().use { resp ->
            return readResponse(resp, null)
        }
    }

    actual fun postMultipart(
        url: String,
        fields: Map<String, String>,
        fileField: String,
        fileName: String,
        fileBytes: ByteArray,
        fileMime: String,
        headers: Map<String, String>,
    ): HttpResponse {
        val body = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .apply {
                fields.forEach { (k, v) -> addFormDataPart(k, v) }
                addFormDataPart(
                    fileField,
                    fileName,
                    fileBytes.toRequestBody(fileMime.toMediaType()),
                )
            }
            .build()
        val builder = Request.Builder().url(url).post(body.singleUse())
        headers.forEach { (key, value) -> builder.header(key, value) }
        client().newCall(builder.build()).execute().use { resp ->
            return readResponse(resp, null)
        }
    }

    private class RetryDownload(val failure: Exception) : Exception(failure)

    private inline fun <T> networkRead(read: () -> T): T = try {
        read()
    } catch (failure: java.io.IOException) {
        if (failure is javax.net.ssl.SSLException || Thread.currentThread().isInterrupted) throw failure
        throw RetryDownload(failure)
    }

    private fun waitForRetry(attempt: Int, cancellation: DownloadCancellation?) {
        val delayMs = 250L shl attempt
        if (cancellation == null) {
            Thread.sleep(delayMs)
        } else {
            val wake = java.util.concurrent.CountDownLatch(1)
            cancellation.withRequest(wake::countDown) { wake.await(delayMs, TimeUnit.MILLISECONDS) }
            cancellation.check()
        }
    }

    actual fun downloadTo(
        url: String,
        headers: Map<String, String>,
        filePath: String,
        cancellation: DownloadCancellation?,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ) {
        val target = File(filePath)
        target.parentFile?.mkdirs()
        downloadTargets.withLock(target.canonicalPath) {
            cancellation?.check()
            val temp = File("$filePath.part")
            val meta = File("$filePath.part.meta")
            val saved = runCatching { meta.readLines() }.getOrDefault(emptyList())
            var savedTotal = saved.getOrNull(1)?.toLongOrNull() ?: 0L
            var validator = saved.getOrNull(2).orEmpty()
            val sameSource = saved.firstOrNull() == url
            val strongValidator = validator.length > 2 && validator.startsWith('"') && validator.endsWith('"')
            val source = saved.firstOrNull()?.toHttpUrlOrNull()?.newBuilder()?.query(null)?.fragment(null)?.build()
            val current = url.toHttpUrlOrNull()?.newBuilder()?.query(null)?.fragment(null)?.build()
            val renewedSource = strongValidator && source != null && source == current
            var offset = temp.length().takeIf {
                (sameSource || renewedSource && it < savedTotal) && (savedTotal <= 0 || it <= savedTotal)
            } ?: 0L
            var resumable = offset > 0L
            fun transfer(start: Long): Boolean {
                val builder = Request.Builder().url(url).get()
                headers.forEach { (key, value) -> builder.header(key, value) }
                builder.header("Accept-Encoding", "identity")
                if (start > 0) {
                    builder.header("Range", "bytes=$start-")
                    if (validator.isNotEmpty()) builder.header("If-Range", validator)
                }
                val call = downloadClient().newCall(builder.build())
                val consume = {
                    networkRead { call.execute() }.use { response ->
                        if (response.code in retryableDownloadCodes && response.header("Retry-After") == null) {
                            throw RetryDownload(IllegalStateException("下载失败 HTTP ${response.code}"))
                        }
                        if (response.code == 416 && start > 0) {
                            false
                        } else {
                            check(response.code == 200 || response.code == 206) { "下载失败 HTTP ${response.code}" }
                            check(response.header("Content-Encoding").let { it == null || it.equals("identity", true) }) {
                                "下载响应使用了不支持的编码"
                            }
                            val body = checkNotNull(response.body) { "下载响应为空" }
                            val range = response.header("Content-Range")?.let(downloadRange::matchEntire)
                            val suppliedValidator = response.header("ETag")?.takeUnless { it.startsWith("W/") }
                                ?: response.header("Last-Modified").orEmpty()
                            val partial = response.code == 206
                            val end = range?.groupValues?.get(2)?.toLongOrNull()
                            val total = if (partial) range?.groupValues?.get(3)?.toLongOrNull() ?: -1L else body.contentLength()
                            val validRange = if (!partial) {
                                response.header("Content-Range") == null
                            } else {
                                range?.groupValues?.get(1)?.toLongOrNull() == start &&
                                    end != null && end >= start && end == total - 1 &&
                                    (body.contentLength() < 0 || body.contentLength() == total - start) &&
                                    (savedTotal <= 0 || start == 0L || total == savedTotal) &&
                                    (start == 0L || validator == suppliedValidator || sameSource && validator.isEmpty())
                            }
                            if (!validRange && start > 0) false else {
                                check(validRange) { "下载响应的字节范围无效" }
                                val base = if (partial) start else 0L
                                if (base == 0L) {
                                    check(!temp.exists() || temp.delete()) { "无法重置临时文件" }
                                }
                                val free = target.parentFile?.usableSpace ?: 0L
                                if (free > 0L && total - base > free) throw DownloadStorageException()
                                savedTotal = total
                                validator = suppliedValidator
                                resumable = validator.isNotEmpty()
                                meta.writeText("$url\n$total\n$validator")
                                var written = base
                                body.byteStream().use { input ->
                                    java.io.FileOutputStream(temp, base > 0).use { output ->
                                        val buffer = ByteArray(64 * 1024)
                                        onProgress(written, total)
                                        while (true) {
                                            cancellation?.check()
                                            val count = networkRead { input.read(buffer) }
                                            if (count < 0) break
                                            if (total >= 0 && count > total - written) {
                                                meta.delete()
                                                error("下载响应超出声明的文件长度")
                                            }
                                            output.write(buffer, 0, count)
                                            written += count
                                            onProgress(written, total)
                                        }
                                    }
                                }
                                if (total > 0 && written < total) throw RetryDownload(java.io.EOFException("下载文件长度不完整"))
                                check(written > 0) { "下载文件为空" }
                                true
                            }
                        }
                    }
                }
                return if (cancellation == null) consume() else cancellation.withRequest(call::cancel, consume)
            }

            if (offset <= 0L || offset != savedTotal) {
                var retries = 0
                while (true) {
                    cancellation?.check()
                    try {
                        if (!transfer(offset)) {
                            resumable = false
                            cancellation?.check()
                            check(transfer(0)) { "下载无法重新开始" }
                        }
                        break
                    } catch (retry: RetryDownload) {
                        cancellation?.check()
                        if (retries >= 2) throw retry.failure
                        waitForRetry(retries++, cancellation)
                        offset = temp.length().takeIf {
                            resumable && validator.isNotEmpty() && (savedTotal <= 0L || it < savedTotal)
                        } ?: 0L
                    }
                }
            }
            cancellation?.check()
            try {
                java.nio.file.Files.move(
                    temp.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
            meta.delete()
        }
    }

    private val retryableDownloadCodes = setOf(408, 502, 503, 504)
    private val downloadRange = Regex("bytes (\\d+)-(\\d+)/(\\d+)")


    actual suspend fun openStream(url: String, headers: Map<String, String>, readAheadBytes: Int): HttpStream =
        suspendCancellableCoroutine { continuation ->
            val builder = Request.Builder().url(url).get()
            headers.forEach { (key, value) -> builder.header(key, value) }
            val call = client().newCall(builder.build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    val stream = try {
                        responseStream(response, readAheadBytes)
                    } catch (failure: Exception) {
                        response.close()
                        continuation.resumeWith(Result.failure(failure))
                        return
                    }
                    continuation.resume(stream) { _, unused, _ -> unused.close() }
                }
            })
        }

    private fun responseStream(resp: Response, readAheadBytes: Int): HttpStream {
        check(resp.isSuccessful) { "请求失败 ${resp.code}" }
        val body = checkNotNull(resp.body) { "响应为空" }
        if (readAheadBytes > 0 && body.contentLength() <= readAheadBytes) {
            val limit = body.contentLength().takeIf { it >= 0 } ?: readAheadBytes.toLong()
            body.source().request(limit)
        }
        val policy = resp.cacheControl
        val age = resp.header("Age")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val until = when {
            resp.code != 200 || policy.noStore || policy.noCache || policy.isPrivate || resp.header("Vary") == "*" -> 0L
            policy.maxAgeSeconds >= 0 -> resp.receivedResponseAtMillis + (policy.maxAgeSeconds - age) * 1000L
            else -> resp.headers.getDate("Expires")?.time ?: Long.MAX_VALUE
        }
        return HttpStream(body.byteStream(), body.contentType()?.let { "${it.type}/${it.subtype}" }, body.contentLength(), until)
    }

    private fun readResponse(resp: okhttp3.Response, maxBytes: Int?): HttpResponse {
        val bytes = if (maxBytes != null) {
            resp.peekBody(maxBytes.toLong()).bytes()
        } else {
            resp.body?.bytes() ?: ByteArray(0)
        }
        return HttpResponse(resp.code, bytes, headersOf(resp))
    }

    private fun headersOf(resp: okhttp3.Response): Map<String, List<String>> = buildMap {
        resp.headers.names().forEach { name -> put(name, resp.headers.values(name)) }
    }
}

actual fun md5Hex(text: String): String {
    val digest = java.security.MessageDigest.getInstance("MD5").digest(text.encodeToByteArray())
    return digest.joinToString("") { b ->
        val v = b.toInt() and 0xff
        v.toString(16).padStart(2, '0')
    }
}

private val downloadTargets = app.ailiaili.core.model.PathLocks()
