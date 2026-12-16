package app.ailiaili.core.data

import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.PathLocks
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.network.HttpEngine
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject

class OfflineCache(private val root: AppFile) {
    private val locationFile = AppFile(root, "locations.json")
    @Volatile private var knownLocations = runCatching {
        val entries = JSONArray(locationFile.readText())
        (0 until entries.length()).map { entries.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())
    @Volatile private var extraRoot: AppFile? = null
    @Volatile private var exportTree: String? = null

    internal fun exportDestination(request: DownloadRequest): String? {
        if (isDesktopHost()) return null
        return if (request.destination == null) exportTree else request.destination.takeIf { it.startsWith("content://") }
    }

    @Synchronized
    fun setExtraRoot(path: String?) {
        val trimmed = path?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null && trimmed.startsWith("content://")) {
            exportTree = trimmed
            extraRoot = null
        } else {
            exportTree = null
            extraRoot = trimmed?.let { AppFile(it) }
            trimmed?.let(::rememberLocation)
        }
    }

    @Synchronized
    private fun rememberLocation(path: String) {
        if (path in knownLocations) return
        knownLocations = knownLocations + path
        runCatching {
            root.mkdirs()
            val data = JSONArray()
            knownLocations.forEach { data.put(it) }
            locationFile.writeTextAtomic(data.toString())
        }
    }

    private fun roots(): List<AppFile> =
        (listOfNotNull(root, extraRoot) + knownLocations.map { AppFile(it) }).distinctBy { it.absolutePath }

    private fun readParts(folder: AppFile): List<CacheEntry> =
        listOfNotNull(readEntry(folder)) + folder.listFiles()
            .filter { it.name.toLongOrNull()?.let { cid -> cid > 0L } == true }
            .mapNotNull(::readEntry)

    fun list(): List<CacheEntry> = roots().flatMap { base ->
        base.listFiles().flatMap(::readParts)
    }.sortedByDescending { it.storedAtMs }.distinctBy { it.key }

    fun videoParts(bvid: String): List<CacheEntry> {
        if (bvid.isBlank()) return emptyList()
        val name = cacheFolderName(bvid)
        return roots().flatMap { readParts(AppFile(it, name)) }
            .filter { it.bvid == bvid }.sortedByDescending { it.storedAtMs }.distinctBy { it.cid }
    }

    fun cachedPart(bvid: String, cid: Long): CacheEntry? {
        if (bvid.isBlank() || cid <= 0L) return null
        val name = cacheFolderName(bvid)
        return roots().mapNotNull { base ->
            val parent = AppFile(base, name)
            val entry = readEntry(AppFile(parent, cid.toString())) ?: readEntry(parent)
            entry?.takeIf { it.bvid == bvid && it.cid == cid }
        }.maxByOrNull { it.storedAtMs }
    }

    fun savedEntry(request: DownloadRequest, videoPath: String): CacheEntry? {
        for (base in roots()) {
            val title = AppFile(base, cacheFolderName(request.bvid))
            val entry = readEntry(AppFile(title, request.cid.toString()))
            if (entry?.videoPath == videoPath && entry.key == request.key) return entry
        }
        return null
    }

    private fun readEntry(folder: AppFile): CacheEntry? = runCatching {
        val meta = AppFile(folder, "meta.json")
        if (!meta.isFile()) return null
        val data = JSONObject(meta.readText())
        fun track(key: String, default: String): AppFile? = cacheTrack(folder, data.optString(key, default))
        val video = track("video", "video.m4s")
        val merged = track("merged", "merged.mp4")
        val audio = track("audio", "audio.m4s")
        val primary = merged ?: video ?: return null
        CacheEntry(
            bvid = data.optString("bvid"),
            title = data.optString("title"),
            cover = data.optString("cover"),
            videoPath = primary.absolutePath,
            audioPath = audio?.absolutePath.takeIf { merged == null },
            qn = data.optInt("qn"),
            cid = data.optLong("cid", 0L),
            storedAtMs = primary.lastModified(),
            storedBytes = listOfNotNull(video, audio, merged).distinctBy { it.absolutePath }.sumOf { it.length() } +
                (primary.parentFile?.let { AppFile(it, "playback.json").length() } ?: 0L),
            episodeId = data.optLong("episodeId"),
            durationMs = data.optLong("durationMs"),
        )
    }.getOrNull()

    private fun cacheTrack(folder: AppFile, name: String): AppFile? {
        if (name.isBlank() || '\\' in name || name.split('/').any { it == "." || it == ".." }) return null
        val rootPath = java.nio.file.Paths.get(folder.absolutePath)
        val resolved = rootPath.resolve(name).normalize()
        if (resolved == rootPath || !resolved.startsWith(rootPath)) return null
        return AppFile(resolved.toString()).takeIf { it.isFile() && it.length() > 0 }
    }

    private val downloadGates = PathLocks()

    fun download(
        request: DownloadRequest,
        info: PlayInfo,
        client: HttpEngine,
        cancellation: app.ailiaili.core.network.DownloadCancellation,
        onProgress: (DownloadPhase, Long, Long) -> Unit,
    ): CacheEntry {
        val destination = request.destination
        val tree = if (destination == null) exportTree else destination.takeIf { it.startsWith("content://") }
        val path = destination?.takeIf { it.isNotBlank() && tree == null }
        val base = if (destination == null) extraRoot ?: root else path?.let { AppFile(it) } ?: root
        path?.let(::rememberLocation)
        val titleRoot = AppFile(base, cacheFolderName(request.bvid))
        return downloadGates.withLock(titleRoot.absolutePath) {
            val folder = AppFile(titleRoot, request.cid.toString())
            val staging = AppFile(folder, ".pending-${request.qn}")
            staging.mkdirs()
            fun fetch(url: String, name: String, phase: DownloadPhase): AppFile {
                cancellation.check()
                val file = AppFile(staging, name)
                val origin = AppFile(staging, "$name.source")
                onProgress(phase, 0, -1)
                val size = file.length()
                if (size <= 0L || !file.isFile() || runCatching { origin.readText() }.getOrNull() != "$size\n$url") {
                    if (origin.isFile()) remove(origin)
                    client.downloadTo(
                        url,
                        mapOf("Referer" to "https://www.bilibili.com/", "User-Agent" to app.ailiaili.core.model.effectiveUserAgent()),
                        file.absolutePath, cancellation,
                    ) { done, total -> onProgress(phase, done, total) }
                    origin.writeTextAtomic("${file.length()}\n$url")
                } else {
                    onProgress(phase, size, size)
                }
                return file
            }

            val video = fetch(info.videoUrl, "video.m4s", DownloadPhase.Video)
            val audio = info.audioUrl?.let { fetch(it, "audio.m4s", DownloadPhase.Audio) }
            if (audio == null) staging.listFiles().filter { it.name.startsWith("audio.m4s") }.forEach { it.deleteRecursively() }
            cancellation.check()
            onProgress(DownloadPhase.Finalizing, 0, -1)
            val merged = AppFile(staging, "merged.mp4")
            merged.deleteRecursively()
            val muxed = runCatching {
                muxToMp4(video.absolutePath, audio?.absolutePath, merged.absolutePath, info.videoCodecs, info.audioCodecs)
            }.getOrDefault(false) && merged.length() > 0
            val generation = "media-${java.util.UUID.randomUUID()}"
            val media = AppFile(folder, generation)
            java.nio.file.Files.move(java.nio.file.Paths.get(staging.absolutePath), java.nio.file.Paths.get(media.absolutePath))
            val metadata = JSONObject()
                .put("bvid", request.bvid)
                .put("cid", request.cid)
                .put("episodeId", request.epId)
                .put("durationMs", info.durationMs)
                .put("title", request.title)
                .put("cover", request.cover)
                .put("qn", info.actualQn)
                .put("video", "$generation/${video.name}")
                .put("audio", audio?.let { "$generation/${it.name}" }.orEmpty())
                .put("merged", if (muxed) "$generation/${merged.name}" else "")
                .put("videoCodecs", info.videoCodecs)
                .put("audioCodecs", info.audioCodecs)
            try {
                AppFile(folder, "meta.json").writeTextAtomic(metadata.toString())
            } catch (failure: Exception) {
                runCatching {
                    java.nio.file.Files.move(java.nio.file.Paths.get(media.absolutePath), java.nio.file.Paths.get(staging.absolutePath))
                }
                throw failure
            }
            media.listFiles().filter { it.name.endsWith(".source") }.forEach { it.deleteRecursively() }
            folder.listFiles().filter { it.name.startsWith("media-") && it.name != generation }
                .forEach { it.deleteRecursively() }
            checkNotNull(readEntry(folder)) { "无法读取已保存的缓存" }
        }
    }

    fun pruneSources(entry: CacheEntry) {
        roots().forEach { base ->
            val parent = AppFile(base, cacheFolderName(entry.bvid))
            downloadGates.withLock(parent.absolutePath) {
                val folder = listOf(AppFile(parent, entry.cid.toString()), parent)
                    .firstOrNull { readEntry(it)?.videoPath == entry.videoPath } ?: return@withLock
                val meta = AppFile(folder, "meta.json")
                val data = runCatching { JSONObject(meta.readText()) }.getOrNull() ?: return@withLock
                val merged = AppFile(folder, data.optString("merged", "merged.mp4"))
                if (merged.absolutePath != entry.videoPath || !merged.isFile()) return@withLock
                val video = data.optString("video", "video.m4s")
                val audio = data.optString("audio", "audio.m4s")
                if (video == data.optString("merged", "merged.mp4") && audio.isEmpty()) return@withLock
                data.put("video", data.optString("merged", "merged.mp4")).put("audio", "")
                meta.writeTextAtomic(data.toString())
                val now = java.nio.file.Paths.get(entry.videoPath).toAbsolutePath().normalize()
                listOf(video, audio).filter { it.isNotEmpty() }.forEach { track ->
                    val path = java.nio.file.Paths.get(folder.absolutePath).resolve(track).normalize()
                    if (path.parent == now.parent && path != now) AppFile(path.toString()).deleteRecursively()
                }
            }
        }
    }

    fun discard(request: DownloadRequest) {
        val custom = request.destination?.takeIf { it.isNotBlank() && !it.startsWith("content://") }?.let { AppFile(it) }
        (roots() + listOfNotNull(custom)).distinctBy { it.absolutePath }.forEach { base ->
            val parent = AppFile(base, cacheFolderName(request.bvid))
            downloadGates.withLock(parent.absolutePath) {
                AppFile(AppFile(parent, request.cid.toString()), ".pending-${request.qn}").deleteRecursively()
            }
        }
    }

    fun deleteEntry(entry: CacheEntry): Boolean {
        for (base in roots()) {
            val parent = AppFile(base, cacheFolderName(entry.bvid))
            val removed = downloadGates.withLock(parent.absolutePath) {
                val folder = listOf(AppFile(parent, entry.cid.toString()), parent)
                    .firstOrNull { readEntry(it) == entry } ?: return@withLock false
                val meta = AppFile(folder, "meta.json")
                val data = JSONObject(meta.readText())
                val tracks = listOf("audio" to "audio.m4s", "video" to "video.m4s", "merged" to "merged.mp4")
                    .mapNotNull { (key, default) -> cacheTrack(folder, data.optString(key, default)) }
                    .distinctBy { it.absolutePath }
                val extras = AppFile(checkNotNull(AppFile(entry.videoPath).parentFile), "playback.json")
                if (extras.isFile()) remove(extras)
                tracks.forEach(::remove)
                remove(meta)
                true
            }
            if (removed) return true
        }
        return false
    }

    fun delete(bvid: String, cid: Long? = null) {
        roots().forEach { base ->
            val parent = AppFile(base, cacheFolderName(bvid))
            downloadGates.withLock(parent.absolutePath) {
                if (cid == null) {
                    remove(parent)
                } else {
                    val part = AppFile(parent, cid.toString())
                    part.listFiles().filterNot { it.name.startsWith(".pending-") }.forEach(::remove)
                    if (readEntry(parent)?.cid == cid) {
                        parent.listFiles().filter { it.isFile() }.forEach(::remove)
                    }
                }
            }
        }
    }

    private fun remove(file: AppFile) {
        file.deleteRecursively()
        check(!file.exists()) { "离线缓存未能删除" }
    }

    private fun cacheFolderName(bvid: String): String = bvid.ifBlank { "local" }.also { name ->
        require(name.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }

}

internal fun downloadExports(entry: CacheEntry): List<CacheExportFile> {
    val title = entry.title.map { char ->
        if (char.isISOControl() || char in "/\\:*?\"<>|") '_' else char
    }.joinToString("").take(48).trim(' ', '.').ifBlank { entry.bvid }
    val base = "$title-${entry.bvid}-${entry.cid}"
    val videoSuffix = if (entry.videoPath.endsWith(".mp4", ignoreCase = true)) ".mp4" else "-video.m4s"
    return buildList {
        add(CacheExportFile(entry.videoPath, base + videoSuffix, "video/mp4"))
        entry.audioPath?.let { add(CacheExportFile(it, "$base-audio.m4s", "audio/mp4")) }
    }
}
