package app.ailiaili.core.network

class HttpResponse(
    val code: Int,
    val body: ByteArray,
    private val headerMap: Map<String, List<String>>,
) {
    val isSuccessful: Boolean get() = code in 200..299
    val bodyText: String get() = body.decodeToString()

    fun header(name: String): String? =
        headerMap.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()

    fun headers(name: String): List<String> =
        headerMap.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value.orEmpty()
}

class HttpStream(
    input: java.io.InputStream,
    val contentType: String?,
    val contentLength: Long,
    val cacheUntilMillis: Long,
) : java.io.FilterInputStream(input)

internal enum class ReadPriority { Normal, Playback, Recovery }

expect class HttpEngine(connectTimeoutMs: Long, readTimeoutMs: Long) {
    internal suspend fun read(
        url: String,
        headers: Map<String, String>,
        maxBytes: Int? = null,
        priority: ReadPriority = ReadPriority.Normal,
    ): HttpResponse

    fun redirectLocation(url: String): String?

    fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        form: Map<String, String>?,
        range: String?,
        maxBytes: Int?,
    ): HttpResponse

    /** 发送 application/json 请求体。直播状态批量查询等接口只认 JSON，不认 form。 */
    fun postJson(
        url: String,
        json: String,
        headers: Map<String, String>,
    ): HttpResponse

    /** multipart/form-data 上传：文本字段 + 一个二进制文件字段。 */
    fun postMultipart(
        url: String,
        fields: Map<String, String>,
        fileField: String,
        fileName: String,
        fileBytes: ByteArray,
        fileMime: String,
        headers: Map<String, String>,
    ): HttpResponse

    /**
     * 流式下载到文件，不把整个响应读进内存。
     * 先写 `<filePath>.part`，成功后原子改名；支持断点续传：失败保留 .part
     * 与 .part.meta（URL+总长），下次同 URL 用 Range 从断点继续；URL 变化或
     * 服务端不支持 Range 时整段重下。
     */
    fun downloadTo(
        url: String,
        headers: Map<String, String>,
        filePath: String,
        cancellation: DownloadCancellation? = null,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    )

    /** 打开一个流式响应。调用方负责 close；关闭流会同时释放底层响应。 */
    suspend fun openStream(url: String, headers: Map<String, String>, readAheadBytes: Int = 0): HttpStream
}

class DownloadCancellation {
    @Volatile
    private var cancelled = false
    private var abort: (() -> Unit)? = null
    val isCancelled: Boolean get() = cancelled

    fun cancel() {
        val request = synchronized(this) {
            cancelled = true
            abort
        }
        request?.invoke()
    }

    fun check() {
        if (cancelled) throw java.util.concurrent.CancellationException("Download paused")
    }

    internal fun <T> withRequest(cancelRequest: () -> Unit, block: () -> T): T {
        synchronized(this) {
            check()
            abort = cancelRequest
        }
        return try {
            block()
        } finally {
            synchronized(this) { abort = null }
        }
    }
}

class DownloadStorageException : java.io.IOException("Insufficient download space")

fun HttpEngine.get(
    url: String,
    headers: Map<String, String> = emptyMap(),
    range: String? = null,
    maxBytes: Int? = null,
): HttpResponse = execute("GET", url, headers, null, range, maxBytes)

fun HttpEngine.post(
    url: String,
    form: Map<String, String>,
    headers: Map<String, String> = emptyMap(),
): HttpResponse = execute("POST", url, headers, form, null, null)

object SharedHttp {
    val default by lazy { HttpEngine(15_000, 60_000) }
    val api by lazy { HttpEngine(12_000, 20_000) }
    val probe by lazy { HttpEngine(3_000, 3_000) }
}

internal expect fun md5Hex(text: String): String
