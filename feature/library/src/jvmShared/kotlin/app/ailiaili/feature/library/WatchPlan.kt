package app.ailiaili.feature.library

import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.model.QUEUE_COUNTDOWN_SECONDS
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.watchLaterStartMs
import kotlin.math.ceil

internal enum class WatchStage(val label: String) {
    All("全部"), New("未看"), Started("没看完"), Finished("已看完")
}

internal fun VideoItem.stage(): WatchStage? {
    val progress = historyProgressSec ?: return null
    return when {
        progress == -1 || durationSec > 0 && progress >= durationSec -> WatchStage.Finished
        progress > 0 -> WatchStage.Started
        progress == 0 -> WatchStage.New
        else -> null
    }
}

internal enum class LaterOrder(val label: String) {
    Recent("最近加入"), Oldest("最早加入"), Short("剩余最短"), Long("剩余最长")
}

internal fun VideoItem.watchSeconds(speed: Float): Int {
    val remaining = durationSec - watchLaterStartMs() / 1000
    return ceil(remaining.coerceAtLeast(0) / speed.coerceIn(.25f, 4f).toDouble()).toInt()
}

internal fun laterProgress(videos: List<VideoItem>, recent: List<ResumePlayback>): List<VideoItem> {
    val marks = recent.associateBy { it.mediaKey }
    return videos.map { item ->
        val mark = marks["${item.bvid}:${item.cid}"]
        if (mark == null || item.stage() == WatchStage.Finished) item else item.copy(
            historyProgressSec = maxOf(item.historyProgressSec ?: 0, (mark.positionMs / 1000).toInt()),
            durationSec = (mark.durationMs / 1000).toInt().takeIf { it > 0 } ?: item.durationSec,
        )
    }
}

internal fun laterResults(
    items: List<VideoItem>, query: String, stage: WatchStage, order: LaterOrder, pins: List<String>,
): List<VideoItem> {
    val words = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
    val filtered = items.filter { item ->
        (stage == WatchStage.All || item.stage() == stage) && words.all {
            item.title.contains(it, true) || item.author.contains(it, true) || item.bvid.contains(it, true) ||
                item.aid > 0 && "av${item.aid}".equals(it, true)
        }
    }
    val sorted = when (order) {
        LaterOrder.Recent -> filtered.sortedByDescending { it.watchLaterAddedAt }
        LaterOrder.Oldest -> filtered.asReversed().sortedBy { it.watchLaterAddedAt.takeIf { t -> t > 0 } ?: Long.MAX_VALUE }
        LaterOrder.Short -> filtered.sortedBy { it.watchSeconds(1f).takeIf { t -> t > 0 } ?: Int.MAX_VALUE }
        LaterOrder.Long -> filtered.sortedByDescending { it.watchSeconds(1f) }
    }
    if (pins.isEmpty() || order != LaterOrder.Recent) return sorted
    val ranks = pins.withIndex().associate { it.value to it.index }
    return sorted.sortedBy { ranks[it.stableKey] ?: Int.MAX_VALUE }
}

internal fun watchPlan(
    videos: List<VideoItem>, minutes: Int, skipped: Set<String>, fixed: List<VideoItem> = emptyList(),
    speed: Float = 1f, autoPlay: Boolean = false,
): List<VideoItem> {
    val gap = if (autoPlay) QUEUE_COUNTDOWN_SECONDS else 0
    val chosen = fixed.distinctBy { it.stableKey }
    val limit = minutes.coerceIn(0, 180) * 60 + gap - chosen.sumOf { it.watchSeconds(speed) + gap }
    if (limit <= gap || chosen.any { it.durationSec <= 0 }) return chosen
    val picked = IntArray(limit + 1) { -1 }
    val keys = chosen.mapTo(hashSetOf()) { it.stableKey }
    picked[0] = 0
    var best = 0
    for ((index, video) in videos.withIndex()) {
        val length = video.watchSeconds(speed) + gap
        if (video.isLive || video.bvid.isBlank() || length <= gap || length > limit ||
            video.stage() == WatchStage.Finished || video.stableKey in skipped || !keys.add(video.stableKey)) continue
        for (total in minOf(best + length, limit) downTo length) {
            if (picked[total] == -1 && picked[total - length] != -1) {
                picked[total] = index
                best = maxOf(best, total)
            }
        }
        if (best == limit) break
    }
    val result = mutableListOf<VideoItem>()
    while (best > 0) {
        val item = videos[picked[best]]
        result.add(item)
        best -= item.watchSeconds(speed) + gap
    }
    return chosen + result.asReversed()
}

internal data class WatchMix(
    val minutes: Int = 20,
    val fixed: List<String> = emptyList(),
    val skipped: Set<String> = emptySet(),
    val fill: Boolean = true,
) {
    fun toggle(key: String) = copy(fixed = if (key in fixed) fixed - key else fixed + key, skipped = skipped - key)
    fun exclude(key: String) = copy(fixed = fixed - key, skipped = skipped + key)
    fun build(all: List<VideoItem>, shown: List<VideoItem>, speed: Float, autoPlay: Boolean): WatchLineup {
        val byKey = all.associateBy { it.stableKey }
        val chosen = fixed.mapNotNull { byKey[it] }
        val plan = if (!fill) chosen else watchPlan(shown, minutes, skipped, chosen, speed, autoPlay)
        return WatchLineup(plan, minutes, speed, autoPlay)
    }
}

internal data class WatchLineup(
    val videos: List<VideoItem>, val minutes: Int, val speed: Float, val autoPlay: Boolean,
) {
    val seconds = videos.sumOf { it.watchSeconds(speed) } +
        if (autoPlay) QUEUE_COUNTDOWN_SECONDS * (videos.size - 1).coerceAtLeast(0) else 0
    val unknown = videos.any { it.durationSec <= 0 }
    val remaining = minutes * 60 - seconds
}
