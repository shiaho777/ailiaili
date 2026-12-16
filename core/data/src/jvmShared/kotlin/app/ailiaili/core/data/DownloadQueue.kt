package app.ailiaili.core.data

import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.network.DownloadCancellation
import app.ailiaili.core.network.DownloadStorageException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject

data class DownloadRequest(
    val bvid: String,
    val cid: Long,
    val title: String,
    val cover: String,
    val qn: Int,
    val epId: Long = 0,
    val aid: Long = 0,
    val destination: String? = null,
    val includeDanmaku: Boolean = false,
    val includeSubtitles: Boolean = false,
) {
    val key: String get() = "$bvid/$cid"
    init {
        require(bvid.isNotBlank() && bvid.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        require(cid > 0 && qn > 0)
    }
}

enum class DownloadPhase {
    Queued, Resolving, Video, Audio, Pausing, Paused, Finalizing, Failed, Removing;

    val canPause: Boolean get() = this == Queued || this == Resolving || this == Video || this == Audio
    val canResume: Boolean get() = this == Paused || this == Failed
    val isWorking: Boolean get() = this == Resolving || this == Video || this == Audio ||
        this == Pausing || this == Finalizing
}

enum class DownloadNetwork { Available, Offline, Metered }

data class DownloadTask(
    val request: DownloadRequest,
    val phase: DownloadPhase,
    val done: Long = 0,
    val total: Long = -1,
    val error: String? = null,
    val bytesPerSecond: Long = 0,
    val savedVideoPath: String? = null,
    val exportPending: Boolean = false,
)

class DownloadQueue internal constructor(
    private val file: AppFile,
    private val resolve: suspend (DownloadRequest) -> PlayInfo,
    private val transfer: (DownloadRequest, PlayInfo, DownloadCancellation, (DownloadPhase, Long, Long) -> Unit) -> CacheEntry?,
    private val removePartial: (DownloadRequest) -> Unit,
    private val savedEntry: (DownloadRequest, String) -> CacheEntry? = { _, _ -> null },
    private val exportDestination: (DownloadRequest) -> String? = { it.destination?.takeIf { path -> path.startsWith("content://") } },
    private val exportFiles: suspend (List<CacheExportFile>, String) -> Int = ::exportCacheFiles,
    private val saveExtras: suspend (DownloadRequest, CacheEntry) -> Unit = { _, _ -> },
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val gate = Any()
    private val queue = MutableStateFlow(load())
    val tasks = queue.asStateFlow()
    private val revision = MutableStateFlow(0)
    val completedRevision = revision.asStateFlow()
    private val networkState = MutableStateFlow(DownloadNetwork.Available)
    val network = networkState.asStateFlow()
    private var active: Pair<String, DownloadCancellation>? = null
    private var waitingKey: String? = null
    private var draining = false

    fun enqueue(requests: List<DownloadRequest>): Int = synchronized(gate) {
        val existing = queue.value.mapTo(hashSetOf()) { it.request.key }
        val added = requests.filter { existing.add(it.key) }.map { DownloadTask(it, DownloadPhase.Queued) }
        if (added.isNotEmpty()) {
            publish(queue.value + added)
            startWorker()
        }
        added.size
    }

    fun prioritize(key: String): Boolean = synchronized(gate) {
        val rows = queue.value
        val first = rows.indexOfFirst { it.phase == DownloadPhase.Queued }
        val index = rows.indexOfFirst { it.request.key == key && it.phase == DownloadPhase.Queued }
        if (first < 0 || index <= first) return false
        val ordered = rows.toMutableList()
        ordered.add(first, ordered.removeAt(index))
        publish(ordered)
        true
    }

    fun pause(key: String): Unit = synchronized(gate) {
        val row = queue.value.firstOrNull { it.request.key == key } ?: return
        if (waitingKey == key) waitingKey = null
        if (row.phase.canPause) pauseRow(row)
    }

    fun pauseAll() = synchronized(gate) {
        waitingKey = null
        var token: DownloadCancellation? = null
        queue.value = queue.value.map { row ->
            if (!row.phase.canPause) return@map row
            val running = active?.takeIf { it.first == row.request.key }
            if (running != null) token = running.second
            row.paused(running != null)
        }
        token?.cancel()
        Unit
    }

    private fun DownloadTask.paused(running: Boolean) = copy(
        phase = if (running) DownloadPhase.Pausing else DownloadPhase.Paused,
        bytesPerSecond = 0,
    )

    private fun pauseRow(row: DownloadTask) {
        val token = active?.takeIf { it.first == row.request.key }?.second
        replace(row.paused(token != null))
        token?.cancel()
    }

    fun resumeAll() = requeue(DownloadPhase.Paused)

    fun retryFailed() = requeue(DownloadPhase.Failed)

    private fun requeue(phase: DownloadPhase) = synchronized(gate) {
        queue.value = queue.value.map {
            if (it.phase == phase) it.copy(phase = DownloadPhase.Queued, error = null, bytesPerSecond = 0) else it
        }
        startWorker()
    }

    fun setNetwork(state: DownloadNetwork): Unit = synchronized(gate) {
        if (networkState.value == state) return
        networkState.value = state
        if (state == DownloadNetwork.Available) {
            startWorker()
        } else {
            val key = active?.first
            val row = queue.value.firstOrNull { it.request.key == key } ?: return
            if (row.phase.canPause) {
                waitingKey = row.request.key
                pauseRow(row)
            } else if (row.phase == DownloadPhase.Finalizing && !row.exportPending &&
                (row.request.includeDanmaku || row.request.includeSubtitles)
            ) {
                waitingKey = row.request.key
            }
        }
    }

    fun resume(key: String): Unit = synchronized(gate) {
        val row = queue.value.firstOrNull { it.request.key == key && it.phase.canResume } ?: return
        replace(row.copy(phase = DownloadPhase.Queued, error = null, bytesPerSecond = 0))
        startWorker()
    }

    fun retryExport(key: String, destination: String) = synchronized(gate) {
        require(destination.startsWith("content://"))
        val row = queue.value.firstOrNull { it.request.key == key && it.exportPending && it.phase.canResume }
            ?: return@synchronized
        val next = row.copy(request = row.request.copy(destination = destination), phase = DownloadPhase.Queued, error = null)
        publish(queue.value.map { if (it.request.key == key) next else it })
        startWorker()
    }

    fun discard(key: String) {
        val row = synchronized(gate) {
            val pending = queue.value.firstOrNull { it.request.key == key && it.phase.canResume } ?: return
            replace(pending.copy(phase = DownloadPhase.Removing))
            pending
        }
        scope.launch {
            val removed = runCatching { removePartial(row.request) }.isSuccess
            synchronized(gate) {
                if (!removed || !removeFromQueue(key)) {
                    replace(row.copy(phase = DownloadPhase.Failed, error = "清理下载任务失败"))
                }
            }
        }
    }

    private fun startWorker() {
        if (draining) return
        draining = true
        scope.launch {
            while (true) {
                val (row, token) = synchronized(gate) {
                    val row = queue.value.firstOrNull {
                        it.phase == DownloadPhase.Queued && (it.exportPending || networkState.value == DownloadNetwork.Available)
                    }
                    if (row == null) {
                        draining = false
                        return@launch
                    }
                    val token = DownloadCancellation()
                    active = row.request.key to token
                    replace(row.copy(phase = if (row.exportPending) DownloadPhase.Finalizing else DownloadPhase.Resolving))
                    row to token
                }
                val result = runCatching {
                    val saved = row.savedVideoPath?.let { savedEntry(row.request, it) }
                    if (row.exportPending && saved == null) throw MissingExportSource()
                    val destination = exportDestination(row.request)
                    val mediaRow = if (saved == null && row.savedVideoPath != null) row.copy(savedVideoPath = null) else row
                    if (mediaRow !== row) synchronized(gate) {
                        publish(queue.value.map { if (it.request.key == row.request.key) it.copy(savedVideoPath = null) else it })
                    }
                    val entry = saved ?: downloadMedia(mediaRow, token)
                    val needsExtras = row.request.includeDanmaku || row.request.includeSubtitles
                    check(entry != null || !needsExtras && destination == null) { "找不到已缓存的视频" }
                    if (entry != null) {
                        if (!row.exportPending) {
                            if (needsExtras) {
                                checkpoint(row.request, entry, false)
                                if (networkState.value != DownloadNetwork.Available) throw ExtrasInterrupted()
                                try {
                                    saveExtras(row.request, entry)
                                } catch (failure: Exception) {
                                    if (synchronized(gate) { waitingKey == row.request.key }) throw ExtrasInterrupted()
                                    throw failure
                                }
                            } else if (networkState.value == DownloadNetwork.Available) {
                                runCatching { saveExtras(row.request, entry) }
                            }
                        }
                        if (destination != null) {
                            if (!row.exportPending) checkpoint(row.request.copy(destination = destination), entry, true)
                            val files = downloadExports(entry)
                            val copied = exportFiles(files, destination)
                            check(copied == files.size) { "导出未完成（$copied/${files.size}）" }
                        }
                    }
                }
                synchronized(gate) {
                    active = null
                    val resumeAfterNetwork = waitingKey == row.request.key
                    waitingKey = null
                    val current = queue.value.first { it.request.key == row.request.key }
                    when {
                        result.isSuccess -> {
                            if (!removeFromQueue(row.request.key)) {
                                replace(current.copy(phase = DownloadPhase.Failed, error = "文件已保存，队列记录更新失败"))
                            }
                            revision.value++
                        }
                        result.exceptionOrNull() is ExtrasInterrupted -> replace(current.copy(
                            phase = DownloadPhase.Queued, error = null,
                        ))
                        result.exceptionOrNull() is MissingExportSource -> replace(current.copy(
                            phase = DownloadPhase.Failed,
                            error = "找不到原缓存文件，请移除任务后重新下载",
                        ))
                        current.exportPending -> replace(current.copy(
                            phase = DownloadPhase.Failed,
                            error = "视频已缓存，导出未完成。请检查目录权限和剩余空间，或重新选择目录。",
                        ))
                        current.savedVideoPath != null -> replace(current.copy(
                            phase = DownloadPhase.Failed,
                            error = "视频已缓存，" + (result.exceptionOrNull()?.message ?: "附加内容保存失败"),
                        ))
                        token.isCancelled -> replace(current.copy(
                            phase = if (resumeAfterNetwork) DownloadPhase.Queued else DownloadPhase.Paused,
                        ))
                        result.exceptionOrNull() is DownloadStorageException ->
                            replace(current.copy(phase = DownloadPhase.Failed, error = "存储空间不足，清理空间后重试"))
                        else -> replace(current.copy(phase = DownloadPhase.Failed, error = "下载失败，可重新获取线路后重试"))
                    }
                }
            }
        }
    }

    private class ExtrasInterrupted : Exception()
    private class MissingExportSource : Exception()

    private fun checkpoint(request: DownloadRequest, entry: CacheEntry, export: Boolean) = synchronized(gate) {
        val task = queue.value.first { it.request.key == request.key }
        replace(task.copy(
            request = request, phase = DownloadPhase.Finalizing, savedVideoPath = entry.videoPath, exportPending = export,
        ))
        publish(queue.value)
    }

    private suspend fun downloadMedia(row: DownloadTask, token: DownloadCancellation): CacheEntry? {
        val info = resolve(row.request)
        token.check()
        var lastUpdateAt = 0L
        var lastPhase = DownloadPhase.Resolving
        var measuredAt = 0L
        var measuredBytes = 0L
        var speed = 0L
        return transfer(row.request, info, token) { phase, done, total ->
            token.check()
            val now = System.nanoTime()
            if (phase != lastPhase || done < measuredBytes) {
                measuredAt = now
                measuredBytes = done
                speed = 0L
            } else if (now - measuredAt >= 600_000_000L) {
                speed = ((done - measuredBytes) * 1_000_000_000.0 / (now - measuredAt)).toLong()
                measuredAt = now
                measuredBytes = done
            }
            if (phase != lastPhase || now - lastUpdateAt >= 150_000_000 || done == total) {
                synchronized(gate) {
                    token.check()
                    replace(row.copy(phase = phase, done = done, total = total, bytesPerSecond = speed))
                }
                lastPhase = phase
                lastUpdateAt = now
            }
        }
    }

    private fun replace(task: DownloadTask) {
        val rows = queue.value
        val index = rows.indexOfFirst { it.request.key == task.request.key }
        if (index < 0) return
        val next = if (task.phase == DownloadPhase.Video || task.phase == DownloadPhase.Audio || task.bytesPerSecond == 0L) {
            task
        } else task.copy(bytesPerSecond = 0)
        if (rows[index] != next) queue.value = rows.toMutableList().apply { this[index] = next }
    }

    private fun removeFromQueue(key: String): Boolean = runCatching {
        publish(queue.value.filterNot { it.request.key == key })
    }.isSuccess

    private fun publish(rows: List<DownloadTask>) {
        val data = JSONArray()
        rows.forEach { row ->
            val request = row.request
            val item = JSONObject().put("bvid", request.bvid).put("cid", request.cid)
                .put("title", request.title).put("cover", request.cover).put("qn", request.qn)
                .put("epId", request.epId).put("aid", request.aid)
                .put("includeDanmaku", request.includeDanmaku).put("includeSubtitles", request.includeSubtitles)
            if (row.exportPending) item.put("exportPending", true)
            row.savedVideoPath?.let { item.put("savedVideoPath", it) }
            request.destination?.let { item.put("destination", it) }
            data.put(item)
        }
        file.writeTextAtomic(data.toString())
        queue.value = rows
    }

    private fun load(): List<DownloadTask> {
        val data = runCatching { JSONArray(file.readText()) }.getOrElse { return emptyList() }
        return (0 until data.length()).mapNotNull { index ->
            runCatching {
                val item = data.optJSONObject(index) ?: return@mapNotNull null
                val request = DownloadRequest(
                    item.optString("bvid"), item.optLong("cid"), item.optString("title"), item.optString("cover"),
                    item.optInt("qn"), item.optLong("epId"), item.optLong("aid"),
                    item.optString("destination").takeIf { item.has("destination") },
                    item.optBoolean("includeDanmaku"), item.optBoolean("includeSubtitles"),
                )
                val path = item.optString("savedVideoPath").takeIf { it.isNotBlank() }
                if (path == null) DownloadTask(request, DownloadPhase.Paused)
                else {
                    val export = item.optBoolean("exportPending") && request.destination?.startsWith("content://") == true
                    val message = if (export) "视频已缓存，导出待重试" else "视频已缓存，附加内容待重试"
                    DownloadTask(request, DownloadPhase.Failed, error = message, savedVideoPath = path, exportPending = export)
                }
            }.getOrNull()
        }.distinctBy { it.request.key }
    }
}
