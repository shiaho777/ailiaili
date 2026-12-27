package app.ailiaili.core.designsystem

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.cdnThumb
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.intercept.Interceptor
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import coil3.toUri
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import ui.feice.mochi.navigation.rememberMochiNavSettled

internal data class VideoThumbnail(val url: String, val width: Int, val height: Int) {
    fun request(context: PlatformContext) = ImageRequest.Builder(context)
        .data(url)
        .size(width, height)
        .scale(Scale.FILL)
        .precision(Precision.INEXACT)
        .crossfade(140)
        .build()
}

internal fun gridThumbnail(cover: String, cellWidthPx: Int?): VideoThumbnail {
    val width = when {
        cellWidthPx == null -> 800
        cellWidthPx <= 320 -> 320
        cellWidthPx <= 480 -> 480
        cellWidthPx <= 640 -> 640
        else -> 800
    }
    val height = width * 9 / 16
    return VideoThumbnail(cdnThumb(cover, width, height), width, height)
}

internal fun rowThumbnail(cover: String, coverWidth: Dp): VideoThumbnail {
    val width = (coverWidth.value * 2).toInt().coerceAtLeast(1)
    val height = (width * 10 / 16).coerceAtLeast(1)
    return VideoThumbnail(cdnThumb(cover, width, height), width, height)
}

internal class ThumbnailRequests : Interceptor {
    private class Entry(val lock: Mutex = Mutex(), var users: Int = 0)
    private val active = mutableMapOf<String, Entry>()

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data as? String ?: return chain.proceed()
        if (!url.contains(".hdslb.com/") || !url.toUri().isPublicThumbnail()) return chain.proceed()
        val entry = synchronized(active) { active.getOrPut(url) { Entry() }.also { it.users++ } }
        try {
            return entry.lock.withLock { chain.proceed() }
        } finally {
            synchronized(active) { if (--entry.users == 0) active.remove(url) }
        }
    }
}

internal fun upcomingIndices(count: Int, first: Int, last: Int, columns: Int, backwards: Boolean): List<Int> {
    if (columns <= 0 || first > last || last < 0 || first >= count) return emptyList()
    val limit = (columns * 3).coerceIn(6, 16)
    return if (backwards) (first - 1 downTo maxOf(0, first - limit)).toList()
    else (last + 1 until minOf(count, last + 1 + limit)).toList()
}

private val prefetchSlots = Semaphore(3)

internal data class ThumbnailWindow(val visible: IntRange, val upcoming: List<Int>)

internal fun thumbnailWindow(count: Int, first: Int, last: Int, columns: Int, backwards: Boolean) =
    ThumbnailWindow(first.coerceAtLeast(0)..minOf(count - 1, last), upcomingIndices(count, first, last, columns, backwards))

@Composable
private fun PrefetchThumbnails(indices: () -> ThumbnailWindow?, thumbnail: (Int) -> VideoThumbnail) {
    val context = LocalPlatformContext.current
    val currentIndices by rememberUpdatedState(indices)
    val currentThumbnail by rememberUpdatedState(thumbnail)
    val settled = rememberMochiNavSettled()
    LaunchedEffect(context, settled) {
        val loader = SingletonImageLoader.get(context)
        val requests = mutableMapOf<VideoThumbnail, Job>()
        val started = mutableSetOf<VideoThumbnail>()
        snapshotFlow {
            if (settled.value) currentIndices()?.let { it to currentThumbnail } else null
        }.collect { window ->
            val covers = window?.first?.upcoming?.mapTo(linkedSetOf(), window.second).orEmpty()
            val visible = if (window == null || started.isEmpty()) emptySet()
                else window.first.visible.mapTo(mutableSetOf(), window.second)
            requests.keys.filter { it !in covers && !(it in started && it in visible) }.forEach { cover ->
                requests.remove(cover)?.cancel()
            }
            for (cover in covers) {
                if (cover in requests || !cover.url.toUri().isPublicThumbnail()) continue
                requests[cover] = launch {
                    prefetchSlots.withPermit {
                        started.add(cover)
                        try {
                            loader.execute(cover.request(context))
                        } finally {
                            started.remove(cover)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrepareVisibleVideos(items: List<VideoItem>, indices: () -> Sequence<Int>) {
    val stage = LocalVisibleVideos.current ?: return
    val window = LocalWindowInfo.current
    val settled = rememberMochiNavSettled()
    val currentItems by rememberUpdatedState(items)
    val currentIndices by rememberUpdatedState(indices)
    LaunchedEffect(stage, window, settled) {
        snapshotFlow {
            if (!window.isWindowFocused || !settled.value) emptyList()
            else currentIndices().mapNotNull { currentItems.getOrNull(it) }
                .filter { !it.isLive && it.cid > 0 && it.bvid.isNotBlank() }
                .distinctBy { it.bvid to it.cid }.take(6).toList()
        }.distinctUntilChangedBy { videos -> videos.map { it.bvid to it.cid } }.collectLatest { candidates ->
            if (candidates.isNotEmpty()) {
                delay(180)
                stage(candidates)
            }
        }
    }
}

@Composable
internal fun PrefetchGridCovers(
    items: List<VideoItem>,
    grid: LazyGridState,
    header: Int,
    columns: VideoColumns,
    canPlay: Boolean,
) {
    if (canPlay) PrepareVisibleVideos(items) {
        if (grid.isScrollInProgress) emptySequence() else with(grid.layoutInfo) {
            visibleItemsInfo.asSequence().filter {
                it.offset.y >= viewportStartOffset && it.offset.y + it.size.height <= viewportEndOffset
            }.map { it.index - header }
        }
    }
    PrefetchThumbnails(indices = {
        val visible = grid.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) null else thumbnailWindow(items.size, visible.first().index - header,
            visible.last().index - header, columns.count, grid.lastScrolledBackward)
    }) { gridThumbnail(items[it].cover, columns.widthAt(it)) }
}

@Composable
fun PrefetchVideoRows(items: List<VideoItem>, list: LazyListState, coverWidth: Dp, canPlay: Boolean = true) {
    if (canPlay) PrepareVisibleVideos(items) {
        if (list.isScrollInProgress) emptySequence() else with(list.layoutInfo) {
            visibleItemsInfo.asSequence().filter {
                it.offset >= viewportStartOffset && it.offset + it.size <= viewportEndOffset
            }.map { it.index }
        }
    }
    PrefetchThumbnails(indices = {
        val visible = list.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) null else thumbnailWindow(items.size, visible.first().index,
            visible.last().index, 1, list.lastScrolledBackward)
    }) { rowThumbnail(items[it].cover, coverWidth) }
}
