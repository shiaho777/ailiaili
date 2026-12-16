package app.ailiaili.core.data

import app.ailiaili.core.model.BangumiEpisode
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.playbackResumePosition
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    fun episodePositions(episodes: List<BangumiEpisode>, accountKey: String? = null): Map<BangumiEpisode, PlaybackMark> = buildMap {
        for (episode in episodes) {
            val mark = mark(episode.bvid, episode.cid, accountKey) ?: continue
            if (mark.positionMs > 0) put(episode, mark)
        }
    }

    @Synchronized
    fun mark(bvid: String, cid: Long, accountKey: String? = null): PlaybackMark? = when (val entry = stored.opt(positionKey(accountKey, key(bvid, cid)))) {
        is JSONObject -> PlaybackMark(entry.optLong("pos", 0), entry.optLong("at", 0), entry.optLong("duration", 0))
        is Number -> PlaybackMark(entry.toLong(), 0)
        else -> null
    }

    private var dirty = stored.optJSONObject(ResumeKey) != null
    private val writer = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val writeLock = Any()
    private var lastFlushAt = 0L
    private var pending = false
    private data class Dismissal(val entry: ResumePlayback, val index: Int)
    private val dismissals = mutableMapOf<String?, Dismissal>()

    init {
        val legacy = stored.keys().asSequence().filter { ':' in it && '|' !in it }.toList()
        for (media in legacy) {
            val old = stored.opt(media)
            val cards = _recent.value.filter { it.mediaKey == media }
            if (cards.isEmpty()) {
                stored.put(positionKey(initialAccount, media), old)
            } else {
                for (card in cards) {
                    val at = (old as? JSONObject)?.optLong("at", 0L) ?: 0L
                    stored.put(positionKey(card.accountKey, media), JSONObject()
                        .put("pos", card.positionMs).put("duration", card.durationMs).put("at", at))
                }
            }
            stored.remove(media)
            dirty = true
        }
        if (dirty) flush()
    }

    private fun positionKey(account: String?, media: String) = "${account.orEmpty()}|$media"

    fun read(bvid: String, cid: Long, accountKey: String? = null): Long =
        mark(bvid, cid, accountKey)?.positionMs ?: 0L

    @Synchronized
    fun write(bvid: String, cid: Long, positionMs: Long, recent: ResumePlayback? = null, accountKey: String? = recent?.accountKey) {
        if (bvid.isBlank() || cid <= 0 || positionMs < 5_000) return
        val now = System.currentTimeMillis()
        val media = key(bvid, cid)
        val key = positionKey(accountKey, media)
        val previous = mark(bvid, cid, accountKey)
        val duration = recent?.durationMs?.takeIf { it > 0 } ?: previous?.durationMs ?: 0L
        if (previous == null || previous.positionMs != positionMs || previous.durationMs != duration) {
            stored.put(key, JSONObject().put("pos", positionMs).put("at", now).put("duration", duration))
            if (previous == null) trimPositions(accountKey, key)
            dirty = true
            if (previous == null || previous.positionMs / 1000 != positionMs / 1000 || previous.durationMs != duration ||
                duration > 0 && (previous.positionMs >= duration) != (positionMs >= duration)
            ) positionChanges.value++
        }
        val hidden = dismissals[accountKey]?.entry
        val card = recent ?: _recent.value.firstOrNull { it.accountKey == accountKey && it.mediaKey == media }
            ?.copy(positionMs = positionMs)
        if (card != null && card.accountKey == accountKey && card.mediaKey == media && hidden?.mediaKey != media) {
            val valid = playbackResumePosition(positionMs, card.durationMs) > 0L
            if (!valid || _recent.value.firstOrNull() != card) {
                val others = _recent.value.filterNot { it.mediaKey == media && it.accountKey == accountKey }
                setRecent(if (valid) listOf(card) + others else others, accountKey)
            }
        }
        if (dirty && !pending && (now < lastFlushAt || now - lastFlushAt >= 5_000)) {
            pending = true
            writer.launch {
                try {
                    flush()
                } finally {
                    synchronized(this@PlaybackMemory) { pending = false }
                }
            }
        }
    }

    private fun trimPositions(account: String?, current: String) {
        val prefix = positionKey(account, "")
        val others = stored.keys().asSequence().filter { it != current && it.startsWith(prefix) }.toList()
        if (others.size < PositionLimit) return
        others.sortedBy { stored.optJSONObject(it)?.optLong("at", 0L) ?: 0L }
            .take(others.size - PositionLimit + 1)
            .forEach(stored::remove)
    }

    @Synchronized
    fun begin(bvid: String, cid: Long, accountKey: String? = null) {
        if (dismissals[accountKey]?.entry?.mediaKey == key(bvid, cid)) dismissals.remove(accountKey)
    }

    fun dismiss(bvid: String, cid: Long, accountKey: String? = null): ResumePlayback? = synchronized(this) {
        val id = key(bvid, cid)
        val index = _recent.value.indexOfFirst { it.mediaKey == id && it.accountKey == accountKey }
        if (index < 0) return null
        val previous = _recent.value[index]
        dismissals[accountKey] = Dismissal(previous, index)
        setRecent(_recent.value.toMutableList().apply { removeAt(index) }, accountKey)
        previous
    }.also { flush() }

    fun undoDismiss(previous: ResumePlayback): Boolean = synchronized(this) {
        val video = previous.video
        val removed = dismissals[previous.accountKey]?.takeIf { it.entry == previous } ?: return false
        val position = read(video.bvid, video.cid, previous.accountKey)
        if (playbackResumePosition(position, previous.durationMs) == 0L) return false
        dismissals.remove(previous.accountKey)
        val restored = _recent.value.toMutableList()
        restored.add(removed.index.coerceAtMost(restored.size), previous.copy(positionMs = position))
        setRecent(restored, previous.accountKey)
        true
    }.also { flush() }

    private fun setRecent(items: List<ResumePlayback>, accountKey: String?) {
        if (items == _recent.value) return
        var count = 0
        val retained = items.filter { it.accountKey != accountKey || ++count <= RecentLimit }
        _recent.value = retained
        _resume.value = retained.firstOrNull()
        dirty = true
    }

    fun flush(now: Long = System.currentTimeMillis()) {
        synchronized(writeLock) {
            val snapshot = synchronized(this) {
                if (!dirty) return
                val array = JSONArray()
                _recent.value.forEach { array.put(it.toJson()) }
                stored.put(ResumeKey, array)
                val json = stored.toString()
                dirty = false
                lastFlushAt = now
                json
            }
            try {
                file.writeTextAtomic(snapshot)
            } catch (_: Exception) {
                synchronized(this) { dirty = true }
            }
        }
    }

    private fun key(bvid: String, cid: Long) = "$bvid:$cid"

    private companion object {
        const val ResumeKey = "_continue"
        const val RecentLimit = 8
        const val PositionLimit = 40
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
