package app.ailiaili.core.data

import app.ailiaili.core.model.BangumiEpisode
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.playbackResumePosition
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ResumePlayback(
    val video: VideoItem,
    val partLabel: String,
    val episodeId: Long,
    val positionMs: Long,
    val durationMs: Long,
    val accountKey: String? = null,
) {
    val mediaKey get() = "${video.bvid}:${video.cid}"
}

data class PlaybackMark(val positionMs: Long, val updatedAt: Long, val durationMs: Long = 0)

class PlaybackMemory(private val file: AppFile, initialAccount: String? = null) {
    private val stored = runCatching {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }.getOrElse { JSONObject() }
    private val _recent = MutableStateFlow(
        stored.optJSONArray(ResumeKey)?.let { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.toPlayback() }
        } ?: listOfNotNull(stored.optJSONObject(ResumeKey)?.toPlayback()?.copy(accountKey = initialAccount)),
    )
    val recent = _recent.asStateFlow()
    private val _resume = MutableStateFlow(_recent.value.firstOrNull())
    val resume = _resume.asStateFlow()
    private val positionChanges = MutableStateFlow(0L)
    val positionsRevision = positionChanges.asStateFlow()

    @Synchronized
    fun episodePositions(episodes: List<BangumiEpisode>): Map<BangumiEpisode, PlaybackMark> = buildMap {
        for (episode in episodes) {
            val mark = mark(episode.bvid, episode.cid) ?: continue
            if (mark.positionMs > 0) put(episode, mark)
        }
    }

    @Synchronized
    fun mark(bvid: String, cid: Long): PlaybackMark? = when (val entry = stored.opt(key(bvid, cid))) {
        is JSONObject -> PlaybackMark(entry.optLong("pos", 0), entry.optLong("at", 0), entry.optLong("duration", 0))
        is Number -> PlaybackMark(entry.toLong(), 0)
        else -> null
    }

    private var dirty = stored.optJSONObject(ResumeKey) != null
    private var lastFlushAt = 0L
    private data class Dismissal(val entry: ResumePlayback, val index: Int)
    private var dismissal: Dismissal? = null

    init {
        if (dirty) flush()
    }

    @Synchronized
    fun read(bvid: String, cid: Long): Long = when (val value = stored.opt(key(bvid, cid))) {
        is JSONObject -> value.optLong("pos", 0L)
        is Number -> value.toLong()
        else -> 0L
    }

    @Synchronized
    fun write(bvid: String, cid: Long, positionMs: Long, recent: ResumePlayback? = null) {
        if (bvid.isBlank() || cid <= 0 || positionMs < 5_000) return
        val now = System.currentTimeMillis()
        val key = key(bvid, cid)
        val previousDuration = stored.optJSONObject(key)?.optLong("duration", 0) ?: 0L
        val duration = recent?.durationMs?.takeIf { it > 0 } ?: previousDuration
        if (read(bvid, cid) != positionMs || duration != previousDuration) {
            stored.put(key, JSONObject().put("pos", positionMs).put("at", now).put("duration", duration))
            val keys = stored.keys().asSequence().filter { it != ResumeKey }.toList()
            if (keys.size > 40) {
                keys.sortedBy { stored.optJSONObject(it)?.optLong("at", 0L) ?: 0L }
                    .take(keys.size - 40)
                    .forEach(stored::remove)
            }
            dirty = true
            positionChanges.value++
        }
        val hidden = dismissal?.entry
        if (recent != null && recent.mediaKey == key && (hidden?.mediaKey != key || hidden.accountKey != recent.accountKey)) {
            val valid = playbackResumePosition(positionMs, recent.durationMs) > 0L
            if (!valid || _recent.value.firstOrNull() != recent) {
                val others = _recent.value.filterNot { it.mediaKey == key && it.accountKey == recent.accountKey }
                setRecent(if (valid) listOf(recent) + others else others, recent.accountKey)
            }
        }
        if (now - lastFlushAt >= 5_000) flush(now)
    }

    @Synchronized
    fun begin(bvid: String, cid: Long) {
        if (dismissal?.entry?.mediaKey == key(bvid, cid)) dismissal = null
    }

    @Synchronized
    fun dismiss(bvid: String, cid: Long, accountKey: String? = null): ResumePlayback? {
        val id = key(bvid, cid)
        val index = _recent.value.indexOfFirst { it.mediaKey == id && it.accountKey == accountKey }
        if (index < 0) return null
        val previous = _recent.value[index]
        dismissal = Dismissal(previous, index)
        setRecent(_recent.value.toMutableList().apply { removeAt(index) }, accountKey)
        flush()
        return previous
    }

    @Synchronized
    fun undoDismiss(previous: ResumePlayback): Boolean {
        val video = previous.video
        val removed = dismissal?.takeIf { it.entry == previous } ?: return false
        val position = read(video.bvid, video.cid)
        if (playbackResumePosition(position, previous.durationMs) == 0L) return false
        dismissal = null
        val restored = _recent.value.toMutableList()
        restored.add(removed.index.coerceAtMost(restored.size), previous.copy(positionMs = position))
        setRecent(restored, previous.accountKey)
        flush()
        return true
    }

    private fun setRecent(items: List<ResumePlayback>, accountKey: String?) {
        if (items == _recent.value) return
        var count = 0
        val retained = items.filter { it.accountKey != accountKey || ++count <= RecentLimit }
        _recent.value = retained
        _resume.value = retained.firstOrNull()
        dirty = true
    }

    @Synchronized
    fun flush(now: Long = System.currentTimeMillis()) {
        if (!dirty) return
        val array = JSONArray()
        _recent.value.forEach { array.put(it.toJson()) }
        stored.put(ResumeKey, array)
        if (runCatching { file.writeTextAtomic(stored.toString()) }.isSuccess) {
            dirty = false
            lastFlushAt = now
        }
    }

    private fun key(bvid: String, cid: Long) = "$bvid:$cid"

    private companion object {
        const val ResumeKey = "_continue"
        const val RecentLimit = 8
    }
}

internal fun ResumePlayback.toJson() = JSONObject()
    .put("bvid", video.bvid)
    .put("cid", video.cid)
    .put("title", video.title)
    .put("cover", video.cover)
    .put("author", video.author)
    .put("mid", video.ownerMid)
    .put("part", partLabel)
    .put("episode", episodeId)
    .put("position", positionMs)
    .put("duration", durationMs)
    .put("account", accountKey)

internal fun JSONObject.toPlayback(requireResume: Boolean = true): ResumePlayback? {
    val bvid = optString("bvid")
    val cid = optLong("cid", 0L)
    val title = optString("title")
    val position = optLong("position", 0L)
    val duration = optLong("duration", 0L)
    if (bvid.isBlank() || cid <= 0 || title.isBlank() || position < 0 ||
        (requireResume && playbackResumePosition(position, duration) == 0L)) return null
    return ResumePlayback(
        video = VideoItem(
            bvid = bvid,
            cid = cid,
            title = title,
            cover = optString("cover"),
            author = optString("author"),
            ownerMid = optLong("mid", 0L),
        ),
        partLabel = optString("part"),
        episodeId = optLong("episode", 0L),
        positionMs = position,
        durationMs = duration,
        accountKey = optString("account").ifBlank { null },
    )
}
