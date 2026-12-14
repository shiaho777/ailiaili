package app.ailiaili.feature.home

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliTabContent
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliFloatButton
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.FilterAutoLoad
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.VideoGrid
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.appViewModel
import app.ailiaili.core.designsystem.offerUndo
import app.ailiaili.core.designsystem.rememberFilteredVideos
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.model.VideoItem

import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeRoute(
    unread: Int,
    onMessages: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onSearch: () -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    immersive: Boolean,
    onImmersive: (Boolean) -> Unit,
    active: Boolean,
    onCommentDetail: (Long, Long) -> Unit,
    onSpace: (Long) -> Unit,
    onFeedVideo: (VideoItem, Long) -> Unit,
    onResume: (ResumePlayback) -> Unit,
    onPlayQueue: (List<VideoItem>) -> Unit,
) {
    val session by AppGraph.repo.session.collectAsState()
    val account = session.dedeUserId.orEmpty()
    val vm = appViewModel(key = "home@$account") { HomeViewModel() }
    val gridStates = key(account) { rememberSaveableStateHolder() }
    if (active) app.ailiaili.core.designsystem.RegisterPageRefresh(vm::refresh)
    val scope = rememberCoroutineScope()
    val settings by AppGraph.repo.settings.collectAsState()
    LaunchedEffect(settings.recommendSource) { vm.onSourceChanged() }
    if (immersive) {
        ImmersiveFeed(
            vm, active, settings.previewVolume, unread, { onImmersive(false) },
            onSearch, onMessages, onHistory, onOffline, onFeedVideo, onAuthor, onCommentDetail, onSpace, onPlayQueue,
        )
        return
    }

    val navBottom = shellBottomClearance()
    val removalFeedback = remember(account) { SnackbarHostState() }
    fun dismissResume(playback: ResumePlayback, onRestored: () -> Unit) {
        val memory = AppGraph.playbackMemory
        val removed = memory.dismiss(playback.video.bvid, playback.video.cid, playback.accountKey) ?: return
        removalFeedback.currentSnackbarData?.dismiss()
        scope.launch {
            if (removalFeedback.offerUndo("已移出继续观看") && memory.undoDismiss(removed)) onRestored()
        }
    }
    val recent by AppGraph.playbackMemory.recent.collectAsState()
    val resume = recent.filter { it.accountKey == session.accountKey && ContentFilter.allows(it.video) }
    Box(Modifier.fillMaxSize()) {
        HomeBrowse(
            vm, gridStates, resume, settings.compactHomeGrid, active,
            onSearch, onHistory, onOffline, { onImmersive(true) },
            onDensityChange = { AppGraph.repo.updateSettings { it.copy(compactHomeGrid = !it.compactHomeGrid) } },
            onVideo, onAuthor, onResume, ::dismissResume, onPlayQueue,
        )
        SnackbarHost(removalFeedback, Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom))
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun HomeBrowse(
    vm: HomeViewModel,
    gridStates: SaveableStateHolder,
    resume: List<ResumePlayback>,
    compact: Boolean,
    active: Boolean,
    onSearch: () -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    onFeed: () -> Unit,
    onDensityChange: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onResume: (ResumePlayback) -> Unit,
    dismissResume: (ResumePlayback, () -> Unit) -> Unit,
    onPlayQueue: (List<VideoItem>) -> Unit,
) {
    val feed = vm.feed
    val queue = vm.queue
    val selecting = queue.selecting && vm.tab != HomeTab.Live
    val allowed = rememberFilteredVideos(feed.items)
    val shown = remember(allowed, feed.query, feed.duration, feed.findScope) { feed.matching(allowed) }
    val selected = remember(queue.items) { queue.items.withIndex().associate { it.value.bvid to it.index + 1 } }
    val shelf = vm.tab == HomeTab.Recommend && !feed.searching && !selecting && resume.isNotEmpty()
    val scope = rememberCoroutineScope()
    val bottom = shellBottomClearance()
    val blockedOut = feed.items.isNotEmpty() && allowed.isEmpty()
    val canLoad = feed.hasMore && feed.error == null && feed.paginationError == null
    val footer: (@Composable () -> Unit)? = if (feed.hasMore && feed.error == null) {
        { BiliPaginationFooter(feed.loading && !feed.refreshing, feed.paginationError, vm::loadMore) }
    } else null
    if (queue.editing) QueueDialog(queue, onPlayQueue) {
        if (vm.tab == HomeTab.Live) vm.select(HomeTab.Recommend)
        queue.selecting = true
    }
    BackHandler(enabled = active && !queue.editing && (queue.selecting || feed.searching)) {
        if (feed.searching) feed.closeFind() else queue.selecting = false
    }
    FilterAutoLoad(blockedOut, canLoad && active, feed.loading, vm::loadMore)
    gridStates.SaveableStateProvider(feed.key) {
        val mainGrid = rememberLazyGridState()
        val searchGrid = rememberLazyGridState()
        val grid = if (feed.searching) searchGrid else mainGrid
        fun preview(index: Int) {
            feed.previewPage = index.coerceIn(0, shown.lastIndex.coerceAtLeast(0))
            onFeed()
        }
        LaunchedEffect(feed.revision, grid) {
            val pending = feed.pending
            if (feed.followPreview && shown.isNotEmpty()) {
                val index = feed.previewPage.coerceIn(shown.indices)
                grid.requestScrollToItem(if (index == 0) 0 else index + if (shelf) 1 else 0)
            } else if (pending != null) {
                grid.requestScrollToItem(pending.index, pending.offset)
            }
            feed.pending = null
            feed.followPreview = false
            snapshotFlow { GridPlace(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset) }
                .collect { feed.position = it }
        }
        Column(Modifier.fillMaxSize()) {
            HomeDiscovery(
                vm, shown, onSearch, onHistory, onOffline,
                onFeed = { preview(grid.firstVisibleItemIndex - if (shelf) 1 else 0) },
                onPlayQueue = onPlayQueue, compact = compact, onDensityChange = onDensityChange,
                onFindChange = { searchGrid.requestScrollToItem(0) },
                onReselect = { scope.launch { grid.animateScrollToItem(0) } },
            )
            HomeContext(vm, shown, grid)
            if (feed.items.isNotEmpty() && feed.error != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = discoveryInset()), verticalAlignment = Alignment.CenterVertically) {
                    Text("刷新未成功，已保留当前内容", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    BiliHeaderAction(Icons.Outlined.Refresh, "重试", vm::refresh, showLabel = true)
                }
            }
            val resumeCard: (@Composable () -> Unit)? = if (shelf) {
                {
                    HomeResumeShelf(resume, onResume) { playback ->
                        val offset = grid.firstVisibleItemScrollOffset
                        dismissResume(playback) { if (grid.firstVisibleItemIndex == 0) grid.requestScrollToItem(0, offset) }
                    }
                }
            } else null
            if (shown.isEmpty() && resumeCard != null) {
                Box(Modifier.padding(horizontal = discoveryInset(), vertical = 4.dp)) { resumeCard() }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val docked = selecting && maxWidth >= 824.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                val dockWidth = (maxWidth * .34f).coerceIn(300.dp, 394.dp)
                Row(Modifier.fillMaxSize()) {
                    AliTabContent(feed.key to feed.revision, Modifier.weight(1f)) {
                        PullToRefreshBox(
                            isRefreshing = feed.refreshing && feed.items.isNotEmpty(), onRefresh = vm::refresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LoadBox(feed.loading && feed.items.isEmpty(), feed.error, feed.items.isEmpty(), "这里还没有内容", vm::refresh) {
                                if (shown.isEmpty()) {
                                    BiliEmptyState(
                                        title = if (blockedOut) "本页内容已被筛选隐藏" else "已加载的内容中没有匹配项",
                                        message = if (blockedOut) ContentFilter.summary() else null,
                                        icon = Icons.Filled.FilterList, modifier = Modifier.fillMaxSize(),
                                        action = {
                                            if (blockedOut && !feed.searching) {
                                                BiliHeaderAction(Icons.AutoMirrored.Outlined.ManageSearch, "查找与筛选", { feed.searching = true }, showLabel = true)
                                            } else if (feed.narrowed) {
                                                BiliHeaderAction(Icons.Filled.FilterList, "清除本页条件", { feed.resetFind() }, showLabel = true)
                                            }
                                            footer?.invoke()
                                        },
                                    )
                                } else {
                                    VideoGrid(
                                        shown, if (selecting) queue::toggle else onVideo, onAuthor,
                                        modifier = Modifier.testTag("home-grid"),
                                        state = grid, compact = compact,
                                        onLoadMore = if (active && canLoad && !feed.narrowed && !feed.searching) vm::loadMore else null,
                                        contentPadding = PaddingValues(discoveryInset(), 8.dp, discoveryInset(), 24.dp + bottom),
                                        onDislike = if (vm.tab == HomeTab.Recommend) vm::dismiss else null,
                                        footer = footer, header = resumeCard, selection = if (selecting) selected.keys else null,
                                        selectionOrder = if (selecting) selected else null,
                                        extraMenuItems = { video, close ->
                                            if (!video.isLive) {
                                                val label = if (video.bvid in selected) "移出临时队列" else "加入临时队列"
                                                HomeMenuEntry(label, Icons.AutoMirrored.Filled.PlaylistPlay) {
                                                    close()
                                                    queue.toggle(video)
                                                }
                                            }
                                            HomeMenuEntry("从这里看片流", Icons.Outlined.Slideshow) {
                                                close()
                                                preview(shown.indexOfFirst { it.stableKey == video.stableKey })
                                            }
                                        },
                                    )
                                    val away by remember(grid) {
                                        derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 240 }
                                    }
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = away, modifier = Modifier.align(Alignment.BottomEnd),
                                        enter = fadeIn(aliSpring(AliSpring.Gentle)) + scaleIn(aliSpring(AliSpring.Bouncy), initialScale = .8f),
                                        exit = fadeOut(aliSpring(AliSpring.Gentle)) + scaleOut(aliSpring(AliSpring.Gentle), targetScale = .8f),
                                    ) {
                                        BiliFloatButton(Icons.Filled.KeyboardArrowUp, "回到顶部",
                                            Modifier.padding(end = 12.dp, bottom = 16.dp + bottom)) {
                                            scope.launch { grid.animateScrollToItem(0) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (docked) QueueSidebar(queue, Modifier.padding(top = 8.dp, end = discoveryInset(), bottom = 14.dp + bottom)
                        .width(dockWidth).fillMaxHeight())
                }
            }
        }
    }
}
