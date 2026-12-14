package app.ailiaili.feature.dynamic

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.matchesSearch
import kotlinx.coroutines.launch

@Composable
internal fun FeedPane(
    vm: DynamicViewModel,
    tab: FeedTab,
    visible: Boolean,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onPost: (DynamicEntry) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit,
    onMark: (Set<String>) -> Unit,
) {
    val page = vm.page
    val grid = tab == FeedTab.Video
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val bottom = shellBottomClearance()
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var unread by rememberSaveable { mutableStateOf(false) }
    var original by rememberSaveable { mutableStateOf(false) }
    val source = rememberFilteredEntries(page.entries, ::entryAllowed)
    val stars = vm.stars.takeIf { vm.starredOnly }
    val term = query.trim()
    val filter = listOf(term, unread, original, page.revision)
    val rows = remember(source, filter, vm.read, stars, tab) {
        source.matching(tab, term, unread, original, vm.read, stars)
    }
    val videos = remember(rows) { rows.mapNotNull { it.video }.distinctBy { it.bvid } }
    val unreadKeys = remember(rows, vm.read) { rows.mapTo(linkedSetOf()) { it.readKey } - vm.read }
    val pending = rememberFilteredEntries(vm.pending?.entries.orEmpty(), ::entryAllowed)
    val fresh = remember(pending, source, filter, stars, vm.read) {
        val ids = source.mapTo(hashSetOf()) { it.id }
        pending.matching(tab, term, unread, original, vm.read, stars).count { it.id !in ids }
    }
    val noStars = stars?.isEmpty() == true
    var previous by remember { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (previous != filter) {
            previous = filter
            if (grid) gridState.scrollToItem(0) else listState.scrollToItem(0)
        }
    }
    var attempts by remember(filter, rows.size) { mutableIntStateOf(0) }
    LaunchedEffect(page, visible, page.cursor, rows.size, page.error, noStars, filter) {
        if (!visible || page.cursor == null || page.error != null || noStars || term.isNotBlank() || attempts >= 3) return@LaunchedEffect
        snapshotFlow {
            if (grid) gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            else listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
        }.collect { last ->
            if ((rows.isEmpty() || last != null && last >= rows.size - 3) && !page.loading && attempts < 3) {
                attempts++
                vm.loadMore()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val showPlay = maxWidth >= 452.dp
            val showRead = maxWidth >= 568.dp
            val compact = maxWidth < 314.dp
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
                BiliFilterChip(unread, { unread = !unread }, { Text(if (compact) "未读" else "未读 ${unreadKeys.size}") })
                if (!page.archive) BiliFilterChip(original, { original = !original }, { Text(if (compact) "原创" else "只看原创") })
                Spacer(Modifier.weight(1f))
                if (videos.isNotEmpty()) BiliHeaderAction(Icons.Filled.PlayArrow, "连播 ${videos.size} 条", {
                    rows.firstOrNull { it.video != null }?.let { vm.mark(setOf(it.readKey), true) }
                    onPlayAll(videos)
                }, showLabel = showPlay)
                if (unreadKeys.isNotEmpty()) BiliHeaderAction(Icons.Filled.DoneAll, "标为已读", { onMark(unreadKeys) },
                    showLabel = showRead, tonal = false)
                AliStageIconButton(if (searching) Icons.Filled.Close else Icons.Filled.Search,
                    if (searching) "退出搜索" else "搜索动态", {
                        searching = !searching
                        query = ""
                    })
            }
        }
        if (searching) {
            BiliSearchField(query, { query = it }, null, "搜索已加载的动态", Modifier.fillMaxWidth().padding(bottom = 8.dp),
                autoFocus = true, accessibilityLabel = "搜索已加载的动态")
        }
        if (page.error != null && page.entries.isNotEmpty() && page.reset) {
            BiliPaginationFooter(false, page.error, vm::loadMore, retryLabel = "重新刷新")
        }
        val padding = PaddingValues(top = 2.dp, bottom = bottom + 14.dp)
        val footer: @Composable () -> Unit = {
            if ((page.cursor != null && page.error == null) || (page.error != null && !page.reset)) {
                BiliPaginationFooter(page.loading, page.error, vm::loadMore)
            }
        }
        PullToRefreshBox(
            isRefreshing = page.loading && page.reset && page.initialized,
            onRefresh = vm::refresh,
            modifier = Modifier.weight(1f),
        ) {
            LoadBox(
                loading = !page.initialized && page.loading,
                error = page.error.takeIf { page.entries.isEmpty() },
                empty = page.entries.isEmpty() && (page.loading || page.error != null),
                emptyText = "暂无动态",
                onRetry = vm::loadMore,
            ) {
                if (rows.isEmpty()) {
                    val headline = when {
                        noStars -> "还没有星标 UP 主"
                        term.isNotEmpty() -> "已加载的动态中没有匹配项"
                        unread -> "当前没有未读动态"
                        source.isEmpty() && page.entries.isNotEmpty() -> "动态已被内容规则过滤"
                        else -> "暂无${if (tab == FeedTab.All) "动态" else tab.label}"
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                        item {
                            BiliEmptyState(headline, message = when {
                                noStars -> "在关注列表点亮星标，即可在这里集中浏览。"
                                term.isNotEmpty() && page.cursor != null -> "加载更多可继续查找。"
                                else -> null
                            }, action = {
                                if (noStars) BiliAssistChip("全部关注", { vm.select() })
                                else if (unread || original || term.isNotEmpty()) BiliAssistChip("清除筛选", {
                                    unread = false
                                    original = false
                                    query = ""
                                    searching = false
                                })
                            })
                        }
                        if (!noStars && page.entries.isNotEmpty()) item { footer() }
                        else if (!noStars && page.cursor != null) item { BiliPaginationFooter(page.loading, null, vm::loadMore) }
                    }
                } else if (grid) {
                    val byId = remember(rows) { rows.associateBy { it.video?.bvid } }
                    VideoGrid(
                        videos, { video ->
                            byId[video.bvid]?.let { vm.mark(setOf(it.readKey), true) }
                            onVideo(video)
                        }, onAuthor, state = gridState, contentPadding = padding, footer = footer,
                        extraMenuItems = { video, close ->
                            byId[video.bvid]?.let { entry ->
                                val opened = entry.readKey in vm.read
                                DropdownMenuItem(text = { Text(if (opened) "标为未读" else "标为已读") }, onClick = {
                                    close()
                                    vm.mark(setOf(entry.readKey), !opened)
                                })
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().testTag("dynamic-timeline").smoothWheelScroll(listState, LocalWheelSpeed.current),
                        contentPadding = padding,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(rows, key = { it.id }) { entry ->
                            val opened = entry.readKey in vm.read
                            fun mark() = vm.mark(setOf(entry.readKey), true)
                            DynamicEntryCard(
                                entry, { mark(); onVideo(it) }, onAuthor, { mark(); onPost(it) },
                                modifier = Modifier.animateItem(),
                                opened = opened,
                                onToggleRead = { vm.mark(setOf(entry.readKey), !opened) },
                                onFocus = if (vm.selected != null || entry.authorMid <= 0) null else ({
                                    vm.select(app.ailiaili.core.model.FollowUser(entry.authorMid, entry.authorName, entry.authorFace))
                                }),
                            )
                        }
                        item { footer() }
                    }
                }
            }
            if (page === vm.home && fresh > 0) {
                BiliHeaderAction(Icons.Filled.ArrowUpward, "$fresh 条新动态", vm::acceptUpdates,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
                        .aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.medium), showLabel = true)
            }
            val scrolled by remember(grid, gridState, listState) {
                derivedStateOf { if (grid) gridState.firstVisibleItemIndex > 5 else listState.firstVisibleItemIndex > 3 }
            }
            if (scrolled && rows.isNotEmpty()) {
                AliStageIconButton(Icons.Filled.ArrowUpward, "回到顶部", {
                    scope.launch { if (grid) gridState.animateScrollToItem(0) else listState.animateScrollToItem(0) }
                }, Modifier.align(Alignment.BottomEnd).padding(bottom = bottom + 12.dp, end = 8.dp), emphasized = true)
            }
        }
    }
}

@Composable
internal fun LivePane(vm: DynamicViewModel, rooms: List<VideoItem>, onVideo: (VideoItem) -> Unit, onAuthor: (VideoItem) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyLive by rememberSaveable { mutableStateOf(false) }
    val state = rememberLazyListState()
    val shown = remember(rooms, query, onlyLive) {
        rooms.filter { (!onlyLive || it.liveStatus == 1) && (query.isBlank() || it.matchesSearch(query.trim())) }
    }
    var previous by remember { mutableStateOf(query to onlyLive) }
    LaunchedEffect(query, onlyLive) {
        if (previous != (query to onlyLive)) state.scrollToItem(0)
        previous = query to onlyLive
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            BiliSearchField(query, { query = it }, null, "搜索主播或直播间", Modifier.weight(1f), accessibilityLabel = "搜索主播或直播间")
            BiliFilterChip(onlyLive, { onlyLive = !onlyLive }, { Text("只看开播") })
        }
        if (rooms.isNotEmpty() && vm.liveError != null) BiliPaginationFooter(false, vm.liveError, vm::refreshLive, retryLabel = "重试")
        LoadBox(vm.liveLoading && rooms.isEmpty(), vm.liveError.takeIf { rooms.isEmpty() }, shown.isEmpty(),
            if (query.isBlank()) "暂时没有直播" else "没有匹配的直播间", vm::refreshLive) {
            LazyColumn(
                Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current), state,
                contentPadding = PaddingValues(bottom = shellBottomClearance() + 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.roomId }) { room ->
                    val online = room.liveStatus == 1
                    VideoListRow(
                        title = if (online) room.title.ifBlank { room.author } else room.author,
                        cover = room.cover, coverWidth = 106.dp, panel = true,
                        badge = when (room.liveStatus) { 1 -> "直播中"; 2 -> "轮播"; else -> "未开播" },
                        onClick = { if (online || room.liveStatus == 2) onVideo(room) else onAuthor(room) },
                        author = room.author, ownerMid = room.ownerMid, videoActions = false,
                        meta = {
                            val caption = when {
                                online && room.viewCount > 0 -> "${room.author} · ${app.ailiaili.core.model.formatCount(room.viewCount)} 人气"
                                online -> room.author
                                room.liveStatus == 2 -> room.title
                                else -> "查看 UP 主主页"
                            }
                            Text(caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        },
                        trailing = { AliStageIconButton(Icons.Filled.Person, "打开主页 · ${room.author}", { onAuthor(room) }) },
                    )
                }
            }
        }
    }
}
