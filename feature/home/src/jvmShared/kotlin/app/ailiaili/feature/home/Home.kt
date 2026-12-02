package app.ailiaili.feature.home

import androidx.compose.foundation.layout.widthIn
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePanel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableIntStateOf
import app.ailiaili.core.designsystem.offerUndo
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.BiliFloatButton
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.rememberContentFilterEditor
import app.ailiaili.core.designsystem.FilterAutoLoad
import app.ailiaili.core.designsystem.BiliPageHeader
import app.ailiaili.core.designsystem.LocalAliReducedMotion
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.designsystem.VideoGrid
import app.ailiaili.core.designsystem.appViewModel
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.VideoItem

import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeRoute(
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onSearch: () -> Unit,
    onMessages: () -> Unit,
    onOpenLink: (UrlHit) -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    immersive: Boolean,
    onImmersive: (Boolean) -> Unit,
    active: Boolean,
    onCommentDetail: (Long, Long) -> Unit,
    onFeedVideo: (VideoItem, Long) -> Unit,
    onResume: (ResumePlayback) -> Unit,
) {
    val session by AppGraph.repo.session.collectAsState()
    val account = session.dedeUserId.orEmpty()
    val vm = appViewModel(key = "home@$account") { HomeViewModel() }
    val feed = vm.feed
    val gridStates = key(account) { rememberSaveableStateHolder() }
    if (active) app.ailiaili.core.designsystem.RegisterPageRefresh(vm::refresh)
    val scope = rememberCoroutineScope()
    val settings by AppGraph.repo.settings.collectAsState()
    LaunchedEffect(settings.recommendSource) { vm.onSourceChanged() }
    var unread by remember(session.dedeUserId) { mutableIntStateOf(0) }
    LaunchedEffect(session.dedeUserId, session.loggedIn) {
        if (!session.loggedIn) return@LaunchedEffect
        while (true) {
            AppGraph.repo.unreadMessages().onSuccess { unread = it }
            kotlinx.coroutines.delay(90_000)
        }
    }
    if (immersive) {
        ImmersiveFeed(
            vm, active, settings.playerVolume, unread, { onImmersive(false) },
            onSearch, onMessages, onOpenLink, onHistory, onOffline, onFeedVideo, onAuthor, onCommentDetail,
        )
        return
    }

    val reducedMotion = LocalAliReducedMotion.current
    val navBottom = shellBottomClearance()
    val removalFeedback = remember(account) { SnackbarHostState() }
    fun dismissResume(playback: ResumePlayback, onRestored: () -> Unit) {
        val memory = AppGraph.playbackMemory
        val removed = memory.dismiss(playback.video.bvid, playback.video.cid) ?: return
        removalFeedback.currentSnackbarData?.dismiss()
        scope.launch {
            if (removalFeedback.offerUndo("已移出继续观看") && memory.undoDismiss(removed)) onRestored()
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BiliPageHeader(
                title = "首页",
                actions = {
                    BiliHeaderAction(Icons.Filled.PlayCircle, "片流", onClick = { onImmersive(true) }, showLabel = true)
                    BiliHeaderAction(Icons.Filled.Refresh, "刷新", onClick = vm::refresh, enabled = !feed.loading)
                    androidx.compose.material3.BadgedBox(
                        badge = {
                            if (unread > 0) androidx.compose.material3.Badge {
                                Text(if (unread > 99) "99+" else unread.toString())
                            }
                        },
                    ) {
                        BiliHeaderAction(Icons.AutoMirrored.Filled.Message, "消息", onClick = onMessages)
                    }
                },
            )
            HomeDiscovery(onSearch, onOpenLink, onHistory, onOffline)
            val manageFilters = rememberContentFilterEditor()
            Row(
                Modifier.widthIn(max = 490.dp).fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                HomeChannelTabs(vm, Modifier.weight(1f))
                AliStageIconButton(
                    Icons.Filled.FilterList,
                    if (ContentFilter.active) "内容屏蔽已开启" else "内容屏蔽",
                    onClick = manageFilters,
                    emphasized = ContentFilter.active,
                )
            }
            // 直播分区浏览：热门 + 官方大分区，横向滚动选择。
            if (vm.tab == HomeTab.Live && vm.liveAreas.isNotEmpty()) {
                val areaRow = androidx.compose.foundation.lazy.rememberLazyListState()
                androidx.compose.foundation.lazy.LazyRow(
                    state = areaRow,
                    modifier = Modifier.fillMaxWidth()
                        .smoothWheelScroll(areaRow, app.ailiaili.core.designsystem.LocalWheelSpeed.current)
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = -1) {
                        BiliFilterChip(
                            selected = vm.liveAreaId == -1,
                            onClick = { vm.selectLiveArea(-1) },
                            label = { Text("热门") },
                        )
                    }
                    items(vm.liveAreas, key = { it.id }) { area ->
                        BiliFilterChip(
                            selected = vm.liveAreaId == area.id,
                            onClick = { vm.selectLiveArea(area.id) },
                            label = { Text(area.name) },
                        )
                    }
                }
            }
            val shown = app.ailiaili.core.designsystem.rememberFilteredVideos(feed.items)
            val resume by AppGraph.playbackMemory.resume.collectAsState()
            val resumeCard: (@Composable (LazyGridState?) -> Unit)? = resume
                ?.takeIf { vm.tab == HomeTab.Recommend && ContentFilter.allows(it.video) }
                ?.let { playback ->
                    { grid ->
                        HomeResumeCard(
                            playback,
                            onResume = { onResume(playback) },
                            onDismiss = {
                                val offset = grid?.firstVisibleItemScrollOffset ?: 0
                                dismissResume(playback) {
                                    if (grid != null && grid.firstVisibleItemIndex == 0) grid.requestScrollToItem(0, offset)
                                }
                            },
                        )
                    }
                }
            val blockedOut = feed.items.isNotEmpty() && shown.isEmpty() && ContentFilter.active
            val autoLoadMore = feed.hasMore && feed.paginationError == null && feed.error == null
            val footer: (@Composable () -> Unit)? = if (feed.hasMore && feed.error == null) {
                { BiliPaginationFooter(feed.loading && !feed.refreshing, feed.paginationError, vm::loadMore) }
            } else {
                null
            }
            FilterAutoLoad(
                shownEmpty = blockedOut,
                hasMore = autoLoadMore,
                loading = feed.loading,
                onLoadMore = vm::loadMore,
            )
            if (feed.items.isNotEmpty() && feed.error != null) {
                AliStagePanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "刷新失败，可以继续浏览已加载内容",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = vm::refresh) { Text("重试") }
                    }
                }
            }
            if (shown.isEmpty() && resumeCard != null) {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { resumeCard(null) }
            }
            PullToRefreshBox(
                isRefreshing = feed.refreshing && feed.items.isNotEmpty(),
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LoadBox(feed.loading && feed.items.isEmpty(), feed.error, shown.isEmpty() && !blockedOut, "这里还没有内容", vm::refresh) {
                    if (blockedOut) {
                        BiliEmptyState(
                            title = "这一页都被屏蔽了",
                            message = ContentFilter.summary(),
                            icon = Icons.Filled.FilterList,
                            modifier = Modifier.fillMaxSize(),
                            action = {
                                TextButton(onClick = manageFilters) { Text("管理屏蔽规则") }
                                footer?.invoke()
                            },
                        )
                    } else gridStates.SaveableStateProvider(feed.key) {
                        val grid = rememberLazyGridState()
                        val away by remember(grid) {
                            derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 240 }
                        }
                        Box(Modifier.fillMaxSize()) {
                            VideoGrid(
                                items = shown,
                                onClick = onVideo,
                                onAuthor = onAuthor,
                                state = grid,
                                onLoadMore = if (autoLoadMore) vm::loadMore else null,
                                contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 64.dp + navBottom),
                                onDislike = if (vm.tab == HomeTab.Recommend) vm::dismiss else null,
                                footer = footer,
                                header = resumeCard?.let { card -> { card(grid) } },
                            )
                            if (away) {
                                BiliFloatButton(
                                    icon = Icons.Filled.KeyboardArrowUp,
                                    label = "回到顶部",
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 16.dp + navBottom),
                                    onClick = { scope.launch { if (reducedMotion) grid.scrollToItem(0) else grid.animateScrollToItem(0) } },
                                )
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(removalFeedback, Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom))
    }
}
