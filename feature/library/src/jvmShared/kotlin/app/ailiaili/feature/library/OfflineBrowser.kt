package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.formatDay
import app.ailiaili.core.model.qnLabel

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun OfflineBrowser(
    videos: List<OfflineVideo>, taskKeys: Set<String>, grid: LazyGridState, loading: Boolean,
    error: String?, deleting: Boolean, visible: Boolean, refresh: () -> Unit, onAdd: (VideoItem?) -> Unit,
    onPlay: (CacheEntry) -> Unit, onDelete: (List<CacheEntry>) -> Unit, suggestions: List<ResumePlayback>,
    onPlaylist: (List<CacheEntry>) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(OfflineFilter.All) }
    var order by rememberSaveable { mutableStateOf(OfflineOrder.Newest) }
    var editing by remember { mutableStateOf(false) }
    var picked by remember(query, filter) { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(emptyList<CacheEntry>()) }
    var sorting by remember { mutableStateOf(false) }
    val results = remember(videos, query, filter, order) { offlineResults(videos, query, filter, order) }
    val selectable = remember(results, taskKeys) { results.map { it.entry }.filterNot { it.key in taskKeys } }
    val selection = selectable.filter { it.key in picked }
    val total = remember(results) { results.sumOf { it.entry.storedBytes.coerceAtLeast(0) } }
    val remaining = remember(results) { results.sumOf { if (it.finished) 0L else it.remaining ?: 0L } }
    fun finish() {
        editing = false
        picked = emptySet()
    }
    fun reset() {
        query = ""
        filter = OfflineFilter.All
        grid.requestScrollToItem(0)
    }
    LaunchedEffect(videos.isEmpty(), loading) {
        if (videos.isEmpty() && !loading && error == null) {
            finish()
            reset()
        }
    }
    BackHandler(visible && (editing || query.isNotEmpty() || filter != OfflineFilter.All)) {
        if (editing) finish() else reset()
    }
    if (confirm.isNotEmpty()) {
        val subject = confirm.singleOrNull()?.let { "「${it.title.ifBlank { it.bvid }}」" } ?: "选中的 ${confirm.size} 个视频"
        AliStageDialog(
            onDismissRequest = { confirm = emptyList() },
            title = { Text("删除离线缓存？") },
            text = { Text("将删除${subject}及其本地字幕和弹幕，预计释放 ${formatBytes(confirm.totalBytes())}。观看记录会保留。") },
            dismissButton = { TextButton({ confirm = emptyList() }) { Text("取消") } },
            confirmButton = {
                TextButton({
                    onDelete(confirm)
                    confirm = emptyList()
                    finish()
                }, enabled = !deleting && confirm.none { it.key in taskKeys }) {
                    Text("确认删除", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomy = maxWidth >= 500.dp
        val columns = when {
            maxWidth >= 1260.dp -> 3
            maxWidth >= 812.dp -> 2
            else -> 1
        }
        Column(Modifier.fillMaxSize()) {
            if (videos.isNotEmpty()) {
                if (editing) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val all = selection.size == selectable.size && selectable.isNotEmpty()
                        LibraryChip(null, if (all) "取消全选" else "全选", {
                            picked = if (all) emptySet() else selectable.mapTo(hashSetOf()) { it.key }
                        }, enabled = selectable.isNotEmpty())
                        Column(Modifier.weight(1f)) {
                            Text("已选 ${selection.size} 项", style = MaterialTheme.typography.labelLarge)
                            Text(formatBytes(selection.totalBytes()), style = MaterialTheme.typography.bodySmall)
                        }
                        AliStageIconButton(Icons.Filled.PlayArrow, "离线播放所选", { onPlaylist(selection) },
                            enabled = selection.isNotEmpty())
                        LibraryChip(Icons.Filled.Delete, "删除", { confirm = selection },
                            enabled = selection.isNotEmpty() && !deleting, danger = true)
                        TextButton(::finish) { Text("完成") }
                    }
                    if (selectable.size < results.size) Text("下载任务关联的视频暂不参与清理",
                        Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
                } else {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BiliSearchField(query, { query = it; grid.requestScrollToItem(0) }, null, "搜索标题、分 P 或 BV 号",
                            Modifier.weight(1f), accessibilityLabel = "搜索离线缓存")
                        Box {
                            BiliHeaderAction(Icons.Filled.Sort, if (roomy) order.label else "排序", { sorting = true },
                                showLabel = roomy, tonal = false)
                            AliStageMenu(sorting, { sorting = false }) {
                                OfflineOrder.entries.forEach { option ->
                                    DropdownMenuItem(text = { Text(option.label) },
                                        trailingIcon = if (option != order) null else ({ Icon(Icons.Filled.Check, "当前排序") }),
                                        onClick = { order = option; sorting = false; grid.requestScrollToItem(0) })
                                }
                            }
                        }
                        BiliHeaderAction(Icons.Filled.Checklist, "管理缓存", { editing = true }, showLabel = roomy,
                            enabled = !deleting && selectable.isNotEmpty())
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(OfflineFilter.entries.size) { index ->
                                val option = OfflineFilter.entries[index]
                                BiliFilterChip(filter == option, {
                                    filter = option
                                    grid.requestScrollToItem(0)
                                }, { Text(option.label) })
                            }
                        }
                        if (roomy && results.isNotEmpty()) {
                            val summary = when {
                                filter == OfflineFilter.Watching && remaining > 0 && results.all { it.remaining != null } ->
                                    "${results.size} 项 · 剩余 ${formatClock(remaining)}"
                                filter == OfflineFilter.All && query.isBlank() ->
                                    "可续看 ${videos.count { it.watching }} 项"
                                else -> "${results.size} 项 · ${formatBytes(total)}"
                            }
                            Text(summary, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (results.isNotEmpty()) AliStageIconButton(Icons.Filled.PlayArrow, "按当前顺序离线播放",
                            { onPlaylist(results.map { it.entry }) })
                    }
                }
            }
            if (error != null && videos.isNotEmpty()) TextButton(refresh) { Text("刷新失败，点此重试") }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    !loading && error == null && videos.isEmpty() ->
                        OfflineStart(suggestions.filterNot { "${it.video.bvid}/${it.video.cid}" in taskKeys },
                            taskKeys.isNotEmpty(), onAdd)
                    !loading && error == null && results.isEmpty() ->
                        BiliEmptyState("没有匹配的离线视频", Modifier.fillMaxSize(), icon = Icons.Filled.Search,
                            action = { TextButton(::reset) { Text("显示全部视频") } })
                    else -> LoadBox(loading, error, results.isEmpty(), "还没有离线视频", refresh) {
                        LazyVerticalGrid(GridCells.Fixed(columns), state = grid,
                            modifier = Modifier.fillMaxSize().testTag("offline-videos")
                                .smoothWheelScroll(grid, LocalWheelSpeed.current), contentPadding = PaddingValues(bottom = 8.dp)) {
                            items(results, key = { it.entry.key }) { video ->
                                val entry = video.entry
                                val protected = entry.key in taskKeys
                                val selected = entry.key in picked && !protected
                                VideoListRow(
                                    title = entry.title.ifBlank { entry.bvid }, cover = entry.cover, videoActions = false,
                                    coverWidth = if (roomy && columns == 1) 136.dp else if (editing) 84.dp else 106.dp,
                                    badge = if (video.duration > 0) formatClock(video.duration) else qnLabel(entry.qn),
                                    coverProgress = video.fraction, panel = true,
                                    checked = if (editing && !protected) selected else null,
                                    onClick = {
                                        when {
                                            !editing -> onPlay(entry)
                                            protected -> QuickActions.showToast("请先处理关联的下载任务")
                                            selected -> picked = picked - entry.key
                                            else -> picked = picked + entry.key
                                        }
                                    },
                                    extraMenuItems = if (editing || protected) null else ({ close ->
                                        DropdownMenuItem(text = { Text("删除缓存") }, enabled = !deleting,
                                            onClick = { close(); confirm = listOf(entry) })
                                    }),
                                    meta = { OfflineMetadata(video, protected) },
                                    trailing = if (editing) null else ({
                                        AliStageIconButton(Icons.Filled.PlayArrow,
                                            if (video.watching) "继续播放" else "离线播放", { onPlay(entry) })
                                    }),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineMetadata(video: OfflineVideo, protected: Boolean) {
    val entry = video.entry
    val colors = MaterialTheme.colorScheme
    val state = when {
        video.finished -> "已看完"
        video.watching && video.remaining != null -> "还剩 ${formatClock(video.remaining)}"
        video.watching -> "看到 ${formatClock(video.position)}"
        entry.storedAtMs > 0 -> formatDay(entry.storedAtMs / 1000)
        else -> ""
    }
    val info = listOfNotNull(qnLabel(entry.qn), entry.storedBytes.takeIf { it > 0 }?.let(::formatBytes),
        if (protected) "任务中" else null)
    Text(info.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (state.isNotBlank()) Text(state, style = MaterialTheme.typography.labelMedium,
        color = if (video.watching) colors.primary else colors.onSurfaceVariant, maxLines = 1)
}

@Composable
private fun OfflineStart(recent: List<ResumePlayback>, pending: Boolean, onAdd: (VideoItem?) -> Unit) {
    if (recent.isEmpty()) {
        BiliEmptyState(if (pending) "下载完成后就能离线观看" else "还没有离线视频",
            Modifier.fillMaxSize(), icon = Icons.Filled.Download,
            message = if (pending) "可以在下载任务中查看进度或调整顺序。" else "粘贴视频链接或 BV 号，选择画质和分 P 后下载。",
            action = if (pending) null else ({ BiliPrimaryButton({ onAdd(null) }) { Text("新建下载") } }))
        return
    }
    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 740.dp).fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current),
            state = list, contentPadding = PaddingValues(bottom = 12.dp)) {
            if (!pending) item {
                AliStagePanel(Modifier.padding(8.dp).fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("准备离线观看", style = MaterialTheme.typography.titleMedium)
                            Text("用视频链接、BV 号或 av 号添加下载。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        BiliHeaderAction(Icons.Filled.Add, "新建下载", { onAdd(null) }, showLabel = true)
                    }
                }
            }
            item {
                Text("最近没看完", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium)
            }
            items(recent, key = { it.mediaKey }) { item ->
                VideoListRow(
                    title = item.video.title, cover = item.video.cover, coverWidth = 104.dp, panel = true,
                    videoActions = false, onClick = { onAdd(item.video) },
                    coverProgress = if (item.durationMs > 0) item.positionMs.toFloat() / item.durationMs else null,
                    badge = formatClock(item.durationMs),
                    meta = {
                        val remaining = formatClock((item.durationMs - item.positionMs).coerceAtLeast(0))
                        Text(listOf("还剩 $remaining", item.partLabel).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    trailing = { AliStageIconButton(Icons.Filled.Download, "选择下载画质", { onAdd(item.video) }) },
                )
            }
        }
    }
}
