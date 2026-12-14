package app.ailiaili.feature.library

import app.ailiaili.core.data.*
import app.ailiaili.core.model.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal val VideoItem.partKey get() = "$bvid/$cid"

internal fun OfflineVideo.asPlanItem() = VideoItem(
    bvid = entry.bvid, cid = entry.cid, title = entry.title.ifBlank { entry.bvid }, cover = entry.cover,
    durationSec = (duration / 1000).toInt(),
)

internal data class PlanVideo(
    val video: VideoItem,
    val file: CacheEntry? = null,
    val phase: DownloadPhase? = null,
    val position: Long = 0L,
) {
    val key = video.partKey
    val duration = file?.durationMs?.takeIf { it > 0 } ?: video.durationSec * 1000L
    val finished = playbackReachedEnd(position, duration)
    val seconds = ((duration - playbackResumePosition(position, duration) + 999) / 1000).coerceAtLeast(0).toInt()
    val missing = file == null && phase == null
    val status get() = when {
        file != null -> "可离线"
        phase == DownloadPhase.Failed -> "下载失败"
        phase == DownloadPhase.Paused -> "已暂停"
        phase == DownloadPhase.Queued -> "等待中"
        phase != null -> "下载中"
        else -> "待下载"
    }
}

internal fun fillOfflinePlan(selected: List<PlanVideo>, candidates: List<PlanVideo>, minutes: Int): List<VideoItem> {
    val left = minutes.coerceIn(1, 360) * 60 - selected.sumOf { it.seconds }
    if (left <= 0 || selected.any { it.seconds == 0 }) return emptyList()
    val keys = selected.mapTo(hashSetOf()) { it.key }
    val options = candidates.filter { !it.finished && it.seconds in 1..left && keys.add(it.key) }
        .sortedByDescending { it.file != null }
    val picked = IntArray(left + 1) { -1 }
    picked[0] = 0
    var best = 0
    for ((i, item) in options.withIndex()) {
        val length = item.seconds
        for (sum in minOf(best + length, left) downTo length) {
            if (picked[sum] == -1 && picked[sum - length] >= 0) {
                picked[sum] = i
                best = maxOf(best, sum)
            }
        }
        if (best == left) break
    }
    val extra = mutableListOf<VideoItem>()
    while (best > 0) {
        val chosen = options[picked[best]]
        extra += chosen.video
        best -= chosen.seconds
    }
    return extra.asReversed()
}

internal fun offlineRequests(
    videos: List<PlanVideo>, quality: Int, dir: String?, danmaku: Boolean, subtitles: Boolean,
): List<DownloadRequest> = videos.filter { it.missing && it.video.cid > 0 }.distinctBy { it.key }.map {
    val video = it.video
    DownloadRequest(video.bvid, video.cid, video.title, video.cover, quality, aid = video.aid,
        destination = dir, includeDanmaku = danmaku, includeSubtitles = subtitles)
}

internal suspend fun planLink(text: String, repo: BiliRepository): VideoItem {
    val parsed = UrlParser.parse(text)
    val hit = if (parsed is UrlHit.ShortLink) repo.resolveShortLink(parsed).getOrThrow() else parsed
    require(hit is UrlHit.Video) { "无法识别视频链接" }
    currentCoroutineContext().ensureActive()
    val detail = repo.video(hit.bvid).getOrThrow()
    val number = hit.page ?: 1
    val part = detail.pages.firstOrNull { it.page == number }
    val cid = part?.cid ?: detail.cid.takeIf { number == 1 } ?: error("没有这个分 P")
    check(cid > 0 && detail.bvid.isNotBlank())
    val title = if (part != null && detail.pages.size > 1) "${detail.title} · P$number ${part.part}" else detail.title
    return VideoItem(bvid = detail.bvid, cid = cid, aid = detail.aid, title = title, cover = detail.pic,
        durationSec = part?.durationSec?.takeIf { it > 0 } ?: detail.durationSec)
}
