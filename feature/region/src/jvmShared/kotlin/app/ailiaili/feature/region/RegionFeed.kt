package app.ailiaili.feature.region

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import kotlinx.coroutines.launch

@Composable
internal fun RegionFeed(
    name: String,
    wide: Boolean,
    listMode: Boolean,
    pages: Map<Int, RegionPage>,
    more: () -> Unit,
    retry: () -> Unit,
    refresh: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit,
    onSearch: (String) -> Unit,
) {
    val raw = remember(pages) { blendRegions(pages.mapValues { it.value.items }) }
    val allowed = rememberFilteredVideos(raw)
    var filter by rememberSaveable(stateSaver = filterSaver) { mutableStateOf(RegionFilter()) }
    val shown = remember(filter, allowed) { filter.apply(allowed) }
    val grid = rememberLazyGridState()
    val list = rememberLazyListState()
    val bottom = shellBottomClearance()
    val scope = rememberCoroutineScope()
    val wheel = LocalWheelSpeed.current
    val editor = rememberContentFilterEditor()
    val loading = pages.values.any { it.loading || it.fresh }
    val failed = pages.filterValues { it.error != null }
    val error = failed.takeIf { it.isNotEmpty() }?.let {
        it.keys.joinToString("、", limit = 3, truncated = "等") { id -> regions[id]?.name.orEmpty() } +
            " · " + it.values.first().error
    }
    val canLoad = pages.values.any { it.next != null }
    val automatic = !filter.manual && error == null && canLoad && !loading
    val refreshError = failed.values.any { it.retryPage == 1 }
    val revision = pages.map { (id, page) -> id to page.revision }
    fun top() {
        grid.requestScrollToItem(0)
        list.requestScrollToItem(0)
    }
    var previousMode by rememberSaveable { mutableStateOf(listMode) }
    LaunchedEffect(listMode) {
        if (previousMode != listMode) {
            if (listMode) list.requestScrollToItem(grid.firstVisibleItemIndex)
            else grid.requestScrollToItem(list.firstVisibleItemIndex)
            previousMode = listMode
        }
    }
    var lastRevision by remember { mutableStateOf(revision) }
    var previousCount by remember { mutableIntStateOf(raw.size) }
    LaunchedEffect(revision, raw.size) {
        if (lastRevision != revision || filter.sort != RegionSort.Recommended && raw.size > previousCount) top()
        previousCount = raw.size
        lastRevision = revision
    }
    if (listMode && shown.isNotEmpty()) PrefetchVideoRows(shown, list, if (wide) 148.dp else 108.dp)
    LoadMoreOnScroll(shown.size, if (automatic && listMode) more else null) {
        list.layoutInfo.visibleItemsInfo.lastOrNull()?.index
    }
    FilterAutoLoad(raw.isNotEmpty() && allowed.isEmpty(), automatic, loading, more)
    val footer: (@Composable () -> Unit)? = if (!refreshError && (canLoad || error != null || loading)) {
        { BiliPaginationFooter(loading, error, if (error != null) retry else more) }
    } else null
    Column(Modifier.fillMaxSize()) {
        RegionTools(name, wide, pages.size, shown.size, allowed.size, filter,
            { filter = it; top() },
            onMore = if (canLoad && !loading && error == null) more else null,
            onPlay = { onPlayAll(shown) }, onSearch = onSearch)
        if (refreshError && raw.isNotEmpty()) {
            BiliPaginationFooter(loading, error, retry, retryLabel = "重试失败分区")
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AliTabContent(listMode to filter.sort, Modifier.fillMaxSize()) {
                LoadBox(loading, error, raw.isEmpty(), "这个分区暂时没有内容", retry,
                    onRefresh = refresh, refreshing = raw.isNotEmpty() && pages.values.any { it.fresh }) {
                    when {
                        shown.isEmpty() -> StageLazyColumn(Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = bottom)) {
                            item {
                                if (allowed.isEmpty()) {
                                    AliStageNotice("当前视频已被内容筛选隐藏", ContentFilter.summary(),
                                        Icons.Filled.FilterList, actionLabel = "调整内容筛选", onAction = editor)
                                } else {
                                    AliStageNotice("已加载的视频中没有匹配项", if (canLoad) "可以加载更多视频继续查找" else null,
                                        Icons.Filled.Search, actionLabel = "清除筛选", onAction = {
                                            filter = RegionFilter(sort = filter.sort)
                                            top()
                                        })
                                }
                            }
                            if (footer != null) item { footer() }
                        }
                        listMode -> StageLazyColumn(
                            state = list,
                            modifier = Modifier.fillMaxSize().testTag("region-list").smoothWheelScroll(list, wheel),
                            contentPadding = PaddingValues(bottom = bottom + 16.dp, top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(shown, key = { it.stableKey }) { video ->
                                RegionVideoRow(video, wide, pages.size > 1, onVideo, onAuthor)
                            }
                            if (footer != null) item { footer() }
                        }
                        else -> VideoGrid(
                            shown, onVideo, onAuthor, state = grid,
                            modifier = Modifier.testTag("region-grid"),
                            compact = wide, onLoadMore = if (automatic) more else null,
                            contentPadding = PaddingValues(top = 4.dp, bottom = bottom + 20.dp),
                            footer = footer,
                        )
                    }
                }
            }
            val away by remember(listMode) {
                derivedStateOf { (if (listMode) list.firstVisibleItemIndex else grid.firstVisibleItemIndex) > 0 }
            }
            if (away && shown.isNotEmpty()) {
                BiliFloatButton(Icons.Filled.KeyboardArrowUp, "回到顶部",
                    Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = bottom + 14.dp)) {
                    scope.launch { if (listMode) list.animateScrollToItem(0) else grid.animateScrollToItem(0) }
                }
            }
        }
    }
}

@Composable
private fun RegionVideoRow(
    video: VideoItem,
    wide: Boolean,
    mixed: Boolean,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
) {
    VideoListRow(
        video.title, video.cover, { onVideo(video) }, badge = video.durationText,
        playback = video,
        author = video.author, ownerMid = video.ownerMid, aid = video.aid,
        coverWidth = if (wide) 148.dp else 108.dp, panel = true,
        meta = {
            val interaction = remember { MutableInteractionSource() }
            val details = listOfNotNull(
                video.reason.takeIf { mixed },
                video.viewCount.takeIf { it > 0 }?.let { "${formatCount(it)} 播放" },
                video.pubdate.takeIf { it > 0 }?.let { formatRelativeTime(it) },
            ).joinToString(" · ")
            Column {
                if (video.author.isNotBlank()) Text(video.author,
                    Modifier.aliControlFeedback(interaction, leadingMark = true)
                        .clickable(interaction, null, enabled = video.ownerMid > 0, role = Role.Button) { onAuthor(video) },
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (details.isNotEmpty()) Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}
