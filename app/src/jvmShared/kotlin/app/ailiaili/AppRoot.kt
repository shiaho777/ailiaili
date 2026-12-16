package app.ailiaili

import app.ailiaili.core.model.watchLaterStartMs
import app.ailiaili.core.designsystem.ChannelGroup
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import app.ailiaili.core.designsystem.AliChannel
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliNavigationMotion
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.aliAxisPressDrag
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliScreenTransition
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.aliTransitionBlur
import app.ailiaili.core.designsystem.shellBottomClearance
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import app.ailiaili.core.designsystem.BiliChrome
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.BiliShell
import app.ailiaili.core.designsystem.LocalDesktopShortcuts
import app.ailiaili.core.designsystem.LocalVideoCardPreview
import app.ailiaili.core.designsystem.LocalWatchLaterAids
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.LocalAliChannelPage
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.PageRefresh
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.designsystem.QuickActions
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.exitApp
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.designsystem.desktopShortcut
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.DISCLAIMER_VERSION
import app.ailiaili.feature.settings.StartupGuide
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.MessageCounts
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.bangumiPlayTitle
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.feature.dynamic.DynamicRoute
import app.ailiaili.core.designsystem.PlatformThemeEffects
import app.ailiaili.feature.home.HomeRoute
import app.ailiaili.feature.home.HoverVideoPreview
import app.ailiaili.feature.home.FeedCommand
import app.ailiaili.feature.home.LocalFeedPaging
import app.ailiaili.feature.search.SearchEntry
import app.ailiaili.feature.library.CacheRoute
import app.ailiaili.feature.library.FavVideosRoute
import app.ailiaili.feature.library.FavoritesRoute
import app.ailiaili.feature.library.rememberOpenFavoriteFolder
import app.ailiaili.feature.library.HistoryRoute
import app.ailiaili.feature.library.WatchLaterRoute
import app.ailiaili.feature.login.LoginRoute
import app.ailiaili.feature.messages.ChatRoute
import app.ailiaili.feature.messages.MessagesRoute
import app.ailiaili.feature.mine.MineRoute
import app.ailiaili.feature.player.NewDownloadDialog
import app.ailiaili.feature.player.PlayerHistoryButtons
import app.ailiaili.feature.player.PlayerHistoryControls
import app.ailiaili.feature.player.PlayerRoute
import app.ailiaili.feature.region.RegionRoute
import app.ailiaili.feature.search.SearchRoute
import app.ailiaili.feature.search.SeasonRoute
import app.ailiaili.feature.settings.SettingsRoute
import app.ailiaili.feature.space.SpaceRoute

@Composable
fun AppRoot(openDownloads: Boolean = false, onDownloadsOpened: () -> Unit = {}) {
    ProvideWindowForm {
        PlatformThemeEffects(MaterialTheme.colorScheme.surface.luminance() < .5f)
        val settings by AppGraph.repo.settings.collectAsState()
        if (!settings.disclaimerAccepted) {
            StartupGuide(DISCLAIMER, onDismiss = ::exitApp, onAccept = {
                AppGraph.repo.updateSettings { it.copy(acceptedDisclaimerVersion = DISCLAIMER_VERSION) }
            })
            return@ProvideWindowForm
        }
        val session by AppGraph.repo.session.collectAsState()
        val membership by AppGraph.repo.watchLaterMembership.collectAsState()
        val aids = membership.aids.takeIf { session.loggedIn && membership.accountKey == session.accountKey }.orEmpty()
        androidx.compose.runtime.CompositionLocalProvider(LocalWatchLaterAids provides aids) {
            AppShell(openDownloads, onDownloadsOpened)
        }
    }
}

@Composable
private fun AppShell(openDownloads: Boolean, onDownloadsOpened: () -> Unit) {
    val vm = rememberShellViewModel()
    LaunchedEffect(openDownloads) {
        if (openDownloads) {
            if (vm.current != Dest.Downloads) vm.push(Dest.Downloads)
            onDownloadsOpened()
        }
    }
    val haptic = LocalHapticFeedback.current
    val settings by AppGraph.repo.settings.collectAsState()
    LaunchedEffect(Unit) { AppGraph.repo.settings.collect { ContentFilter.load(it) } }
    var guideOpen by rememberSaveable { mutableStateOf(false) }
    var immersiveHome by rememberSaveable { mutableStateOf(false) }
    val (base, overlay) = playerLayers(vm.stack)
    val stageVisible = base == Dest.Home && immersiveHome
    val playerVisible = playerOnTop(vm.stack)
    val chrome = if (base.showsShellChrome() && !stageVisible && !playerVisible) BiliChrome.Axis else BiliChrome.None
    val session by AppGraph.repo.session.collectAsState()
    var counts by remember(session.accountKey, session.loggedIn) { mutableStateOf<MessageCounts?>(null) }
    var unreadRevision by remember { mutableIntStateOf(0) }
    val showUnread = !guideOpen && !playerVisible && (chrome == BiliChrome.Axis || stageVisible)
    LaunchedEffect(session.accountKey, session.loggedIn, showUnread, unreadRevision) {
        if (!session.loggedIn || !showUnread) return@LaunchedEffect
        while (isActive) {
            AppGraph.repo.unreadMessages().onSuccess { if (isActive) counts = it }
            delay(90_000)
        }
    }
    val channels = listOf(
        AliChannel("首页", Icons.Filled.Home, Icons.Outlined.Home),
        AliChannel("分区", Icons.Filled.GridView, Icons.Outlined.GridView),
        AliChannel("动态", Icons.AutoMirrored.Filled.ViewList, Icons.AutoMirrored.Outlined.ViewList),
        AliChannel("消息", Icons.Filled.Email, Icons.Outlined.Email, unread = counts?.total ?: 0),
        AliChannel("稍后再看", Icons.Filled.Schedule, Icons.Outlined.Schedule, ChannelGroup.Library, inDock = false),
        AliChannel("历史", Icons.Filled.History, Icons.Outlined.History, ChannelGroup.Library, inDock = false),
        AliChannel("离线", Icons.Filled.Download, Icons.Outlined.Download, ChannelGroup.Library, inDock = false),
        AliChannel("收藏夹", Icons.Filled.Star, Icons.Outlined.StarOutline, ChannelGroup.Library, inDock = false),
        AliChannel("我的", Icons.Filled.Person, Icons.Outlined.Person, ChannelGroup.Personal, inDock = true),
        AliChannel("设置", Icons.Filled.Settings, Icons.Outlined.Settings, ChannelGroup.Personal, inDock = false),
    )
    val axisIndex = axisSelection(base)
    val motion = MaterialTheme.motionScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val routeOffset = with(LocalDensity.current) {
        if (isDesktopHost()) IntOffset(0, 10.dp.roundToPx())
        else IntOffset((if (rtl) -26.dp else 26.dp).roundToPx(), 0)
    }
    val axisOffset = with(LocalDensity.current) { (if (rtl) -18.dp else 18.dp).roundToPx() }
    var heldOverlay by remember { mutableStateOf<Dest?>(null) }
    SideEffect { if (overlay != null) heldOverlay = overlay }
    // 播放层保活：栈内还有播放层但用户已进别的页面时，播放器继续组合（引擎不断、
    // 音频继续），只是降到内容下层且不可交互；返回时立刻恢复画面。
    val playerAlive = overlay != null
    val baseSemantics = if (playerVisible) Modifier.clearAndSetSemantics {} else Modifier

    BackHandler(enabled = vm.stack.size > 1 && !playerVisible) { vm.pop() }
    BackHandler(enabled = stageVisible && !playerAlive && !guideOpen) { immersiveHome = false }

    val sectionState = key(session.accountKey) { rememberSaveableStateHolder() }
    val recentSections = rememberSaveable(session.accountKey) { arrayListOf<String>() }
    LaunchedEffect(sectionState, base) {
        trackRecentSection(recentSections, base, sectionState::removeState)
    }
    val body: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().then(baseSemantics)) {
            AnimatedContent(
                targetState = base,
                modifier = Modifier.fillMaxSize().clipToBounds(),
                transitionSpec = {
                    val direction = when {
                        vm.kind != NavKind.Tab -> 0
                        axisSelection(targetState) >= axisSelection(initialState) -> 1
                        else -> -1
                    }
                    val transition = when (vm.kind) {
                        NavKind.Push -> AliNavigationMotion.Open
                        NavKind.Pop -> AliNavigationMotion.Back
                        NavKind.Tab -> AliNavigationMotion.Axis
                    }
                    aliScreenTransition(
                        transition,
                        if (direction == 0) routeOffset else IntOffset(axisOffset * direction, 0),
                    )
                },
                label = "route",
            ) { dest ->
                val content: @Composable () -> Unit = {
                    Route(
                        dest,
                        onPush = vm::push,
                        onPop = vm::pop,
                        onChannel = vm::channel,
                        onOpenGuide = { guideOpen = true },
                        onOpenDynamic = { vm.channel(Dest.Dynamic) },
                        homeImmersive = immersiveHome,
                        counts = counts,
                        onInboxRead = { unreadRevision++ },
                        onHomeImmersive = { immersiveHome = it },
                        contentVisible = dest == base && !playerVisible,
                        homeActive = dest == base && !playerAlive && heldOverlay == null && !guideOpen,
                    )
                }
                val blur = aliTransitionBlur(max = 3.dp)
                Box(
                    Modifier.fillMaxSize()
                        .then(blur)
                        .background(MaterialTheme.colorScheme.background)
                        .then(if (dest != base) Modifier.clearAndSetSemantics {} else Modifier),
                ) {
                    val fromFeed = dest == Dest.Messages && immersiveHome && vm.stack.getOrNull(vm.stack.lastIndex - 1) == Dest.Home
                    CompositionLocalProvider(LocalAliChannelPage provides (dest.isChannel() && !fromFeed)) {
                        if (dest.isChannel() || dest is Dest.Space || dest is Dest.Search || dest is Dest.Bangumi ||
                            dest == Dest.FollowedSeasons ||
                            dest == Dest.Downloads
                        ) {
                            key(session.accountKey) {
                                sectionState.SaveableStateProvider(encodeDestination(dest), content)
                            }
                        } else content()
                    }
                }
            }
        }
    }

    val overlayLayer: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            if (composeOverlayLayer(overlay, heldOverlay)) {
                val effect = motion.fastEffectsSpec<Float>()
                val visibility = remember { MutableTransitionState(false) }
                visibility.targetState = overlay != null
                LaunchedEffect(visibility.isIdle, overlay) {
                    if (overlay == null && visibility.isIdle) heldOverlay = null
                }
                AnimatedVisibility(
                    visibleState = visibility,
                    enter = fadeIn(effect),
                    exit = fadeOut(effect),
                ) {
                    // 播放器只挂一份组合：栈内存在播放层就一直保留（引擎不断、音频继续）。
                    // 栈顶时可见可交互；用户进了别的页面时降到内容下层并透明、屏蔽输入，
                    // 返回时立刻恢复画面。只有真正退出播放（overlay 为空）才销毁。
                    val keepAlive = playerAlive && !playerVisible
                    Box(
                        Modifier
                            .fillMaxSize()
                            .alpha(if (keepAlive) 0f else 1f)
                            .then(if (keepAlive) Modifier.clearAndSetSemantics {} else Modifier),
                    ) {
                        (overlay ?: heldOverlay)?.let { dest ->
                            key(dest) {
                                Route(
                                    dest,
                                    onPush = vm::push,
                                    onPop = vm::pop,
                                    onChannel = vm::channel,
                                    onOpenGuide = { guideOpen = true },
                                    onOpenDynamic = { vm.channel(Dest.Dynamic) },
                                    playbackHistory = if (playerVisible && overlay === dest) PlayerHistoryControls(
                                        canGoBack = vm.canMovePlayback(dest, -1),
                                        canGoForward = vm.canMovePlayback(dest, 1),
                                        move = { vm.movePlayback(dest, it) },
                                    ) else null,
                                    onPlaybackStarted = { vm.recordPlayback(dest, it) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val openChannel: (Int) -> Unit = { index ->
        val destination = axisDests.getOrElse(index) { Dest.Home }
        if (destination == Dest.Home) immersiveHome = false
        vm.channel(destination)
    }
    val stepChannel: (Int) -> Unit = { delta ->
        val next = (axisIndex + delta).coerceIn(axisDests.indices)
        if (next != axisIndex) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            openChannel(next)
        }
    }
    // F5 刷新当前列表页：焦点挂在壳上，页面输入框/播放器先消费按键，不会抢。
    val shellFocus = remember { FocusRequester() }
    var feedPaging by remember { mutableStateOf<((FeedCommand) -> Boolean)?>(null) }
    val registerFeedPaging: (((FeedCommand) -> Boolean)?) -> Unit = remember { { feedPaging = it } }
    LaunchedEffect(stageVisible, playerAlive) {
        if (!playerAlive) runCatching { shellFocus.requestFocus() }
    }
    val quickToast = QuickActions.toast
    fun isRefreshShortcut(event: KeyEvent): Boolean =
        event.type == KeyEventType.KeyDown &&
            event.desktopShortcut(if (isDesktopHost()) settings.desktopShortcuts else emptyMap()) == DesktopShortcut.Refresh
    LaunchedEffect(quickToast) {
        if (quickToast != null) {
            delay(1800)
            QuickActions.dismissToast(quickToast)
        }
    }
    val cardPreview: (@Composable (VideoItem, Modifier) -> Unit)? =
        if (isDesktopHost() && !playerAlive && heldOverlay == null && !stageVisible && !guideOpen) {
            { item, modifier -> HoverVideoPreview(item, modifier) }
        } else null
    CompositionLocalProvider(
        LocalVideoCardPreview provides cardPreview,
        LocalDesktopShortcuts provides settings.desktopShortcuts,
        LocalWheelSpeed provides settings.wheelSpeedPercent,
        LocalFeedPaging provides registerFeedPaging,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pageMouseButtons { direction ->
                    if (!guideOpen) {
                        if (direction < 0 && stageVisible && !playerAlive) immersiveHome = false
                        else vm.movePage(direction)
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (
                        !playerVisible && base !is Dest.Search && !guideOpen &&
                        event.type == KeyEventType.KeyDown && event.key == Key.K &&
                        (event.isCtrlPressed xor event.isMetaPressed) && !event.isAltPressed && !event.isShiftPressed &&
                        isDesktopHost()
                    ) {
                        SearchEntry.fresh = true
                        vm.push(Dest.Search(""))
                        return@onPreviewKeyEvent true
                    }
                    val bare = !event.isCtrlPressed && !event.isShiftPressed &&
                        !event.isAltPressed && !event.isMetaPressed
                    if (!bare || event.type != KeyEventType.KeyDown || isRefreshShortcut(event)) return@onPreviewKeyEvent false
                    if (!stageVisible || playerAlive || guideOpen) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> {
                            if (feedPaging?.invoke(FeedCommand.Back) != true) immersiveHome = false
                            true
                        }
                        Key.DirectionUp, Key.PageUp -> feedPaging?.invoke(FeedCommand.Previous) == true
                        Key.DirectionDown, Key.PageDown -> feedPaging?.invoke(FeedCommand.Next) == true
                        else -> false
                    }
                }
                .onKeyEvent { event ->
                    if (guideOpen) return@onKeyEvent false
                    if (isRefreshShortcut(event)) {
                        PageRefresh.refreshCurrent()
                        return@onKeyEvent true
                    }
                    val bare = !event.isCtrlPressed && !event.isShiftPressed &&
                        !event.isAltPressed && !event.isMetaPressed
                    if (!bare || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    if (chrome != BiliChrome.Axis || playerVisible || stageVisible) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> {
                            stepChannel(-1)
                            true
                        }
                        Key.DirectionRight -> {
                            stepChannel(1)
                            true
                        }
                        else -> false
                    }
                }
                .then(
                    if (chrome == BiliChrome.Axis) Modifier.aliAxisPressDrag(stepChannel) else Modifier,
                )
                .focusRequester(shellFocus)
                .focusable(),
        ) {
            val toastText = remember { mutableStateOf("") }
            SideEffect { quickToast?.let { toastText.value = it } }
            BiliShell(
                chrome = chrome,
                channels = channels,
                selected = axisIndex,
                onSelect = openChannel,
                onSearch = {
                    SearchEntry.fresh = true
                    vm.push(Dest.Search(""))
                },
                reserveRail = base.showsShellChrome() && !stageVisible,
                overlay = overlayLayer,
                overlayBelowContent = playerAlive && !playerVisible,
                floating = {
                    AnimatedVisibility(
                        visible = quickToast != null,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 16.dp, end = 16.dp, bottom = shellBottomClearance() + 16.dp),
                        enter = fadeIn(aliSpring(AliSpring.Gentle)) + scaleIn(aliSpring(AliSpring.Bouncy), initialScale = .92f),
                        exit = fadeOut(aliSpring(AliSpring.Gentle)) + scaleOut(aliSpring(AliSpring.Spatial), targetScale = .94f),
                    ) {
                        Box(
                            Modifier
                                .widthIn(max = 420.dp)
                                .aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.large)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                        ) {
                            Text(
                                toastText.value,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                },
                content = body,
            )
        }
    }

    UpdatePrompt(settings.autoCheckUpdate, settings.skippedVersion, defer = guideOpen)
    if (guideOpen) {
        StartupGuide(DISCLAIMER, onDismiss = { guideOpen = false })
    }
}

@Composable
private fun ShortLinkDialog(link: UrlHit.ShortLink, onDismiss: () -> Unit, onResolved: (UrlHit) -> Unit) {
    var attempt by remember(link) { mutableStateOf(0) }
    var error by remember(link) { mutableStateOf<String?>(null) }
    LaunchedEffect(link, attempt) {
        AppGraph.repo.resolveShortLink(link).onSuccess(onResolved).onFailure {
            error = it.message ?: "短链接暂时无法打开"
        }
    }
    AliStageDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (error == null) "正在打开短链接" else "短链接打开失败") },
        text = {
            val message = error
            if (message == null) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            else Text(message)
        },
        confirmButton = {
            if (error != null) TextButton(onClick = { error = null; attempt++ }) { Text("重试") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun Route(
    dest: Dest,
    onPush: (Dest) -> Unit,
    onPop: () -> Unit,
    onChannel: (Dest) -> Unit = {},
    onOpenGuide: () -> Unit,
    onOpenDynamic: () -> Unit,
    homeImmersive: Boolean = true,
    counts: MessageCounts? = null,
    onInboxRead: () -> Unit = {},
    onHomeImmersive: (Boolean) -> Unit = {},
    homeActive: Boolean = false,
    contentVisible: Boolean = true,
    playbackHistory: PlayerHistoryControls? = null,
    onPlaybackStarted: (Dest) -> Unit = {},
) {
    fun savedStart(item: VideoItem): Long? {
        val seconds = item.historyProgressSec?.takeIf { it > 0 } ?: return null
        if (item.cid <= 0 || AppGraph.playbackMemory.read(item.bvid, item.cid) > 0) return null
        return app.ailiaili.core.model.playbackResumePosition(seconds * 1000L, item.durationSec * 1000L).takeIf { it > 0 }
    }

    fun openPlayAll(items: List<VideoItem>, stopAfterQueue: Boolean = false, planned: Boolean = false) {
        val playable = items.filter { it.bvid.isNotBlank() && !it.isLive && ContentFilter.allows(it) }
        if (playable.isEmpty()) {
            QuickActions.showToast("当前列表没有可播放的视频")
            return
        }
        val queue = playable.map {
            app.ailiaili.core.model.QueueItem(
                bvid = it.bvid,
                cid = it.cid,
                title = it.title,
                cover = it.cover,
                author = it.author,
                ownerMid = it.ownerMid,
                durationSec = it.durationSec,
                plannedStartMs = if (planned) it.watchLaterStartMs() else null,
            )
        }
        val first = playable.first()
        onPush(
            Dest.Play(
                bvid = first.bvid,
                cid = first.cid,
                aid = first.aid,
                startAtMs = queue.first().plannedStartMs ?: savedStart(first),
                title = first.title,
                cover = first.cover,
                author = first.author,
                ownerMid = first.ownerMid,
                durationSec = first.durationSec,
                queue = queue,
                queueIndex = 0,
                stopAfterQueue = stopAfterQueue,
            ),
        )
    }

    fun openVideoAt(item: VideoItem, position: Long?, episodeId: Long = 0) {
        when {
            item.isLive && item.roomId > 0 -> onPush(Dest.Live(item.roomId, item.title))
            item.bvid.isNotBlank() -> onPush(
                Dest.Play(
                    bvid = item.bvid,
                    cid = item.cid,
                    aid = item.aid,
                    title = item.title,
                    cover = item.cover,
                    author = item.author,
                    ownerMid = item.ownerMid,
                    durationSec = item.durationSec,
                    viewCount = item.viewCount,
                    likeCount = item.likeCount,
                    danmakuCount = item.danmakuCount,
                    coinCount = item.coinCount,
                    favoriteCount = item.favoriteCount,
                    ownerFace = item.ownerFace,
                    pubdate = item.pubdate,
                    epId = episodeId,
                    startAtMs = position,
                ),
            )
        }
    }
    fun openVideo(item: VideoItem) = openVideoAt(item, savedStart(item))
    var shortLink by remember(dest) { mutableStateOf<UrlHit.ShortLink?>(null) }
    fun openLink(hit: UrlHit) {
        when (hit) {
            is UrlHit.Video -> onPush(Dest.Play(bvid = hit.bvid, startAtMs = hit.positionMs, startPage = hit.page))
            is UrlHit.Space -> onPush(Dest.Space(hit.mid))
            is UrlHit.Post -> onPush(Dest.DynamicPost(hit.id))
            is UrlHit.Live -> onPush(Dest.Live(hit.roomId, "直播"))
            is UrlHit.Keyword -> onPush(Dest.Search(hit.word))
            is UrlHit.ShortLink -> shortLink = hit
        }
    }
    shortLink?.let { link ->
        ShortLinkDialog(link, onDismiss = { shortLink = null }, onResolved = {
            shortLink = null
            openLink(it)
        })
    }

    fun openAuthor(item: VideoItem) {
        if (item.ownerMid > 0) onPush(Dest.Space(item.ownerMid))
    }
    when (dest) {
        Dest.Home -> HomeRoute(
            unread = counts?.total ?: 0,
            onMessages = { onPush(Dest.Messages) },
            onPlayQueue = { openPlayAll(it, stopAfterQueue = true) },
            onVideo = ::openVideo,
            onAuthor = ::openAuthor,
            onSearch = {
                SearchEntry.fresh = true
                onPush(Dest.Search(""))
            },
            onHistory = { onChannel(Dest.History) },
            onOffline = { onChannel(Dest.Cache) },
            immersive = homeImmersive,
            onImmersive = onHomeImmersive,
            active = homeActive,
            onCommentDetail = { aid, rpid -> onPush(Dest.CommentDetail(aid, rpid)) },
            onSpace = { mid -> onPush(Dest.Space(mid)) },
            onFeedVideo = { item, position -> openVideoAt(item, position.takeIf { it > 0 }) },
            onResume = { openVideoAt(it.video, it.positionMs, it.episodeId) },
        )
        Dest.Dynamic -> DynamicRoute(
            visible = contentVisible,
            onPlayAll = { openPlayAll(it, stopAfterQueue = true) },
            onVideo = ::openVideo,
            onAuthor = ::openAuthor,
            onLogin = { onPush(Dest.Login) },
            onPost = { onPush(Dest.DynamicPost(it.id)) },
        )
        Dest.Mine -> MineRoute(
            onResume = { openVideoAt(it.video, it.positionMs, it.episodeId) },
            onLocal = { onPush(Dest.Local(it.bvid, it.cid)) },
            onDownloads = { onPush(Dest.Downloads) },
            onHome = { onChannel(Dest.Home) },
            onLogin = { onPush(Dest.Login) },
            onSpace = { onPush(Dest.Space(it)) },
            onOpenFolder = rememberOpenFavoriteFolder { onChannel(Dest.Favorites) },
            onOpenDynamic = onOpenDynamic,
            onRelations = { mid, followers -> onPush(Dest.Relations(mid, followers)) },
            onFollowedSeasons = { onPush(Dest.FollowedSeasons) },
        )
        Dest.Settings -> SettingsRoute(
            onLogout = {},
            onOpenCache = { onChannel(Dest.Cache) },
            onOpenAuthor = { mid -> onPush(Dest.Space(mid)) },
            onOpenGuide = onOpenGuide,
        )
        is Dest.Search -> SearchRoute(
            dest.keyword,
            onPop,
            ::openVideo,
            ::openAuthor,
            onOpenLink = ::openLink,
            onBangumi = { onPush(Dest.Bangumi(it.seasonId, it.title)) },
        )
        is Dest.Bangumi -> SeasonRoute(
            dest.seasonId,
            dest.title,
            onPop,
            visible = contentVisible,
            onLogin = { onPush(Dest.Login) },
            onPlay = { ep, seasonTitle, episodes, start ->
                val queue = episodes.map {
                    app.ailiaili.core.model.QueueItem(
                        bvid = it.bvid,
                        cid = it.cid,
                        title = bangumiPlayTitle(seasonTitle, it.title, it.longTitle),
                        cover = it.cover,
                        durationSec = it.durationSec,
                        epId = it.epId,
                    )
                }
                onPush(
                    Dest.Play(
                        bvid = ep.bvid,
                        cid = ep.cid,
                        aid = ep.aid,
                        epId = ep.epId,
                        startAtMs = start,
                        title = bangumiPlayTitle(seasonTitle, ep.title, ep.longTitle),
                        cover = ep.cover,
                        durationSec = ep.durationSec,
                        queue = queue,
                        queueIndex = episodes.indexOf(ep).coerceAtLeast(0),
                    ),
                )
            },
        )
        Dest.Regions, is Dest.RegionRank -> RegionRoute(
            initialTid = (dest as? Dest.RegionRank)?.tid,
            onBack = if (dest is Dest.RegionRank) onPop else null,
            onVideo = ::openVideo,
            onAuthor = ::openAuthor,
            onPlayAll = ::openPlayAll,
            onSearch = { onPush(Dest.Search(it)) },
        )
        is Dest.Space -> SpaceRoute(
            dest.mid,
            onPop,
            ::openVideo,
            onOpenFolder = { onPush(Dest.FavList(it.id, it.title)) },
            onPlayAll = ::openPlayAll,
            onAuthor = ::openAuthor,
            onLogin = { onPush(Dest.Login) },
            visible = contentVisible,
            onRelations = { mid, followers -> onPush(Dest.Relations(mid, followers)) },
            onPost = { onPush(Dest.DynamicPost(it)) },
        )
        Dest.FollowedSeasons -> app.ailiaili.feature.search.FollowedSeasonsRoute(
            onBack = onPop,
            onLogin = { onPush(Dest.Login) },
            onSeason = { onPush(Dest.Bangumi(it.seasonId, it.title)) },
        )
        is Dest.Relations -> app.ailiaili.feature.space.RelationsRoute(
            mid = dest.mid,
            followers = dest.followers,
            visible = contentVisible,
            onLogin = { onPush(Dest.Login) },
            onBack = onPop,
            onSpace = { onPush(Dest.Space(it)) },
        )
        Dest.History -> HistoryRoute(
            onPop, { item, position -> openVideoAt(item, position ?: savedStart(item)) },
            visible = contentVisible, onAuthor = ::openAuthor, onLogin = { onPush(Dest.Login) },
            onMoment = { openVideoAt(it.video, it.positionMs, it.episodeId) },
        )
        Dest.Favorites -> FavoritesRoute(
            onPop, ::openVideo, ::openAuthor, onLogin = { onPush(Dest.Login) },
            onPlayAll = { openPlayAll(it, stopAfterQueue = true) }, visible = contentVisible,
        )
        is Dest.FavList -> FavVideosRoute(
            dest.id, dest.title, onPop, ::openVideo, ::openAuthor,
            onLogin = { onPush(Dest.Login) },
            onPlayAll = ::openPlayAll, visible = contentVisible,
        )
        Dest.WatchLater -> WatchLaterRoute(
            onPop, { openVideoAt(it, it.watchLaterStartMs()) }, ::openAuthor,
            visible = contentVisible,
            onLogin = { onPush(Dest.Login) },
            onPlayAll = { openPlayAll(it, stopAfterQueue = true, planned = true) },
        )
        Dest.Messages -> MessagesRoute(
            counts = counts,
            visible = contentVisible,
            onOpenLink = ::openLink,
            onRead = onInboxRead,
            onBack = onPop,
            onOpen = { onPush(Dest.Chat(it.talkerId, it.name)) },
            onLogin = { onPush(Dest.Login) },
        )
        is Dest.Chat -> ChatRoute(dest.talkerId, dest.name, onPop, visible = contentVisible, onOpenLink = ::openLink)
        Dest.Cache, Dest.Downloads -> CacheRoute(
            onPop, openQueue = dest == Dest.Downloads, visible = contentVisible,
            addDialog = { seed, dismiss, queued -> NewDownloadDialog(seed, dismiss, queued) },
            onPlaylist = { entries ->
                entries.firstOrNull()?.let { first ->
                    onPush(Dest.Local(first.bvid, first.cid, entries.map { it.key }))
                }
            },
        ) { onPush(Dest.Local(it.bvid, it.cid)) }
        Dest.Login -> LoginRoute(onBack = onPop, onSuccess = onPop)
        is Dest.Play -> PlayerRoute(
            bvid = dest.bvid,
            liveRoom = null,
            liveTitle = "",
            onBack = onPop,
            onSpace = { onPush(Dest.Space(it)) },
            seedCid = dest.cid,
            seedAid = dest.aid,
            seedTitle = dest.title,
            seedCover = dest.cover,
            seedAuthor = dest.author,
            seedOwnerMid = dest.ownerMid,
            seedDurationSec = dest.durationSec,
            seedViewCount = dest.viewCount,
            seedLikeCount = dest.likeCount,
            seedDanmakuCount = dest.danmakuCount,
            seedCoinCount = dest.coinCount,
            seedFavoriteCount = dest.favoriteCount,
            seedOwnerFace = dest.ownerFace,
            seedPubdate = dest.pubdate,
            seedEpId = dest.epId,
            queue = dest.queue,
            queueIndex = dest.queueIndex,
            stopAfterQueue = dest.stopAfterQueue,
            startAtMs = dest.startAtMs,
            startPage = dest.startPage,
            onOpenVideo = ::openVideo,
            onTag = { onPush(Dest.Search(it)) },
            onOpenCommentDetail = { aid, comment -> onPush(Dest.CommentDetail(aid, comment.rpid)) },
            onOpenDownloads = { onPush(Dest.Downloads) },
            playbackHistory = playbackHistory,
            onPlaybackStarted = { played -> played?.let { onPlaybackStarted(dest.played(it)) } },
        )
        is Dest.Live -> PlayerRoute(
            bvid = null,
            liveRoom = dest.roomId,
            liveTitle = dest.title,
            onBack = onPop,
            onSpace = { onPush(Dest.Space(it)) },
            playbackHistory = playbackHistory,
            onPlaybackStarted = { onPlaybackStarted(dest) },
        )
        is Dest.Local -> {
            val lookup by produceState<Result<List<CacheEntry>>?>(null, dest) {
                value = withContext(ioDispatcher) { runCatching { dest.resolveLocal(AppGraph.cache.list()) } }
            }
            val entries = lookup?.getOrNull().orEmpty()
            if (entries.isNotEmpty()) {
                PlayerRoute(
                    bvid = null,
                    liveRoom = null,
                    liveTitle = "",
                    localPlaylist = entries,
                    queueIndex = entries.indexOfFirst { it.bvid == dest.bvid && it.cid == dest.cid }.coerceAtLeast(0),
                    onBack = onPop,
                    onSpace = { onPush(Dest.Space(it)) },
                    playbackHistory = playbackHistory,
                    onLocalStarted = { onPlaybackStarted(dest.copy(bvid = it.bvid, cid = it.cid)) },
                    onOpenOriginal = { entry, position ->
                        onPush(
                            Dest.Play(
                                bvid = entry.bvid,
                                cid = entry.cid,
                                epId = entry.episodeId,
                                cover = entry.cover,
                                startAtMs = position.takeIf { it > 0 },
                            ),
                        )
                    },
                )
            } else {
                AliStageBody {
                    AliStagePageHeader("离线播放", onBack = onPop, actions = {
                        if (playbackHistory != null) PlayerHistoryButtons(playbackHistory)
                    })
                    if (lookup == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            BiliLoadingState(label = "正在打开缓存…")
                        }
                    } else {
                        AliStageNotice(
                            "离线缓存不可用",
                            "文件可能已移动或删除。返回离线缓存页后刷新列表。",
                            Icons.Filled.Download,
                            actionLabel = "返回离线缓存",
                            onAction = onPop,
                        )
                    }
                }
            }
        }
        is Dest.DynamicPost -> app.ailiaili.feature.dynamic.DynamicDetailRoute(
            onNavigate = ::openLink,
            id = dest.id,
            seed = null,
            onBack = onPop,
            onAuthor = { onPush(Dest.Space(it)) },
            onVideo = ::openVideo,
        )
        is Dest.CommentDetail -> app.ailiaili.feature.player.CommentDetailRoute(
            aid = dest.aid,
            rootRpid = dest.rpid,
            seed = null,
            onBack = onPop,
            onSpace = { onPush(Dest.Space(it)) },
            onVideo = ::openVideo,
        )
    }
}
