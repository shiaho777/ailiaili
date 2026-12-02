package app.ailiaili.feature.library

import app.ailiaili.core.designsystem.withItemMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import app.ailiaili.core.designsystem.AliStageDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import app.ailiaili.core.designsystem.BiliFilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Person
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.rememberContentFilterEditor
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.smoothWheelScroll
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import app.ailiaili.core.designsystem.offerUndo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.VideoGrid
import app.ailiaili.core.designsystem.appViewModel
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatRelativeTime
import app.ailiaili.core.model.historyProgress
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import app.ailiaili.core.designsystem.BiliAssistChip
import app.ailiaili.core.designsystem.VideoListRow
import app.ailiaili.core.designsystem.CreateFavoriteFolderDialog
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.QuickActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.backhandler.BackHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.runtime.derivedStateOf

class ListViewModel(private val loader: suspend () -> Result<List<VideoItem>>) : ViewModel() {
    private var rows by mutableStateOf(emptyList<VideoItem>())
    private var pending by mutableStateOf(emptySet<String>())
    val items by derivedStateOf { rows.filterNot { it.stableKey in pending } }
    val removing get() = pending.isNotEmpty()
    var loading by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    private var loadJob: Job? = null
    var clearing by mutableStateOf(false)
        private set

    fun onEnter() {
        if (!loading) reload()
    }

    init { reload() }

    fun reload() {
        if (pending.isNotEmpty() || clearing) return
        loadJob?.cancel()
        loading = true
        error = null
        loadJob = viewModelScope.launch {
            val result = loader()
            if (!isActive) return@launch
            result.onSuccess { rows = it }.onFailure { error = it.message ?: "稍后再看加载失败" }
            loading = false
        }
    }

    fun delete(item: VideoItem, remote: suspend () -> Result<Unit>) {
        val key = item.stableKey
        if (clearing || key in pending) return
        loadJob?.cancel()
        loading = false
        pending = pending + key
        viewModelScope.launch {
            runCatching { remote().getOrThrow() }
                .onSuccess { rows = rows.filterNot { it.stableKey == key } }
                .onFailure { QuickActions.showToast(it.message ?: "移除失败") }
            pending = pending - key
        }
    }

    fun deleteAll(remote: suspend () -> Result<Unit>) {
        if (clearing || pending.isNotEmpty()) return
        loadJob?.cancel()
        loading = false
        clearing = true
        viewModelScope.launch {
            runCatching { remote().getOrThrow() }.onSuccess { rows = emptyList() }
                .onFailure { QuickActions.showToast(it.message ?: "清空失败") }
            clearing = false
        }
    }
}

@Composable
private fun BackTitle(
    title: String,
    onBack: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    AliStagePageHeader(title, onBack = onBack, actions = actions)
}

@Composable
private fun LibrarySignIn(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, onLogin: () -> Unit) {
    Scaffold(topBar = { BackTitle(title, onBack) }) { padding ->
        AliStageNotice(
            "登录后查看$title", subtitle, icon, modifier = Modifier.padding(padding),
            actionLabel = "登录哔哩哔哩", onAction = onLogin,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryRoute(onBack: () -> Unit, onVideo: (VideoItem) -> Unit, onAuthor: (VideoItem) -> Unit, onLogin: () -> Unit) {
    val manageFilters = rememberContentFilterEditor()
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn("历史", "登录后同步视频和直播的观看记录。", Icons.Filled.History, onBack, onLogin)
        return
    }
    var live by rememberSaveable(session.dedeUserId) { mutableStateOf(false) }
    var videoQuery by rememberSaveable(session.dedeUserId) { mutableStateOf("") }
    var liveQuery by rememberSaveable(session.dedeUserId) { mutableStateOf("") }
    val videoListState = rememberLazyListState()
    val liveListState = rememberLazyListState()
    val historyQuery = if (live) liveQuery else videoQuery
    val historyState = if (live) liveListState else videoListState
    val videoHistory = app.ailiaili.core.designsystem.accountViewModel(key = "history-video") { HistoryViewModel(false) }
    val liveHistory = app.ailiaili.core.designsystem.accountViewModel(key = "history-live") { HistoryViewModel(true) }
    val vm = if (live) liveHistory else videoHistory
    LaunchedEffect(vm) { vm.onEnter() }
    app.ailiaili.core.designsystem.RegisterPageRefresh(vm::reload)
    var editing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var confirmClear by remember { mutableStateOf(false) }
    fun drop(item: VideoItem) { vm.delete(listOf(item)) }
    if (confirmClear) {
        AliStageDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空观看历史") },
            text = { Text("会删除账号下的全部云端历史，而且不能撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    editing = false
                    picked = emptySet()
                    vm.clear(if (live) videoHistory else liveHistory)
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
    Scaffold(topBar = {
        BackTitle("历史", onBack) {
            AliStageIconButton(
                androidx.compose.material.icons.Icons.Filled.Refresh, "刷新", vm::reload, enabled = !vm.loading,
            )
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding)) {
            AliStageTabs(
                labels = listOf("视频", "直播"),
                selected = if (live) 1 else 0,
                onSelect = {
                    if (live != (it == 1)) {
                        live = it == 1
                        editing = false
                        picked = emptySet()
                    }
                },
                modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().padding(horizontal = 10.dp),
            )
            app.ailiaili.core.designsystem.BiliSearchField(
                value = historyQuery,
                onValueChange = {
                    if (live) liveQuery = it else videoQuery = it
                    picked = emptySet()
                    historyState.requestScrollToItem(0)
                },
                onSearch = null,
                placeholder = if (live) "搜索直播观看记录" else "搜索视频观看记录",
                accessibilityLabel = "搜索观看记录",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val filtered = app.ailiaili.core.designsystem.rememberFilteredVideos(vm.items)
            val shown = remember(filtered, historyQuery) {
                app.ailiaili.core.model.historySearch(filtered, historyQuery)
            }
            LaunchedEffect(historyState, shown.size, historyQuery, vm.hasMore) {
                snapshotFlow {
                    historyState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                }.collect { last ->
                    val total = historyState.layoutInfo.totalItemsCount
                    if (last >= 0 && last >= total - 4 && vm.error == null) vm.loadMore()
                }
            }
            LaunchedEffect(historyQuery, shown.isEmpty(), vm.hasMore, vm.loading, vm.error) {
                if (historyQuery.isNotBlank() && shown.isEmpty() && vm.hasMore && !vm.loading && vm.error == null) {
                    delay(300)
                    vm.loadMore()
                }
            }
            val dayGroups = remember(shown) {
                val today = java.time.LocalDate.now()
                app.ailiaili.core.model.historyDayGroups(
                    shown,
                    todayKey = today.toString(),
                    yesterdayKey = today.minusDays(1).toString(),
                )
            }
            EditBar(
                editing = editing,
                items = shown,
                picked = picked,
                onEdit = {
                    editing = !editing
                    if (!editing) picked = emptySet()
                },
                onSelect = { picked = it },
                onDelete = {
                    vm.delete(shown.filter { it.stableKey in picked })
                    picked = emptySet()
                },
                onClear = { confirmClear = true },
            )
            LoadBox(
                vm.loading || historyQuery.isNotBlank() && shown.isEmpty() && vm.hasMore && vm.error == null,
                vm.error.takeIf { shown.isEmpty() },
                vm.items.isEmpty() || historyQuery.isNotBlank() && shown.isEmpty(),
                when {
                    historyQuery.isNotBlank() -> "没有匹配的观看记录"
                    live -> "云端没有直播观看记录"
                    else -> "还没有云端历史"
                },
                { if (vm.hasMore) vm.loadMore() else vm.reload() },
            ) {
                if (shown.isEmpty()) {
                    FilteredEmptyState(manageFilters) {
                        if (vm.hasMore) BiliPaginationFooter(vm.loading, vm.error, vm::loadMore)
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize()
                            .smoothWheelScroll(historyState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                        state = historyState,
                    ) {
                    dayGroups.forEach { (day, groupItems) ->
                        stickyHeader(key = "day-$day") {
                            Text(
                                day,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            )
                        }
                        items(groupItems, key = { it.stableKey }) { item ->
                        val state = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (!editing && value == SwipeToDismissBoxValue.EndToStart) drop(item)
                                false
                            },
                        )
                        SwipeToDismissBox(
                            state = state,
                            modifier = Modifier.withItemMotion { animateItem() },
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = !editing,
                            backgroundContent = {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Text("删除", color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            },
                        ) {
                            val isPicked = item.stableKey in picked
                            val progress = item.historyProgress()
                            VideoListRow(
                                title = item.title,
                                cover = item.cover,
                                author = item.author,
                                ownerMid = item.ownerMid,
                                aid = if (item.isLive) 0 else item.aid,
                                badge = item.durationText,
                                coverProgress = progress?.fraction,
                                checked = if (editing) isPicked else null,
                                coverWidth = 104.dp,
                                panel = true,
                                modifier = Modifier.background(MaterialTheme.colorScheme.background),
                                onClick = {
                                    if (editing) {
                                        picked = if (isPicked) picked - item.stableKey else picked + item.stableKey
                                    } else {
                                        onVideo(item)
                                    }
                                },
                                onLongClick = if (editing) null else {
                                    {
                                        editing = true
                                        picked = picked + item.stableKey
                                    }
                                },
                                meta = {
                                    val time = formatRelativeTime(item.pubdate)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        if (item.author.isNotBlank()) {
                                            MetaRow(listOf(MetaSpec(Icons.Filled.Person, item.author, MetricTone.Neutral)))
                                        }
                                        if (time.isNotBlank()) {
                                            MetaRow(listOf(MetaSpec(Icons.Filled.Schedule, time, MetricTone.Neutral)))
                                        }
                                    }
                                    progress?.let {
                                        Text(it.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                            )
                        }
                        }
                    }
                    if (vm.error != null) {
                        item { TextButton(onClick = { if (vm.hasMore) vm.loadMore() else vm.reload() }) {
                            Text(vm.error.orEmpty() + " · 重试")
                        } }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesRoute(onBack: () -> Unit, onLogin: () -> Unit, onOpen: (FavFolder) -> Unit) {
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn("收藏", "登录后查看收藏夹和账号里的收藏视频。", Icons.Filled.Folder, onBack, onLogin)
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<FavFolder?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    app.ailiaili.core.designsystem.RegisterPageRefresh { attempt++ }
    if (creating) {
        CreateFavoriteFolderDialog(onDismiss = { creating = false }) {
            creating = false
            attempt++
        }
    }
    deleting?.let { folder ->
        AliStageDialog(
            onDismissRequest = { if (!deleteBusy) deleting = null },
            title = { Text("删除收藏夹") },
            text = { Text("删除「${folder.title}」及其收藏记录？此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    deleteBusy = true
                    scope.launch {
                        AppGraph.repo.deleteFavFolder(folder.id).onSuccess {
                            deleting = null
                            attempt++
                        }.onFailure { QuickActions.showToast(it.message ?: "删除收藏夹失败") }
                        deleteBusy = false
                    }
                }, enabled = !deleteBusy) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }, enabled = !deleteBusy) { Text("取消") } },
        )
    }
    LaunchedEffect(attempt) {
        loading = true
        error = null
        AppGraph.repo.favFolders().onSuccess { folders = it; loading = false }.onFailure { error = it.message; loading = false }
    }
    Scaffold(topBar = {
        BackTitle("收藏", onBack) {
            AliStageIconButton(Icons.Filled.Add, "新建收藏夹", { creating = true })
            AliStageIconButton(Icons.Filled.Refresh, "刷新", { attempt++ }, enabled = !loading)
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding), maxWidth = 840.dp) {
            val matches = remember(folders, query) { folders.filter { it.title.ifBlank { "收藏夹" }.contains(query.trim(), ignoreCase = true) } }
            BiliSearchField(
                value = query, onValueChange = { query = it }, onSearch = null,
                placeholder = "查找收藏夹", accessibilityLabel = "查找收藏夹",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            )
            LoadBox(loading, error, folders.isEmpty(), "没有收藏夹", { attempt++ }) {
                if (matches.isEmpty()) {
                    AliStageNotice(
                        "没有匹配的收藏夹", null, Icons.Filled.Folder,
                        actionLabel = "清除搜索", onAction = { query = "" },
                    )
                    return@LoadBox
                }
                val foldersState = androidx.compose.foundation.lazy.rememberLazyListState()
                LazyColumn(
                    state = foldersState,
                    modifier = Modifier.smoothWheelScroll(foldersState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                ) {
                    items(matches, key = { it.id }) { folder ->
                        VideoListRow(
                            title = folder.title.ifBlank { "收藏夹" },
                            cover = folder.cover,
                            onClick = { onOpen(folder) },
                            modifier = Modifier.withItemMotion { animateItem() },
                            coverWidth = 104.dp,
                            coverPlaceholder = false,
                            videoActions = false,
                            panel = true,
                            extraMenuItems = if (folder.isDefault) null else { close ->
                                DropdownMenuItem(
                                    text = { Text("删除收藏夹") },
                                    onClick = { close(); deleting = folder },
                                )
                            },
                            leading = if (folder.cover.isBlank()) {
                                {
                                    Box(
                                        Modifier
                                            .size(44.dp)
                                            .clip(MaterialTheme.shapes.medium)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            meta = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BiliBadge(
                                        text = "${folder.count} 个视频",
                                        tone = BiliBadgeTone.Neutral,
                                        style = BiliBadgeStyle.Soft,
                                    )
                                    if (folder.privateFolder) {
                                        BiliBadge(
                                            text = "私密",
                                            tone = BiliBadgeTone.Warning,
                                            style = BiliBadgeStyle.Soft,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FavVideosRoute(
    mediaId: Long,
    title: String,
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit = {},
) {
    val manageFilters = rememberContentFilterEditor()
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn(title, "登录后查看这个收藏夹。", Icons.Filled.Folder, onBack, onLogin)
        return
    }
    val vm = app.ailiaili.core.designsystem.accountViewModel(key = "fav-$mediaId") { FavoriteVideosViewModel(mediaId) }
    val settings by AppGraph.repo.settings.collectAsState()
    app.ailiaili.core.designsystem.RegisterPageRefresh { vm.load() }
    val matchesQuery = vm.query.trim() == vm.appliedQuery
    var editing by remember(vm) { mutableStateOf(false) }
    var picked by remember(vm, vm.page, vm.query) { mutableStateOf(setOf<String>()) }
    var queueJob by remember(vm) { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    Scaffold(topBar = {
        BackTitle(title, onBack) {
            if (!editing) {
                AliStageIconButton(
                    if (settings.favoriteGrid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                    if (settings.favoriteGrid) "切换列表" else "切换封面",
                    { AppGraph.repo.updateSettings { it.copy(favoriteGrid = !it.favoriteGrid) } },
                )
            }
            if (queueJob?.isActive == true) {
                AliStageIconButton(Icons.Filled.Close, "取消准备播放", { queueJob?.cancel(); queueJob = null })
            } else if (matchesQuery && vm.items.isNotEmpty() && !editing && !vm.loading) {
                AliStageIconButton(
                    Icons.Filled.PlayArrow, if (vm.query.isBlank()) "播放全部" else "播放搜索结果",
                    {
                        queueJob = scope.launch {
                            QuickActions.showToast("正在准备播放队列…")
                            vm.playableQueue().onSuccess { videos ->
                                if (videos.isNotEmpty()) onPlayAll(videos)
                                else QuickActions.showToast("没有可播放的视频")
                            }.onFailure { QuickActions.showToast(it.message ?: "播放队列加载失败") }
                            queueJob = null
                        }
                    },
                )
            }
            AliStageIconButton(
                androidx.compose.material.icons.Icons.Filled.Refresh, "刷新", { vm.load() }, enabled = !vm.loading && !vm.mutating,
            )
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding)) {
            BiliSearchField(
                value = vm.query,
                onValueChange = {
                    queueJob?.cancel()
                    queueJob = null
                    vm.search(it)
                },
                onSearch = { vm.load(1) },
                placeholder = "搜索整个收藏夹",
                accessibilityLabel = "搜索整个收藏夹",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val shown = app.ailiaili.core.designsystem.rememberFilteredVideos(if (matchesQuery) vm.items else emptyList())
            EditBar(
                editing = editing,
                items = shown,
                picked = picked,
                canDelete = matchesQuery && !vm.mutating && !vm.loading,
                onEdit = {
                    queueJob?.cancel()
                    queueJob = null
                    editing = !editing
                    if (!editing) picked = emptySet()
                },
                onSelect = { picked = it },
                onDelete = {
                    val aids = shown.filter { it.stableKey in picked }.map { it.aid }
                    vm.remove(aids) { picked = emptySet() }
                },
            )
            if (matchesQuery && vm.items.isNotEmpty() && vm.error != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("第 ${vm.requestedPage} 页加载失败", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.load(vm.requestedPage) }) { Text("重试") }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                key(vm.page, vm.appliedQuery) {
                    LoadBox(
                        vm.loading, vm.error, vm.items.isEmpty() || !matchesQuery,
                        if (vm.query.isBlank()) "这个收藏夹是空的" else "没有匹配的视频",
                        { vm.load(vm.requestedPage) },
                    ) {
                        if (shown.isEmpty()) {
                            FilteredEmptyState(manageFilters)
                        } else if (editing) {
                            val favEditState = androidx.compose.foundation.lazy.rememberLazyListState()
                            LazyColumn(
                                state = favEditState,
                                modifier = Modifier.smoothWheelScroll(favEditState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                items(shown, key = { it.stableKey }) { item ->
                                    val toggle = {
                                        picked = if (item.stableKey in picked) picked - item.stableKey else picked + item.stableKey
                                    }
                                    VideoListRow(
                                        title = item.title,
                                        cover = item.cover,
                                        author = item.author,
                                        ownerMid = item.ownerMid,
                                        aid = item.aid,
                                        extraMenuItems = { close ->
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = { Text("移出收藏") },
                                                onClick = {
                                                    close()
                                                    vm.remove(listOf(item.aid)) { picked = picked - item.stableKey }
                                                },
                                            )
                                        },
                                        onClick = toggle,
                                        modifier = Modifier.withItemMotion { animateItem() },
                                        badge = item.durationText,
                                        checked = item.stableKey in picked,
                                        coverWidth = 104.dp,
                                        panel = true,
                                        meta = {
                                            MetaRow(
                                                items = listOfNotNull(
                                                    item.author.takeIf { it.isNotBlank() }?.let {
                                                        MetaSpec(Icons.Filled.Person, it, MetricTone.Neutral)
                                                    },
                                                ),
                                                maxItems = 1,
                                            )
                                        },
                                    )
                                }
                            }
                        } else if (settings.favoriteGrid) {
                            VideoGrid(shown, onVideo, onAuthor)
                        } else {
                            val list = rememberLazyListState()
                            LazyColumn(
                                state = list,
                                modifier = Modifier.smoothWheelScroll(list, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                            ) {
                                items(shown, key = { it.stableKey }) { item ->
                                    VideoListRow(
                                        title = item.title,
                                        cover = item.cover,
                                        author = item.author,
                                        ownerMid = item.ownerMid,
                                        aid = item.aid,
                                        badge = item.durationText,
                                        panel = true,
                                        onClick = { onVideo(item) },
                                        meta = {
                                            Text(item.author, style = MaterialTheme.typography.bodySmall)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (matchesQuery && (vm.page > 1 || vm.hasMore || vm.totalPages > 1)) {
                FavoritePageNavigation(vm.page, vm.totalPages, vm.hasMore, !vm.loading && !vm.mutating) { vm.load(it) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun WatchLaterRoute(
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit = {},
    visible: Boolean = true,
) {
    val manageFilters = rememberContentFilterEditor()
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn("稍后再看", "登录后继续观看你保存的视频。", Icons.Filled.Schedule, onBack, onLogin)
        return
    }
    val vm = app.ailiaili.core.designsystem.accountViewModel(key = "later") { ListViewModel { AppGraph.repo.watchLater() } }
    LaunchedEffect(vm, visible) { if (visible) vm.onEnter() }
    app.ailiaili.core.designsystem.RegisterPageRefresh(vm::reload)
    var editing by remember(vm) { mutableStateOf(false) }
    var picked by remember(vm) { mutableStateOf(emptySet<String>()) }
    var confirmClear by remember(vm) { mutableStateOf(false) }
    var searching by rememberSaveable(session.accountKey) { mutableStateOf(false) }
    var query by rememberSaveable(session.accountKey) { mutableStateOf("") }
    val owner = session.accountKey
    val feedback = remember(vm) { SnackbarHostState() }
    var staged by remember(vm) { mutableStateOf<VideoItem?>(null) }
    var restoreScroll by remember(vm) { mutableStateOf<(() -> Unit)?>(null) }
    val remaining = remember(vm.items, staged) {
        val hidden = staged?.stableKey
        if (hidden == null) vm.items else vm.items.filterNot { it.stableKey == hidden }
    }
    val available = app.ailiaili.core.designsystem.rememberFilteredVideos(remaining)
    val unfilteredList = key(owner) { rememberLazyListState() }
    val keyword = query.trim()
    val list = if (keyword.isEmpty()) unfilteredList else key(owner, keyword) { rememberLazyListState() }
    val shown = remember(available, keyword) {
        if (keyword.isEmpty()) available else available.filter {
            it.title.contains(keyword, true) || it.author.contains(keyword, true) || it.bvid.contains(keyword, true)
        }
    }
    fun closeSearch() {
        query = ""
        searching = false
    }
    fun finishEditing() {
        editing = false
        picked = emptySet()
    }
    fun back() {
        when {
            editing -> finishEditing()
            searching -> closeSearch()
            else -> onBack()
        }
    }
    fun delete(item: VideoItem) {
        if (AppGraph.repo.session.value.accountKey != owner) return
        vm.delete(item) {
            if (AppGraph.repo.session.value.accountKey != owner) Result.failure(IllegalStateException("账号已切换"))
            else if (item.aid > 0) AppGraph.repo.removeWatchLater(item.aid)
            else Result.failure(IllegalStateException("这条内容不能移出"))
        }
    }
    fun commitRemoval() {
        val item = staged ?: return
        staged = null
        restoreScroll = null
        delete(item)
    }
    fun remove(item: VideoItem) {
        if (vm.clearing) return
        if (item.aid <= 0) {
            QuickActions.showToast("这条内容不能移出")
            return
        }
        commitRemoval()
        val index = list.firstVisibleItemIndex
        val offset = list.firstVisibleItemScrollOffset
        if (shown.getOrNull(index)?.stableKey == item.stableKey) {
            val nextKey = shown.getOrNull(index + 1)?.stableKey
            restoreScroll = {
                val top = list.layoutInfo.visibleItemsInfo.firstOrNull()?.key
                if (top == null || top == nextKey || top == item.stableKey) list.requestScrollToItem(index, offset)
            }
        }
        staged = item
    }
    DisposableEffect(vm, visible) {
        onDispose { commitRemoval() }
    }
    LaunchedEffect(vm, staged) {
        val item = staged ?: return@LaunchedEffect
        val undo = feedback.offerUndo("已移出稍后再看")
        if (staged != item) return@LaunchedEffect
        if (undo) {
            staged = null
            restoreScroll?.invoke()
            restoreScroll = null
        } else commitRemoval()
    }
    BackHandler(enabled = visible && (editing || searching), onBack = ::back)
    if (confirmClear) {
        AliStageDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空稍后再看") },
            text = { Text("将从账号中移除所有稍后再看视频，此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    finishEditing()
                    vm.deleteAll { AppGraph.repo.clearWatchLater() }
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
    Scaffold(snackbarHost = { SnackbarHost(feedback) }, topBar = {
        BackTitle("稍后再看", ::back) {
            if (!editing && (available.isNotEmpty() || searching)) {
                AliStageIconButton(Icons.Filled.Search, if (searching) "收起搜索" else "搜索稍后再看",
                    { if (searching) closeSearch() else searching = true }, selected = searching)
            }
            AliStageIconButton(Icons.Filled.Refresh, "刷新", vm::reload, enabled = !vm.loading && !vm.clearing && !vm.removing)
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding)) {
            if (searching) BiliSearchField(
                value = query, onValueChange = { query = it }, onSearch = null,
                placeholder = "搜索标题、UP 主或 BV 号", accessibilityLabel = "搜索稍后再看",
                autoFocus = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (editing || shown.isNotEmpty()) EditBar(
                editing = editing, items = shown, picked = picked,
                onEdit = { if (editing) finishEditing() else editing = true },
                onSelect = { picked = it },
                onDelete = {
                    val selected = shown.filter { it.stableKey in picked }
                    if (selected.size == 1) remove(selected.single()) else selected.forEach(::delete)
                    picked = emptySet()
                },
                onClear = if (keyword.isEmpty() && !ContentFilter.active && !vm.removing && !vm.clearing && staged == null) {
                    { confirmClear = true }
                } else null,
                play = {
                    BiliAssistChip(
                        label = if (keyword.isEmpty()) "播放全部" else "播放搜索结果",
                        onClick = { onPlayAll(shown) },
                        leadingIcon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp)) },
                    )
                },
            )
            if (vm.error != null && vm.items.isNotEmpty()) {
                TextButton(onClick = vm::reload) { Text("刷新失败，点此重试") }
            }
            LoadBox(vm.loading || vm.clearing || (vm.removing && vm.items.isEmpty()), vm.error,
                remaining.isEmpty(), "稍后再看是空的", vm::reload) {
                when {
                    available.isEmpty() -> FilteredEmptyState(manageFilters)
                    shown.isEmpty() -> BiliEmptyState("没有匹配的视频", modifier = Modifier.fillMaxSize(),
                        action = { TextButton(onClick = { query = "" }) { Text("清除搜索") } })
                    else -> {
                        LazyColumn(state = list, modifier = Modifier.fillMaxSize()
                            .smoothWheelScroll(list, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                            contentPadding = PaddingValues(vertical = 4.dp)) {
                            items(shown, key = { it.stableKey }) { item ->
                                val toggle = {
                                    picked = if (item.stableKey in picked) picked - item.stableKey else picked + item.stableKey
                                }
                                val progress = item.historyProgress()?.takeIf { item.historyProgressSec != 0 }
                                VideoListRow(
                                    title = item.title, cover = item.cover, author = item.author, ownerMid = item.ownerMid,
                                    badge = item.durationText, checked = if (editing) item.stableKey in picked else null,
                                    coverWidth = 100.dp, coverProgress = progress?.fraction,
                                    onClick = { if (editing) toggle() else onVideo(item) },
                                    onLongClick = {
                                        editing = true
                                        toggle()
                                    },
                                    extraMenuItems = { close ->
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("移出稍后再看") },
                                            onClick = {
                                                close()
                                                remove(item)
                                            },
                                        )
                                    },
                                    modifier = Modifier.withItemMotion { animateItem() },
                                    meta = {
                                        val metadata = listOfNotNull(item.author.takeIf(String::isNotBlank), progress?.label)
                                        if (metadata.isNotEmpty()) Text(metadata.joinToString(" · "),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    },
                                    trailing = if (editing) null else {
                                        { AliStageIconButton(Icons.Filled.Close, "移出稍后再看：${item.title}", { remove(item) }) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBar(
    editing: Boolean,
    items: List<VideoItem>,
    picked: Set<String>,
    canDelete: Boolean = true,
    onEdit: () -> Unit,
    onSelect: (Set<String>) -> Unit,
    onDelete: () -> Unit,
    onClear: (() -> Unit)? = null,
    play: (@Composable () -> Unit)? = null,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (!editing) play?.invoke()
        BiliFilterChip(
            selected = editing,
            onClick = onEdit,
            label = { Text(if (editing) "完成" else "编辑") },
            leadingIcon = {
                Icon(
                    if (editing) Icons.Filled.Check else Icons.Filled.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        if (editing) {
            val visibleKeys = remember(items) { items.mapTo(mutableSetOf()) { it.stableKey } }
            val selectionCount = picked.count { it in visibleKeys }
            val allSelected = visibleKeys.isNotEmpty() && selectionCount == visibleKeys.size
            if (visibleKeys.isNotEmpty()) {
                BiliAssistChip(
                    label = if (allSelected) "取消全选" else "全选",
                    onClick = { onSelect(if (allSelected) emptySet() else visibleKeys) },
                    leadingIcon = { Icon(Icons.Filled.DoneAll, null, Modifier.size(18.dp)) },
                )
            }
            if (onClear != null) {
                BiliAssistChip(
                    label = "清空",
                    onClick = onClear,
                    leadingIcon = {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
            }
            Text(
                "已选 $selectionCount",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            FilledTonalButton(
                onClick = onDelete,
                enabled = canDelete && selectionCount > 0,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("删除所选", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun FilteredEmptyState(manageFilters: () -> Unit, footer: (@Composable () -> Unit)? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BiliEmptyState(
            title = "没有符合筛选条件的内容",
            message = ContentFilter.summary(),
            icon = Icons.Filled.FilterList,
            action = {
                TextButton(onClick = manageFilters) { Text("调整内容筛选") }
                footer?.invoke()
            },
        )
    }
}
