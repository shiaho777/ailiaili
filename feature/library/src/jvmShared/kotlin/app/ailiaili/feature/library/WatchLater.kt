package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.launch

@Composable
fun WatchLaterRoute(
    onBack: () -> Unit, onVideo: (VideoItem) -> Unit, onAuthor: (VideoItem) -> Unit, onLogin: () -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit, visible: Boolean = true,
) {
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn("稍后再看", "登录后继续观看你保存的视频。", Icons.Filled.Schedule, onBack, onLogin)
        return
    }
    val owner = session.accountKey
    val vm = accountViewModel("later") { ListViewModel { AppGraph.repo.watchLater() } }
    LaunchedEffect(vm, visible) { if (visible) vm.onEnter() }
    if (visible) RegisterPageRefresh(vm::reload)
    val recent by AppGraph.playbackMemory.recent.collectAsState()
    val videos = remember(vm.items, recent, owner) { laterProgress(vm.items, recent.filter { it.accountKey == owner }) }
    val settings by AppGraph.repo.settings.collectAsState()
    val library = remember(owner) { AppGraph.library(owner) }
    val pins by library.watchLaterPins.collectAsState()
    val manage = rememberContentFilterEditor()
    fun active() = owner == AppGraph.repo.session.value.accountKey
    suspend fun remove(item: VideoItem): Result<Unit> {
        if (!active()) return Result.failure(IllegalStateException("账号已切换"))
        if (item.aid <= 0) return Result.failure(IllegalStateException("这条内容不能移出"))
        val result = AppGraph.repo.removeWatchLater(item.aid)
        if (result.isSuccess && item.stableKey in library.watchLaterPins.value) library.pinWatchLater(listOf(item.stableKey), false)
        return result
    }
    key(owner) {
        val scope = rememberCoroutineScope()
        var adding by remember { mutableStateOf(false) }
        StageOverlayWhen(adding) {
            WatchLaterAdd(vm.items, { planLink(it, AppGraph.repo) },
                add = { item ->
                    if (!active()) Result.failure(IllegalStateException("账号已切换"))
                    else AppGraph.repo.addWatchLater(item.aid)
                },
                close = { adding = false },
                added = { adding = false; vm.reload(); QuickActions.showToast("已加入稍后再看") },
            )
        }
        LaterPage(
            vm, videos, pins, settings.playbackSpeed.coerceIn(.25f, 4f), settings.autoPlayNext, visible,
            onBack, onVideo, onAuthor, onPlayAll, manage, add = { adding = true },
            pin = { items, value ->
                scope.launch {
                    if (!library.pinWatchLater(items.map { it.stableKey }, value)) QuickActions.showToast("置顶保存失败")
                }
            },
            offline = { items ->
                scope.launch {
                    library.appendToPlan(items).onSuccess { count ->
                        val skipped = items.count { it.cid <= 0 }
                        val result = if (count > 0) "已加入随身片单 $count 条，到离线页确认下载" else "没有新增视频"
                        QuickActions.showToast(if (skipped > 0) "$result，$skipped 条缺少分 P 信息" else result)
                    }.onFailure { QuickActions.showToast("随身片单保存失败") }
                }
            },
            remove = { targets ->
                if (active() && targets.isNotEmpty()) {
                    if (targets.size == 1) vm.delete(targets.single()) { remove(targets.single()) }
                    else vm.removeBatch(targets, ::remove)
                }
            },
            clear = {
                if (active()) vm.deleteAll {
                    check(active()) { "账号已切换" }
                    AppGraph.repo.clearWatchLater().onSuccess {
                        library.pinWatchLater(library.watchLaterPins.value, false)
                    }
                }
            },
        )
    }
}

private val mixSaver = listSaver<WatchMix, Any>(
    save = { listOf(it.minutes, ArrayList(it.fixed), ArrayList(it.skipped), it.fill) },
    restore = { WatchMix(it[0] as Int, (it[1] as List<*>).filterIsInstance<String>(),
        (it[2] as List<*>).filterIsInstance<String>().toSet(), it[3] as Boolean) },
)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun LaterPage(
    vm: ListViewModel, videos: List<VideoItem>, pins: List<String>, speed: Float, autoPlay: Boolean, visible: Boolean,
    onBack: () -> Unit, open: (VideoItem) -> Unit, author: (VideoItem) -> Unit, play: (List<VideoItem>) -> Unit,
    manage: () -> Unit, add: () -> Unit, pin: (List<VideoItem>, Boolean) -> Unit, offline: (List<VideoItem>) -> Unit,
    remove: (List<VideoItem>) -> Unit, clear: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var stage by rememberSaveable { mutableStateOf(WatchStage.All) }
    var order by rememberSaveable { mutableStateOf(LaterOrder.Recent) }
    var mix by rememberSaveable(stateSaver = mixSaver) { mutableStateOf(WatchMix()) }
    var planning by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf<LaterRemoval?>(null) }
    val feedback = remember { SnackbarHostState() }
    var staged by remember { mutableStateOf<VideoItem?>(null) }
    var restoreScroll by remember { mutableStateOf<(() -> Unit)?>(null) }
    val remaining = remember(videos, staged) { videos.filterNot { it.stableKey == staged?.stableKey } }
    val available = rememberFilteredVideos(remaining)
    val shown = remember(available, query, stage, order, pins) { laterResults(available, query, stage, order, pins) }
    val filtered = query.isNotBlank() || stage != WatchStage.All
    val selected = shown.filter { it.stableKey in picked }
    val cleanable = remember(shown, pins) { shown.filter { it.stage() == WatchStage.Finished && it.stableKey !in pins && it.aid > 0 } }
    val mixPlan = remember(available, shown, mix, speed, autoPlay) { mix.build(available, shown, speed, autoPlay) }
    val regular = rememberLazyListState()
    val narrowed = rememberLazyListState()
    val list = if (filtered) narrowed else regular
    val bottom = shellBottomClearance()
    val busy = vm.clearing || vm.removing
    fun finish() {
        editing = false
        picked = emptySet()
    }
    fun reset() {
        query = ""
        stage = WatchStage.All
        finish()
    }
    fun back() {
        when {
            planning -> planning = false
            editing -> finish()
            query.isNotEmpty() -> { query = ""; narrowed.requestScrollToItem(0) }
            filtered -> reset()
            else -> onBack()
        }
    }
    fun toggle(item: VideoItem) {
        editing = true
        picked = if (item.stableKey in picked) picked - item.stableKey else picked + item.stableKey
    }
    val currentRemove by rememberUpdatedState(remove)
    fun commit() {
        val item = staged ?: return
        staged = null
        restoreScroll = null
        currentRemove(listOf(item))
    }
    fun stageRemoval(item: VideoItem) {
        if (vm.clearing) return
        commit()
        val index = list.firstVisibleItemIndex
        val offset = list.firstVisibleItemScrollOffset
        if (shown.getOrNull(index)?.stableKey == item.stableKey) {
            val next = shown.getOrNull(index + 1)?.stableKey
            restoreScroll = {
                val top = list.layoutInfo.visibleItemsInfo.firstOrNull()?.key
                if (top == null || top == next || top == item.stableKey) list.requestScrollToItem(index, offset)
            }
        }
        staged = item
    }
    DisposableEffect(vm, visible) { onDispose { commit() } }
    LaunchedEffect(staged) {
        val item = staged ?: return@LaunchedEffect
        val undo = feedback.offerUndo("已移出稍后再看")
        if (staged != item) return@LaunchedEffect
        if (undo) {
            staged = null
            restoreScroll?.invoke()
            restoreScroll = null
        } else commit()
    }
    BackHandler(visible && (editing || filtered || query.isNotEmpty() || planning), { back() })
    StageOverlay(confirm) { request ->
        LaterRemovalDialog(request, { confirm = null }) {
            confirm = null
            finish()
            if (request.all) clear() else remove(request.items)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = bottom)) {
        val wide = maxWidth >= 800.dp
        val labeled = maxWidth >= 580.dp
        val narrow = maxWidth < 365.dp
        val side = (maxWidth * .36f).coerceIn(310.dp, 410.dp)
        val hasVideos = available.isNotEmpty()
        val usePanel = wide && hasVideos
        val changeMix: (WatchMix) -> Unit = { mix = it }
        val replace: (WatchMix) -> Unit = { proposed ->
            val alternative = proposed.build(available, shown, speed, autoPlay)
            if (alternative.videos.any { it.stableKey !in proposed.fixed }) mix = proposed
            else QuickActions.showToast("没有其他合适的组合，已保留当前推荐")
        }
        val start: (List<VideoItem>) -> Unit = { planning = false; play(it) }
        LaunchedEffect(wide) { if (wide) planning = false }
        if (planning && !wide) {
            AliStagePanel(Modifier.fillMaxSize().padding(8.dp), PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                WatchLineupPanel(mix, mixPlan, changeMix, start, Modifier.fillMaxSize(), replace = replace, close = { planning = false })
            }
            return@BoxWithConstraints
        }
        Column(Modifier.fillMaxSize()) {
            AliStagePageHeader("稍后再看", onBack = { back() }, globalSearch = false) {
                if (editing) {
                    BiliTextButton({ finish() }) { Text("完成") }
                } else {
                    if (hasVideos && !wide) BiliHeaderAction(Icons.Filled.Schedule, "这次看", { planning = true }, showLabel = true)
                    if (hasVideos && !narrow) BiliHeaderAction(Icons.Filled.Checklist, "多选", { editing = true }, showLabel = labeled, tonal = false)
                    val ready = !busy && staged == null && !vm.loading
                    if (labeled || !hasVideos) {
                        BiliHeaderAction(Icons.Filled.AddLink, "添加视频", add, showLabel = labeled, enabled = ready)
                        AliStageIconButton(Icons.Filled.Refresh, "刷新", vm::reload, enabled = ready)
                    } else {
                        Box {
                            var menu by remember { mutableStateOf(false) }
                            AliStageIconButton(Icons.Filled.MoreVert, "更多列表操作", { menu = true })
                            AliStageMenu(menu, { menu = false }) {
                                if (narrow) BiliMenuItem(text = "多选", onClick = { menu = false; editing = true })
                                BiliMenuItem(text = "添加视频", enabled = ready, onClick = { menu = false; add() })
                                BiliMenuItem(text = "刷新", enabled = ready, onClick = { menu = false; vm.reload() })
                            }
                        }
                    }
                }
            }
            AliStageBody(Modifier.weight(1f), maxWidth = 1320.dp) {
                LoadBox(vm.loading || busy, vm.error, remaining.isEmpty(), "稍后再看是空的", vm::reload,
                    onRefresh = vm::reload, refreshEnabled = !editing && !busy && staged == null, refreshing = vm.loading && remaining.isNotEmpty(),
                    emptyMessage = "点右上角添加视频，或从视频菜单加入稍后再看。") {
                    if (!hasVideos) {
                        FilteredEmptyState(manage)
                        return@LoadBox
                    }
                    Row(Modifier.fillMaxSize().padding(horizontal = if (wide) 14.dp else 8.dp).padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!editing) {
                                LaterSearch(query, { query = it; narrowed.requestScrollToItem(0) }, order,
                                    { order = it; list.requestScrollToItem(0) })
                                AliStageTabs(WatchStage.entries.map { it.label }, stage.ordinal, {
                                    stage = WatchStage.entries[it]
                                    narrowed.requestScrollToItem(0)
                                }, Modifier.fillMaxWidth(), underline = true)
                                LaterActions(shown, filtered, cleanable.size, busy || staged != null,
                                    { play(shown) }, { confirm = LaterRemoval(cleanable, finished = true) })
                            } else {
                                LaterSelection(selected, shown.size, busy || staged != null,
                                    allowClear = !filtered && !ContentFilter.active && !busy && staged == null,
                                    all = { picked = if (selected.size == shown.size) emptySet() else shown.mapTo(hashSetOf()) { it.stableKey } },
                                    play = { play(selected) }, offline = { offline(selected); finish() },
                                    remove = {
                                        if (selected.size == 1) stageRemoval(selected.single())
                                        else if (selected.isNotEmpty()) confirm = LaterRemoval(selected)
                                        finish()
                                    }, clear = { confirm = LaterRemoval(remaining, all = true) })
                            }
                            if (vm.error != null) LibraryChip(Icons.Filled.Refresh, "刷新失败，重试", vm::reload)
                            AliTabContent(stage, Modifier.weight(1f)) {
                                if (shown.isEmpty()) {
                                    BiliEmptyState("没有匹配的视频", Modifier.fillMaxSize(),
                                        action = { BiliTextButton(::reset) { Text("重置筛选") } })
                                } else {
                                    StageLazyColumn(Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current)
                                        .testTag("later-list"), state = list, contentPadding = PaddingValues(bottom = 10.dp)) {
                                        itemsIndexed(shown, key = { _, item -> item.stableKey }) { index, item ->
                                            val pinned = item.stableKey in pins
                                            LaterRow(item, pinned, item.stableKey in mix.fixed, if (editing) item.stableKey in picked else null,
                                                { toggle(item) }, { open(item) }, { author(item) }, { play(shown.drop(index)) },
                                                { pin(listOf(item), !pinned) }, { offline(listOf(item)) }, { stageRemoval(item) },
                                                { mix = mix.toggle(item.stableKey) }, Modifier)
                                        }
                                    }
                                }
                            }
                        }
                        if (usePanel) AliStagePanel(Modifier.width(side).fillMaxHeight(), PaddingValues(12.dp)) {
                            WatchLineupPanel(mix, mixPlan, changeMix, start, Modifier.fillMaxSize(), replace = replace)
                        }
                    }
                }
            }
        }
        BiliSnackbarHost(feedback, Modifier.align(Alignment.BottomCenter))
    }
}
