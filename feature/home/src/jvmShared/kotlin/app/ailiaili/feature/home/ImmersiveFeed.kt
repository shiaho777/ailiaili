package app.ailiaili.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageHeader
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.AliStageSheet
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.BiliVerticalDivider
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.FilterAutoLoad
import app.ailiaili.core.designsystem.StageOverlayWhen
import app.ailiaili.core.designsystem.StageSwap
import app.ailiaili.core.designsystem.aliAmbient
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.rememberContentFilterEditor
import app.ailiaili.core.designsystem.rememberFilteredVideos
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class FeedCommand { Previous, Next, Back }

private enum class FeedPanel { Directory, Comments }

val LocalFeedPaging = compositionLocalOf<(((FeedCommand) -> Boolean)?) -> Unit> { {} }

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun ImmersiveFeed(
    vm: HomeViewModel,
    active: Boolean,
    volume: Float,
    unread: Int,
    onBrowse: () -> Unit,
    onSearch: () -> Unit,
    onMessages: () -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    onVideo: (VideoItem, Long) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onCommentDetail: (Long, Long) -> Unit,
    onSpace: (Long) -> Unit,
    onPlayQueue: (List<VideoItem>) -> Unit,
) {
    val feed = vm.feed
    val playable = remember(feed.items) { feed.items.filter { it.bvid.isNotBlank() || it.isLive } }
    val allowed = rememberFilteredVideos(playable)
    val items = remember(allowed, feed.query, feed.duration, feed.findScope) { feed.matching(allowed) }
    val manageFilters = rememberContentFilterEditor()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val queue = vm.queue
    val drafts = remember(vm) { FeedDrafts() }
    val canPlay = active && !queue.editing && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val manualStart = isDesktopHost() && active && lifecycle == Lifecycle.State.STARTED
    StageOverlayWhen(queue.editing) {
        QueueDialog(queue, onPlayQueue) {
            if (vm.tab == HomeTab.Live) vm.select(HomeTab.Recommend)
            queue.selecting = true
            onBrowse()
        }
    }

    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().aliAmbient()) {
        val overlay = !isDesktopHost() && maxWidth < 600.dp && maxHeight >= 440.dp &&
            maxHeight > maxWidth && LocalDensity.current.fontScale <= 1.35f
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val sheet = overlay || maxWidth < 840.dp * scale
        val autoDock = maxWidth >= 960.dp * scale && maxHeight >= 460.dp && maxWidth > maxHeight * 1.12f
        var temporary by remember(feed, feed.revision, sheet, items.isEmpty()) { mutableStateOf<FeedPanel?>(null) }
        val docked = !sheet && (vm.directoryPinned ?: autoDock)
        val panel = if (items.isEmpty()) null else temporary ?: FeedPanel.Directory.takeIf { docked }
        fun selectPanel(next: FeedPanel?) {
            when {
                sheet || next == FeedPanel.Comments -> temporary = next
                next == null && temporary == FeedPanel.Comments -> temporary = null
                else -> {
                    temporary = null
                    vm.directoryPinned = next == FeedPanel.Directory
                }
            }
        }
        BackHandler(enabled = active && !queue.editing && panel != null) { selectPanel(null) }
        val header: @Composable (Modifier) -> Unit = { modifier ->
            FeedHeader(vm, unread, onBrowse, onSearch, onMessages, onHistory, onOffline, overlay, modifier,
                items.size, panel == FeedPanel.Directory) {
                selectPanel(if (panel == FeedPanel.Directory) null else FeedPanel.Directory)
            }
        }
        val content: @Composable (Modifier) -> Unit = { modifier ->
            if (items.isEmpty()) {
                Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        feed.loading -> BiliBusyIndicator(Modifier.size(30.dp))
                        feed.error != null -> FeedNotice("内容加载失败", feed.error, "重新加载", vm::refresh)
                        feed.paginationError != null -> FeedNotice("下一页加载失败", null, "重试", vm::loadMore)
                        feed.narrowed -> FeedNotice("当前查找没有匹配项", feed.query.ifBlank { feed.duration.label },
                            "清除条件", feed::clearFind)
                        playable.isNotEmpty() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FeedNotice("当前没有符合筛选条件的视频", ContentFilter.summary(), "调整内容筛选", manageFilters)
                            if (feed.hasMore) BiliPrimaryButton(onClick = vm::loadMore) { Text("加载下一页") }
                        }
                        feed.hasMore -> FeedNotice("本页暂无可播放的视频", null, "加载下一页", vm::loadMore)
                        else -> FeedNotice("暂时没有视频", null, "刷新", vm::refresh)
                    }
                }
                FilterAutoLoad(
                    shownEmpty = canPlay && feed.items.isNotEmpty() && !feed.narrowed,
                    hasMore = feed.hasMore && feed.error == null && feed.paginationError == null,
                    loading = feed.loading,
                    onLoadMore = vm::loadMore,
                )
            } else {
                key(feed.key, feed.revision) {
                    FeedPager(
                        items, modifier, vm, active, canPlay, manualStart, overlay, volume, onVideo, onAuthor, onCommentDetail, onSpace,
                        panel, ::selectPanel, drafts, sheet,
                    )
                }
            }
        }
        if (overlay) {
            content(Modifier.fillMaxSize())
            header(Modifier.align(Alignment.TopCenter))
            val navigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            if (navigationInset > 0.dp) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navigationInset)
                        .background(colors.background),
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header(Modifier.fillMaxWidth())
                content(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FeedHeader(
    vm: HomeViewModel,
    unread: Int,
    onBrowse: () -> Unit,
    onSearch: () -> Unit,
    onMessages: () -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    overlay: Boolean,
    modifier: Modifier,
    count: Int,
    directory: Boolean,
    onDirectory: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val menuButton: @Composable (Boolean) -> Unit = { medium ->
        Box {
            AliStageIconButton(Icons.Filled.MoreHoriz, "首页菜单", { menu = true })
            AliStageMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (!medium) HomeMenuEntry("搜索", Icons.Filled.Search) { menu = false; onSearch() }
                if (!medium && vm.queue.items.isNotEmpty()) HomeMenuEntry("队列 ${vm.queue.items.size}", Icons.AutoMirrored.Filled.PlaylistPlay) {
                    menu = false
                    vm.queue.editing = true
                }
                if (!medium) HomeMenuEntry("刷新片流", Icons.Filled.Refresh, !vm.feed.loading) { menu = false; vm.refresh() }
                HomeMenuEntry("历史", Icons.Filled.History) { menu = false; onHistory() }
                HomeMenuEntry("离线", Icons.Filled.Download) { menu = false; onOffline() }
                val label = if (unread > 0) "消息（${unread.coerceAtMost(99)}${if (unread > 99) "+" else ""}）" else "消息"
                HomeMenuEntry(label, Icons.AutoMirrored.Filled.Message) { menu = false; onMessages() }
            }
        }
    }
    val scrim = if (overlay) Modifier.background(colors.background) else Modifier
    AliStageHeader(modifier.fillMaxWidth().then(scrim), onMedia = true) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val roomy = maxWidth >= 860.dp * scale
            val medium = maxWidth >= 640.dp * scale
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (overlay) 8.dp else 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (medium) 4.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BiliHeaderAction(Icons.Filled.GridView, "网格", onBrowse, showLabel = roomy, tonal = false)
                if (medium) BiliVerticalDivider(Modifier.height(18.dp), color = colors.outlineVariant)
                Box(Modifier.weight(1f)) {
                    HomeChannelTabs(vm, Modifier.widthIn(max = 304.dp * scale).fillMaxWidth(), underline = true)
                }
                if (medium && vm.queue.items.isNotEmpty()) {
                    BiliHeaderAction(Icons.AutoMirrored.Filled.PlaylistPlay, "队列 ${vm.queue.items.size}",
                        { vm.queue.editing = true }, showLabel = roomy, tonal = false)
                }
                if (count > 0) {
                    val position = vm.feed.previewPage.coerceIn(0, count - 1) + 1
                    if (medium) BiliHeaderAction(Icons.AutoMirrored.Filled.ViewList,
                        if (directory) "收起目录" else "目录  $position / $count", onDirectory,
                        showLabel = true, tonal = directory)
                    else AliStageIconButton(Icons.AutoMirrored.Filled.ViewList, "片流目录", onDirectory, selected = directory)
                }
                if (medium) {
                    AliStageIconButton(Icons.Filled.Search, "搜索", onSearch)
                    if (vm.feed.refreshing) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        BiliBusyIndicator(Modifier.size(18.dp))
                    } else AliStageIconButton(Icons.Filled.Refresh, "刷新片流", vm::refresh, enabled = !vm.feed.loading)
                }
                menuButton(medium)
            }
        }
    }
}

@Composable
private fun FeedPager(
    items: List<VideoItem>,
    modifier: Modifier,
    vm: HomeViewModel,
    active: Boolean,
    canPlay: Boolean,
    manualStart: Boolean,
    overlay: Boolean,
    volume: Float,
    onVideo: (VideoItem, Long) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onCommentDetail: (Long, Long) -> Unit,
    onSpace: (Long) -> Unit,
    panel: FeedPanel?,
    onPanel: (FeedPanel?) -> Unit,
    drafts: FeedDrafts,
    sheet: Boolean,
) {
    val feed = vm.feed
    val pager = rememberPagerState(initialPage = feed.previewPage.coerceIn(items.indices)) { items.size }
    val scope = rememberCoroutineScope()
    val desktop = isDesktopHost()
    val page = pager.settledPage.coerceIn(items.indices)
    val directory = remember { FeedDirectoryState() }
    val next = page < items.lastIndex
    val previous = page > 0
    val replies = remember { mutableStateMapOf<String, Long>() }
    val current = items[page]
    val upcoming = items.getOrNull(page + 1)
    if (canPlay && panel == null && upcoming != null && !upcoming.isLive && upcoming.bvid.isNotBlank() &&
        (upcoming.cid <= 0 || upcoming.replyCount == null)
    ) {
        LaunchedEffect(vm, upcoming.bvid, pager.isScrollInProgress) {
            if (pager.isScrollInProgress) return@LaunchedEffect
            delay(600)
            vm.repo.video(upcoming.bvid)
        }
    }
    LaunchedEffect(active, current.stableKey, current.replyCount) {
        if (!active || current.isLive || current.replyCount != null || current.bvid in replies) return@LaunchedEffect
        delay(300)
        if (current.bvid in replies) return@LaunchedEffect
        vm.repo.video(current.bvid).onSuccess { detail ->
            if (current.bvid !in replies && (detail.hasFullStats || detail.replyCount > 0)) {
                replies[current.bvid] = detail.replyCount
            }
        }
    }

    fun step(delta: Int): Boolean {
        if (pager.isScrollInProgress || panel == FeedPanel.Comments || vm.queue.editing) return false
        val destination = (page + delta).coerceIn(items.indices)
        if (page == destination) return false
        scope.launch {
            pager.animateScrollToPage(destination, animationSpec = aliSpring(AliSpring.Spatial))
        }
        return true
    }

    LaunchedEffect(page) {
        feed.previewPage = page
        feed.followPreview = true
    }
    LaunchedEffect(canPlay, page, items.size, feed.loading, feed.hasMore, feed.paginationError, feed.error) {
        if (canPlay && !feed.narrowed && page >= items.lastIndex - 2 && feed.hasMore &&
            !feed.loading && feed.paginationError == null && feed.error == null
        ) vm.loadMore()
    }
    val paginationRetry: (() -> Unit)? = when {
        !next && feed.paginationError != null -> vm::loadMore
        feed.error != null -> vm::refresh
        else -> null
    }
    val handleCommand by rememberUpdatedState<(FeedCommand) -> Boolean> { command ->
        when {
            vm.queue.editing -> false
            command == FeedCommand.Back && panel != null -> { onPanel(null); true }
            command == FeedCommand.Back || panel == FeedPanel.Comments -> false
            panel == FeedPanel.Directory && (sheet || directory.typing) -> false
            else -> step(if (command == FeedCommand.Previous) -1 else 1)
        }
    }
    val registerPaging = LocalFeedPaging.current
    if (desktop && active) {
        DisposableEffect(registerPaging) {
            registerPaging { handleCommand(it) }
            onDispose { registerPaging(null) }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = (maxWidth * .32f).coerceIn(316.dp, 404.dp)
        val blocked = sheet && panel != null
        val locked = blocked || panel == FeedPanel.Comments
        val stage: @Composable (Modifier) -> Unit = { stageModifier ->
            Box(stageModifier) {
                VerticalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    key = { items[it].stableKey },
                    flingBehavior = if (overlay) PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .28f)
                    else PagerDefaults.flingBehavior(pager),
                    userScrollEnabled = !locked,
                ) { index ->
                    val video = items[index]
                    val item = replies[video.bvid]?.let { video.copy(replyCount = it) } ?: video
                    FeedCard(
                        item = item,
                        modifier = if (index == page) Modifier else Modifier.clearAndSetSemantics {},
                        overlay = overlay,
                        active = active && index == page,
                        autoplay = canPlay,
                        manualStart = manualStart,
                        suspended = pager.isScrollInProgress || blocked || vm.queue.editing,
                        muted = volume == 0f,
                        volume = volume,
                        onMute = ::togglePreviewMute,
                        onVideo = { position -> onVideo(item, position) },
                        onAuthor = { onAuthor(it) },
                        onComments = { onPanel(if (panel == FeedPanel.Comments) null else FeedPanel.Comments) },
                        commentsOpen = panel == FeedPanel.Comments,
                        vm = vm,
                        onDismiss = if (vm.tab == HomeTab.Recommend) ({ if (panel == FeedPanel.Comments) onPanel(null); vm.dismiss(item) }) else null,
                        onPrevious = if (!locked && previous) ({ step(-1) }) else null,
                        onNext = if (!locked && next) ({ step(1) }) else null,
                        onRetryPage = paginationRetry,
                    )
                }
                if (overlay && panel == null) {
                    FeedPageRail(pager, items.size, Modifier.align(Alignment.CenterEnd).padding(end = 3.dp))
                }
            }
        }
        val detail: @Composable (FeedPanel, Modifier) -> Unit = { visiblePanel, target ->
            when (visiblePanel) {
                FeedPanel.Directory -> FeedDirectory(items, page, vm.queue, target, { onPanel(null) }, directory, sheet) { index ->
                    if (sheet) onPanel(null)
                    if (page != index) pager.requestScrollToPage(index)
                }
                FeedPanel.Comments -> key(items[page].stableKey) {
                    FeedComments(current, { onPanel(null) }, onCommentDetail, onSpace, onVideo, target, drafts) {
                        replies[current.bvid] = it
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            stage(Modifier.weight(1f).fillMaxHeight())
            if (!sheet) StageSwap(panel, Modifier.fillMaxHeight().clipToBounds(), Alignment.CenterEnd) { current ->
                if (current != null) detail(current, Modifier.padding(end = 12.dp, bottom = 12.dp + shellBottomClearance())
                    .width(width).fillMaxHeight())
            }
        }
        if (sheet) {
            var previous by remember { mutableStateOf(panel) }
            SideEffect { if (panel != null) previous = panel }
            AliStageSheet({ onPanel(null) }, expanded = panel != null, large = maxHeight < 510.dp) {
                val visible = panel ?: previous
                if (visible != null) StageSwap(visible, Modifier.fillMaxSize()) { detail(it, Modifier.fillMaxSize()) }
            }
        }
    }
}

@Composable
private fun FeedPageRail(pager: PagerState, count: Int, modifier: Modifier = Modifier) {
    if (count < 2) return
    val last = (count - 1).toFloat()
    val target = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, last) / last
    val position by animateFloatAsState(
        targetValue = target,
        animationSpec = aliSpring(AliSpring.Spatial),
        label = "feed-rail",
    )
    val accent = aliPlaybackAccent()
    val track = AliColors.StageInk.copy(alpha = .20f)
    Box(
        modifier.width(4.dp).height(132.dp).drawWithCache {
            val radius = CornerRadius(size.width / 2f)
            val thumb = maxOf(16.dp.toPx(), size.height / count.toFloat())
            onDrawBehind {
                drawRoundRect(track, Offset.Zero, size, radius)
                drawRoundRect(accent, Offset(0f, position * (size.height - thumb)), Size(size.width, thumb), radius)
            }
        },
    )
}

@Composable
internal fun FeedNotice(title: String, detail: String?, action: String, onAction: () -> Unit) {
    AliStagePanel(
        Modifier.fillMaxWidth().widthIn(max = 460.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (!detail.isNullOrBlank()) {
                Text(
                    detail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            BiliPrimaryButton(onClick = onAction) { Text(action) }
        }
    }
}
