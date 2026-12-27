package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun HistoryRoute(
    onBack: () -> Unit, onVideo: (VideoItem, Long?) -> Unit, onLogin: () -> Unit, onMoment: (ResumePlayback) -> Unit,
    onAuthor: (VideoItem) -> Unit, visible: Boolean,
) {
    val session by AppGraph.repo.session.collectAsState()
    val owner = session.accountKey
    val library = remember(owner) { AppGraph.library(owner) }
    val notes by library.notes.collectAsState()
    val recent by AppGraph.playbackMemory.recent.collectAsState()
    val own = remember(recent, owner) { recent.filter { it.accountKey == owner } }
    val local = rememberFilteredEntries(own) { ContentFilter.allows(it.video) }
    val allowedNotes = rememberFilteredEntries(notes) { ContentFilter.allows(it.playback.video) }
    val manage = rememberContentFilterEditor()
    val video = accountViewModel("history-video") { HistoryViewModel(false) { AppGraph.repo.session.value.accountKey == owner } }
    val live = accountViewModel("history-live") { HistoryViewModel(true) { AppGraph.repo.session.value.accountKey == owner } }
    key(owner) {
        var section by rememberSaveable { mutableIntStateOf(if (session.loggedIn || local.isNotEmpty()) 0 else 2) }
        val holder = rememberSaveableStateHolder()
        val vm = if (section == 1) live else video
        val cloud = session.loggedIn && section != 2
        if (cloud && visible) {
            LaunchedEffect(vm) { vm.onEnter(AppGraph.playbackMemory.positionsRevision.value) }
            RegisterPageRefresh(vm::reload)
        }
        val tabs: @Composable (Modifier) -> Unit = { modifier ->
            AliStageTabs(listOf("视频", "直播", "笔记"), section, { section = it }, modifier)
        }
        Column(Modifier.fillMaxSize()) {
            AliStagePageHeader("历史", onBack = onBack, globalSearch = false) {
                if (cloud) {
                    if (vm.mutating) Text("正在删除…", style = MaterialTheme.typography.labelMedium)
                    AliStageIconButton(Icons.Filled.Refresh, "刷新", vm::reload, enabled = !vm.loading && !vm.mutating)
                }
            }
            AliStageBody(Modifier.weight(1f), maxWidth = 1240.dp) {
                StageSwap(section, Modifier.fillMaxSize()) { tab ->
                    holder.SaveableStateProvider(tab) {
                        if (tab == 2 || !session.loggedIn) {
                            Column(Modifier.fillMaxSize()) {
                                tabs(Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(horizontal = 12.dp))
                                if (tab == 2) {
                                    var query by rememberSaveable { mutableStateOf("") }
                                    NoteLibrary(library, query, { query = it }, rememberLazyListState(), onMoment, manage)
                                } else {
                                    GuestHistory(if (tab == 0) local else emptyList(), onLogin, onMoment)
                                }
                            }
                        } else {
                            val videos = rememberFilteredVideos(vm.items)
                            val entries = remember(videos, allowedNotes, local, owner) {
                                historyEntries(videos, allowedNotes, local) {
                                    AppGraph.playbackMemory.mark(it.bvid, it.cid, owner)?.updatedAt ?: 0L
                                }
                            }
                            HistoryBrowser(vm, entries, tab == 1, visible, tabs, manage, onVideo, onMoment, onAuthor,
                                { vm.clear(if (tab == 1) video else live) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestHistory(recent: List<ResumePlayback>, login: () -> Unit, play: (ResumePlayback) -> Unit) {
    if (recent.isEmpty()) {
        AliStageNotice("登录后同步观看记录", "本机时间笔记可以直接查看。", Icons.Filled.History,
            actionLabel = "登录哔哩哔哩", onAction = login)
        return
    }
    val state = rememberLazyListState()
    StageLazyColumn(Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current), state = state,
        contentPadding = PaddingValues(bottom = shellBottomClearance() + 12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("本机续看", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                BiliTextButton(login) { Text("登录同步历史") }
            }
        }
        items(recent, key = { it.mediaKey }) { mark ->
            VideoListRow(mark.video.title, mark.video.cover, { play(mark) }, panel = true, coverWidth = 108.dp,
                badge = app.ailiaili.core.model.formatClock(mark.positionMs), videoActions = false,
                coverProgress = if (mark.durationMs > 0) mark.positionMs.toFloat() / mark.durationMs else null,
                meta = { Text(listOf(mark.video.author, mark.partLabel).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall) })
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun HistoryBrowser(
    vm: HistoryViewModel, entries: List<HistoryEntry>, live: Boolean, visible: Boolean,
    tabs: @Composable (Modifier) -> Unit, manage: () -> Unit, open: (VideoItem, Long?) -> Unit,
    moment: (ResumePlayback) -> Unit, author: (VideoItem) -> Unit, clear: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.All) }
    var calendar by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    var deletion by remember { mutableStateOf<List<VideoItem>?>(null) }
    var around by remember { mutableStateOf<HistoryEntry?>(null) }
    var bookmarks by remember { mutableStateOf<HistoryEntry?>(null) }
    val results = remember(entries, query, day, filter, live) { historyResults(entries, query, day, filter, live) }
    val shown = results.shown
    val today = LocalDate.now()
    val oldest = remember(vm.items) { vm.items.lastOrNull { it.pubdate > 0 }?.let { app.ailiaili.core.model.formatDay(it.pubdate) } }
    val more = vm.hasMore && (day.isEmpty() || oldest == null || oldest >= day)
    val restricted = query.isNotBlank() || day.isNotEmpty() || filter != HistoryFilter.All
    val original = rememberLazyListState()
    val narrowed = rememberLazyListState()
    val list = if (restricted) narrowed else original
    val rail = rememberLazyListState()
    var autoPages by rememberSaveable(query, day, filter) { mutableIntStateOf(3) }
    val nearEnd by remember(list) {
        derivedStateOf {
            val layout = list.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= (layout.totalItemsCount - 4).coerceAtLeast(0)
        }
    }
    LaunchedEffect(vm.loadedPages, vm.loading, vm.error, vm.mutating, visible, nearEnd, more, query, day, filter,
        shown.isEmpty(), editing, around, bookmarks) {
        if (!visible || !more || vm.loading || vm.error != null || vm.mutating || editing || around != null || bookmarks != null) return@LaunchedEffect
        if (restricted || shown.isEmpty()) {
            if (autoPages <= 0 || shown.isNotEmpty() && !nearEnd) return@LaunchedEffect
            delay(350)
            autoPages--
        } else if (!nearEnd) return@LaunchedEffect
        vm.loadMore()
    }
    fun finish() {
        editing = false
        picked = emptySet()
    }
    fun changed() {
        finish()
        narrowed.requestScrollToItem(0)
    }
    fun reset() {
        query = ""
        day = ""
        filter = HistoryFilter.All
        changed()
    }
    fun chooseDay(value: String) {
        day = value
        calendar = false
        changed()
    }
    fun select(value: HistoryFilter) {
        filter = value
        changed()
    }
    fun next() {
        autoPages = 2
        vm.loadMore()
    }
    fun toggle(entry: HistoryEntry) {
        editing = true
        picked = if (entry.key in picked) picked - entry.key else picked + entry.key
    }
    BackHandler(visible && (editing || restricted || query.isNotEmpty())) {
        when {
            editing -> finish()
            query.isNotEmpty() -> { query = ""; changed() }
            day.isNotEmpty() -> chooseDay("")
            else -> select(HistoryFilter.All)
        }
    }
    val calendarBody: @Composable () -> Unit = {
        HistoryCalendar(results.days, today, day, oldest, vm.hasMore, ::chooseDay)
    }
    AliStageDialog(
        visible = calendar,
        spacious = true,
        onDismissRequest = { calendar = false },
        title = { Text("观看日期") },
        text = { StageLazyColumn { item { calendarBody() } } },
        confirmButton = { BiliTextButton({ calendar = false }) { Text("关闭") } },
    )
    StageOverlay(deletion) { targets ->
        HistoryDeleteDialog(targets, { deletion = null }) {
            deletion = null
            finish()
            if (targets.isEmpty()) clear() else vm.delete(targets)
        }
    }
    StageOverlay(around) { entry ->
        HistoryNeighbors(entry, entries, vm, { around = null }) {
            around = null
            open(it.video, it.startMs)
        }
    }
    StageOverlay(bookmarks) { entry ->
        HistoryNotes(entry, { bookmarks = null }) { bookmarks = null; moment(it) }
    }
    val bottom = shellBottomClearance()
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = bottom)) {
        val wide = maxWidth >= 775.dp
        val spacious = maxWidth >= 905.dp
        val railWidth = (maxWidth * .285f).coerceIn(254.dp, 298.dp)
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 14.dp else 8.dp).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!wide) tabs(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (wide) tabs(Modifier.width(railWidth))
                BiliSearchField(query, { query = it; changed() }, null,
                    if (live) "搜索主播、直播标题或房间号" else if (wide) "搜索标题、UP 主、BV 号或笔记" else "搜索观看记录",
                    Modifier.weight(1f), accessibilityLabel = "搜索观看记录")
                if (!wide) AliStageIconButton(Icons.Filled.CalendarMonth, "观看日历", { calendar = true }, selected = day.isNotEmpty())
                BiliHeaderAction(if (editing) Icons.Filled.Close else Icons.Filled.Checklist, if (editing) "取消" else "多选",
                    { if (editing) finish() else editing = true }, enabled = !vm.mutating, showLabel = wide, tonal = editing)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wide) AliStagePanel(Modifier.width(railWidth).fillMaxHeight(), PaddingValues(8.dp)) {
                    StageLazyColumn(Modifier.fillMaxSize().smoothWheelScroll(rail, LocalWheelSpeed.current).testTag("history-sidebar"),
                        state = rail) {
                        item { Column(Modifier.padding(horizontal = 4.dp)) { calendarBody() } }
                        item { BiliHorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) }
                        item { HistoryFilterList(results.counts, filter, ::select) }
                        if (vm.hasMore && oldest != null) item {
                            Text("已加载至 $oldest", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (editing) {
                        val selected = shown.filter { it.key in picked }
                        HistorySelection(selected.size, shown.size, vm.mutating,
                            { picked = if (selected.size == shown.size) emptySet() else shown.mapTo(hashSetOf()) { it.key } },
                            { deletion = selected.map { it.video } }, { deletion = emptyList() })
                    } else if (!wide || day.isNotEmpty()) {
                        StageLazyRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (day.isNotEmpty()) item { LibraryChip(Icons.Filled.Close, historyLabel(day, today), { chooseDay("") }, selected = true) }
                            if (!wide) items(results.counts.keys.toList()) { option ->
                                BiliFilterChip(filter == option, { select(option) }, option.label)
                            }
                        }
                    }
                    BiliRefreshBox(vm.loading && !list.canScrollBackward && vm.items.isNotEmpty(), vm::reload,
                        Modifier.weight(1f), enabled = !editing && !vm.mutating && !vm.loading) {
                        HistoryTimeline(vm, shown, list, more, today, wide, spacious, restricted, editing, picked, ::next, ::reset, manage,
                            ::toggle, open, author, { around = it }, { bookmarks = it }, { deletion = listOf(it.video) })
                    }
                }
            }
        }
    }
}
