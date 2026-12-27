package app.ailiaili.feature.player

import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoPage
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class PlaybackSelection(val detail: VideoDetail, val startMs: Long?)

internal fun List<VideoPage>.openingPage(page: Int?, requested: Long, default: Long?): VideoPage? =
    firstOrNull { it.page == page }
        ?: firstOrNull { it.cid == requested }
        ?: firstOrNull { it.cid == default }
        ?: firstOrNull()

internal class PlaybackResolver(
    private val loadVideo: suspend (String) -> Result<VideoDetail>,
    private val loadPages: suspend (String) -> Result<List<VideoPage>>,
) {
    suspend fun resolve(
        video: VideoItem,
        startPage: Int? = null,
        startMs: Long? = null,
        loadPartsOnFailure: Boolean = true,
        preparedDetail: Result<VideoDetail>? = null,
    ): Result<PlaybackSelection> {
        val result = preparedDetail ?: loadVideo(video.bvid)
        currentCoroutineContext().ensureActive()
        val loaded = result.getOrNull()
        val pages = when {
            loaded != null -> loaded.pages
            loadPartsOnFailure || video.cid <= 0 -> loadPages(video.bvid).getOrNull().orEmpty()
            else -> emptyList()
        }.filter { it.cid > 0 }
        currentCoroutineContext().ensureActive()
        val page = pages.openingPage(startPage, video.cid, loaded?.cid)
        val cid = page?.cid ?: video.cid.takeIf { it > 0 } ?: loaded?.cid?.takeIf { it > 0 }
            ?: return Result.failure(result.exceptionOrNull() ?: IllegalStateException("没有可播放的分P"))
        val detail = loaded?.copy(cid = cid, pages = pages) ?: video.fallbackDetail(cid, page, pages)
        val position = startMs?.takeIf {
            it >= 0 && (video.cid <= 0 || video.cid == cid) && (startPage == null || startPage == page?.page)
        }
        return Result.success(PlaybackSelection(detail, position))
    }
}

private fun VideoItem.fallbackDetail(cid: Long, page: VideoPage?, pages: List<VideoPage>): VideoDetail {
    val duration = page?.durationSec?.takeIf { it > 0 } ?: durationSec
    val name = title.ifBlank { page?.part.orEmpty() }
    return VideoDetail(
        bvid = bvid,
        aid = aid,
        cid = cid,
        title = name.ifBlank { "播放" },
        pic = cover,
        owner = author,
        ownerMid = ownerMid,
        ownerFace = ownerFace,
        desc = "",
        viewCount = viewCount,
        likeCount = likeCount,
        danmakuCount = danmakuCount,
        coinCount = coinCount,
        favoriteCount = favoriteCount,
        shareCount = 0,
        hasFullStats = false,
        durationSec = duration,
        pages = pages.ifEmpty { listOf(VideoPage(cid, 1, name.ifBlank { "P1" }, duration)) },
        pubdate = pubdate,
    )
}
