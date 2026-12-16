package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.DownloadNetwork
import app.ailiaili.core.data.DownloadTask
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.ioDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CacheRoute(
    onBack: () -> Unit,
    openQueue: Boolean = false,
    visible: Boolean,
    addDialog: @Composable (VideoItem?, () -> Unit, (Int) -> Unit) -> Unit,
    onPlaylist: (List<CacheEntry>) -> Unit,
    onPlay: (CacheEntry) -> Unit,
) {
    var entries by remember { mutableStateOf<List<CacheEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var deleting by remember { mutableStateOf(false) }
    val session by AppGraph.repo.session.collectAsState()
    val recent by AppGraph.playbackMemory.recent.collectAsState()
    var seed by remember(session.accountKey) { mutableStateOf<VideoItem?>(null) }
    var adding by remember(session.accountKey) { mutableStateOf(false) }
    var queued by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val settings by AppGraph.repo.settings.collectAsState()
    val tasks = AppGraph.downloads.tasks.collectAsState()
    val savedKeys by remember {
        derivedStateOf { tasks.value.filter { it.savedVideoPath != null }.map { it.request.key }.toSet() }
    }
    val network by AppGraph.downloads.network.collectAsState()
    val completed by AppGraph.downloads.completedRevision.collectAsState()
    val revision by AppGraph.playbackMemory.positionsRevision.collectAsState()
    val refresh = { reload++; Unit }
    if (visible) RegisterPageRefresh(refresh)
    LaunchedEffect(visible, reload, settings.downloadDir, completed, savedKeys) {
        if (!visible) return@LaunchedEffect
        loading = true
        error = null
        withContext(ioDispatcher) { runCatching { AppGraph.cache.list() } }
            .onSuccess { entries = it }
            .onFailure { error = "读取离线缓存失败，请重试" }
        loading = false
    }
    val videos = remember(entries, revision, session.accountKey) {
        entries.map { OfflineVideo(it, if (it.cid > 0) AppGraph.playbackMemory.mark(it.bvid, it.cid, session.accountKey) else null) }
    }
    val suggestions = recent.filter {
        it.accountKey == session.accountKey && it.episodeId == 0L && it.video.bvid.isNotBlank() && ContentFilter.allows(it.video)
    }
    var studio by rememberSaveable(session.accountKey) { mutableStateOf<Boolean?>(if (openQueue) false else null) }
    val browser = rememberSaveableStateHolder()
    fun queuedItems(count: Int) {
        studio = false
        adding = false
        queued++
        QuickActions.showToast(if (count == 0) "已在下载队列中" else "已加入 $count 项下载")
    }
    if (adding) addDialog(seed, { adding = false }, ::queuedItems)
    val noTasks by remember { derivedStateOf { tasks.value.isEmpty() } }
    LaunchedEffect(loading, noTasks, session.accountKey) {
        if (studio == null && !loading) studio = entries.isEmpty() && error == null && noTasks
    }
    if (studio == true) {
        key(session.accountKey) {
            OfflineStudio(session.accountKey, session.loggedIn, videos, suggestions, tasks, visible,
                { if (!noTasks) queued++; studio = false }, { seed = null; adding = true }, onPlaylist, ::queuedItems)
        }
        return
    }
    browser.SaveableStateProvider("offline") {
        OfflinePage(
            videos, tasks, network, openQueue, queued, loading, error, deleting, visible,
            onBack, refresh, { seed = it; adding = true }, onPlay, suggestions,
            onStudio = { studio = true }, onPlaylist = onPlaylist,
        ) { selected ->
            if (deleting) return@OfflinePage
            deleting = true
            scope.launch {
                val removed = withContext(ioDispatcher) {
                    selected.count { entry ->
                        ensureActive()
                        AppGraph.downloads.tasks.value.none { it.request.key == entry.key } &&
                            runCatching { AppGraph.cache.deleteEntry(entry) }.getOrDefault(false)
                    }
                }
                deleting = false
                refresh()
                QuickActions.showToast(if (removed == selected.size) "已删除 $removed 个离线视频"
                    else "已删除 $removed 个，${selected.size - removed} 个发生变化或无法删除")
            }
        }
    }
}

@Composable
internal fun OfflinePage(
    videos: List<OfflineVideo>, tasks: State<List<DownloadTask>>, network: DownloadNetwork,
    openQueue: Boolean, queued: Int, loading: Boolean, error: String?, deleting: Boolean, visible: Boolean,
    onBack: () -> Unit, refresh: () -> Unit, onAdd: (VideoItem?) -> Unit, onPlay: (CacheEntry) -> Unit,
    suggestions: List<ResumePlayback> = emptyList(),
    onStudio: () -> Unit = {},
    onPlaylist: (List<CacheEntry>) -> Unit = {},
    onDelete: (List<CacheEntry>) -> Unit,
) {
    val taskKeys by remember(tasks) { derivedStateOf { tasks.value.map { it.request.key }.toSet() } }
    val count = taskKeys.size
    var queueSelected by rememberSaveable { mutableStateOf(openQueue) }
    var collapsed by rememberSaveable { mutableStateOf(false) }
    var taskFilter by rememberSaveable { mutableStateOf(DownloadTaskFilter.All) }
    val queueList = rememberLazyListState()
    val grid = rememberLazyGridState()
    val browserState = rememberSaveableStateHolder()
    val saved = remember(videos) { videos.associate { it.entry.key to it.entry } }
    val bytes = remember(videos) { videos.sumOf { it.entry.storedBytes.coerceAtLeast(0) } }
    var handled by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(queued) {
        if (queued > handled) {
            handled = queued
            queueSelected = true
            collapsed = false
            taskFilter = DownloadTaskFilter.All
        }
    }
    LaunchedEffect(count) {
        if (count == 0) {
            queueSelected = false
            collapsed = false
            taskFilter = DownloadTaskFilter.All
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = shellBottomClearance())) {
        val width = maxWidth
        val wide = maxWidth >= 850.dp && maxHeight >= 440.dp
        val onlyTasks = count > 0 && videos.isEmpty() && !loading && error == null &&
            suggestions.none { "${it.video.bvid}/${it.video.cid}" !in taskKeys }
        val split = wide && count > 0 && !collapsed && !onlyTasks
        val queueOnly = onlyTasks || !wide && queueSelected && count > 0
        val side = (maxWidth * .38f).coerceIn(352.dp, 432.dp)
        Column(Modifier.fillMaxSize()) {
            AliStagePageHeader("离线", onBack = onBack, globalSearch = false,
                subtitle = if (videos.isEmpty()) null else ({
                    Text("${videos.size} 个视频 · ${formatBytes(bytes)}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                })) {
                BiliHeaderAction(Icons.Filled.PlaylistPlay, "随身片单", onStudio, showLabel = width >= 350.dp)
                if (wide && count > 0 && collapsed && !onlyTasks) BiliHeaderAction(Icons.Filled.Download, "下载任务 $count",
                    { collapsed = false }, showLabel = true)
                if (videos.isNotEmpty() || count > 0 || loading || error != null) {
                    BiliHeaderAction(Icons.Filled.Add, "新建下载", { onAdd(null) }, showLabel = width >= 490.dp)
                }
                AliStageIconButton(Icons.Filled.Refresh, "刷新缓存", refresh, enabled = !loading && !deleting)
            }
            AliStageBody(Modifier.weight(1f), maxWidth = if (onlyTasks) 760.dp else 1460.dp) {
                if (!wide && count > 0 && !onlyTasks) {
                    AliStageTabs(listOf("已缓存", "下载任务 · $count"), if (queueOnly) 1 else 0,
                        { queueSelected = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
                }
                Row(Modifier.fillMaxSize().padding(horizontal = if (wide) 12.dp else 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!queueOnly) Box(Modifier.weight(1f).fillMaxHeight().testTag("offline-library")) {
                        browserState.SaveableStateProvider("browser") {
                            OfflineBrowser(videos, taskKeys, grid, loading, error, deleting, visible,
                                refresh, onAdd, onPlay, onDelete, suggestions, onPlaylist)
                        }
                    }
                    if (queueOnly || split) {
                        Column(Modifier.width(if (split) side else width).fillMaxHeight().testTag("offline-queue")) {
                            if (split || onlyTasks) Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("下载任务 · $count", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                if (split) AliStageIconButton(Icons.Filled.ChevronRight, "收起下载任务", { collapsed = true })
                            }
                            DownloadTaskList(tasks.value, network, queueList, taskFilter, saved, onPlay,
                                onFilter = {
                                    taskFilter = it
                                    queueList.requestScrollToItem(0)
                                },
                                onOpenCache = { queueSelected = false },
                            )
                        }
                    }
                }
            }
        }
    }
}
