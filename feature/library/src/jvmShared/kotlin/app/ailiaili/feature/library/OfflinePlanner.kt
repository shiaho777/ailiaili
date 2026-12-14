package app.ailiaili.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.OfflinePlan
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import kotlin.math.abs

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun OfflinePlanner(
    plan: OfflinePlan, selected: List<PlanVideo>, sources: List<List<PlanVideo>>, taskCount: Int,
    visible: Boolean, saving: Boolean, autoplay: Boolean, loading: Boolean, message: String?, loaded: Boolean,
    onLater: () -> Unit, save: (OfflinePlan) -> Unit, onResolve: (VideoItem) -> Unit,
    onLibrary: () -> Unit, onAdd: () -> Unit, onImport: () -> Unit, onDownload: () -> Unit,
    onPlay: (List<CacheEntry>) -> Unit, importCount: Int = 0, signedIn: Boolean = true,
) {
    var source by rememberSaveable { mutableIntStateOf(if (sources[0].isEmpty()) 1 else 0) }
    var query by rememberSaveable { mutableStateOf("") }
    var review by rememberSaveable { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    var undo by remember(importCount) { mutableStateOf<OfflinePlan?>(null) }
    val items = sources[source].filter {
        it.video.title.contains(query.trim(), true) || it.video.bvid.contains(query.trim(), true)
    }
    val keys = selected.mapTo(hashSetOf()) { it.key }
    val remaining = plan.minutes * 60 - selected.sumOf { it.seconds }
    val unknown = selected.any { it.seconds == 0 }
    val list = rememberLazyListState()
    val queue = rememberLazyListState()
    val available = selected.mapNotNull { it.file }
    val missing = selected.count { it.missing && it.video.cid > 0 }
    val inset = shellBottomClearance()
    BackHandler(visible) {
        when {
            review -> review = false
            query.isNotEmpty() -> query = ""
            else -> onLibrary()
        }
    }
    fun change(next: OfflinePlan, reversible: Boolean = false) {
        if (saving || next == plan) return
        undo = if (reversible) plan else null
        save(next)
    }
    if (custom) {
        var text by remember { mutableStateOf(plan.minutes.toString()) }
        val target = text.toIntOrNull()?.takeIf { it in 1..360 }
        AliStageDialog(
            onDismissRequest = { custom = false }, title = { Text("可用时间") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(text, { if (it.length <= 3 && it.all(Char::isDigit)) text = it },
                        label = { Text("分钟 · 1 至 360") }, singleLine = true, isError = target == null)
                    TripPresets(target, { text = it.toString() }, Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton({ custom = false }) { Text("取消") } },
            confirmButton = { TextButton({
                target?.let { change(plan.copy(minutes = it)) }
                custom = false
            }, enabled = target != null) { Text("确定") } },
        )
    }
    LaunchedEffect(importCount) {
        if (importCount > 0) review = true
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = inset)) {
            val wide = maxWidth >= 785.dp
            LaunchedEffect(wide) { if (wide) review = false }
            val compact = maxHeight < 540.dp
            val side = (maxWidth * .40f).coerceIn(340.dp, 440.dp)
            val label = maxWidth >= 510.dp
            Column(Modifier.fillMaxSize()) {
                AliStagePageHeader("离线", globalSearch = false) {
                    BiliHeaderAction(Icons.Filled.FolderOpen, if (taskCount > 0) "下载任务 $taskCount" else "已缓存",
                        onLibrary, showLabel = true, tonal = false)
                    BiliHeaderAction(Icons.Filled.Add, "新建下载", onAdd, showLabel = label)
                }
                AliStageBody(Modifier.weight(1f), maxWidth = 1380.dp) {
                    Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 16.dp else 10.dp)
                        .padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TripTimeControls(plan.minutes, remaining, unknown, compact, { change(plan.copy(minutes = it)) }, { custom = true })
                        if (undo == null && selected.isEmpty() && sources.all { it.isEmpty() } && !loading && !loaded && message == null) {
                            EmptyTrip(onImport, { source = 2; onLater() }, onAdd)
                            return@Column
                        }
                        if (!wide) AliStageTabs(listOf("选片", "片单 · ${selected.size}"), if (review) 1 else 0,
                            { review = it == 1 }, Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (wide || !review) Column(Modifier.weight(1f).fillMaxHeight().testTag("trip-sources"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        items(3) { index ->
                                            BiliFilterChip(source == index, {
                                                source = index
                                                query = ""
                                                list.requestScrollToItem(0)
                                                if (index == 2 && !loaded) onLater()
                                            }, { Text(listOf("已缓存", "最近在看", "稍后再看")[index]) })
                                        }
                                    }
                                    AliStageIconButton(Icons.Filled.PlaylistAdd, "批量粘贴链接", onImport, enabled = !saving)
                                }
                                if (sources[source].isNotEmpty()) {
                                    BiliSearchField(query, { query = it; list.requestScrollToItem(0) }, null, "搜索标题或 BV 号",
                                        Modifier.fillMaxWidth(), accessibilityLabel = "搜索片源")
                                }
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    when {
                                        source == 2 && loading -> BiliLoadingState(Modifier.align(Alignment.Center), label = "正在读取稍后再看")
                                        items.isEmpty() -> {
                                            val reason = when {
                                                query.isNotEmpty() -> "没有匹配的视频"
                                                source == 2 -> message ?: if (loaded) "稍后再看是空的" else "从稍后再看选片"
                                                source == 0 -> "还没有已缓存的视频"
                                                else -> "还没有续看记录"
                                            }
                                            Column(Modifier.align(Alignment.Center).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(reason, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                                                if (source == 2 && signedIn && query.isEmpty())
                                                    TextButton(onLater) { Text("重新读取") }
                                                else if (query.isNotEmpty()) TextButton({ query = "" }) { Text("清除搜索") }
                                                else LibraryChip(Icons.Filled.PlaylistAdd, "批量粘贴链接", onImport)
                                            }
                                        }
                                        else -> LazyColumn(Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current)
                                            .testTag("trip-candidates"), state = list) {
                                            items(items, key = { it.key }) { row ->
                                                val picked = row.key in keys
                                                val toggle = {
                                                    if (!saving) {
                                                        when {
                                                            picked -> change(plan.copy(items = plan.items.filterNot { it.partKey == row.key }))
                                                            row.video.cid <= 0 && row.file == null -> onResolve(row.video)
                                                            else -> change(plan.copy(items = plan.items + row.video))
                                                        }
                                                    }
                                                }
                                                VideoListRow(
                                                    title = row.video.title, cover = row.video.cover, coverWidth = if (wide) 106.dp else 82.dp,
                                                    panel = true, selected = picked, videoActions = false, onClick = toggle,
                                                    badge = if (row.duration > 0) formatClock(row.duration) else "",
                                                    coverProgress = if (row.duration > 0 && row.position > 0) row.position.toFloat() / row.duration else null,
                                                    meta = {
                                                        val timing = when {
                                                            row.finished -> "已看完"
                                                            row.seconds == 0 -> "时长未知"
                                                            else -> "需 ${formatClock(row.seconds * 1000L)}"
                                                        }
                                                        Text("$timing · ${row.status}", style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    },
                                                    trailing = { AliStageIconButton(if (picked) Icons.Filled.Check else Icons.Filled.Add,
                                                        if (picked) "从片单移出" else "加入片单", toggle, selected = picked, enabled = !saving) },
                                                )
                                            }
                                        }
                                    }
                                }
                                if (items.isNotEmpty()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LibraryChip(Icons.Filled.AutoAwesome, "按剩余时间补齐", {
                                        val more = fillOfflinePlan(selected, items.filter { it.video.cid > 0 || it.file != null }, plan.minutes)
                                        if (more.isEmpty()) QuickActions.showToast("当前结果中没有时长合适的视频")
                                        else {
                                            change(plan.copy(items = plan.items + more), reversible = true)
                                            if (!wide) review = true
                                        }
                                    }, enabled = !saving && !unknown && remaining > 0)
                                    if (!wide) TextButton({ review = true }) { Text("查看片单 (${selected.size})") }
                                    else if (source == 2) TextButton(onLater) { Text("刷新") }
                                }
                            }
                            if (wide || review) AliStagePanel(
                                (if (wide) Modifier.width(side) else Modifier.weight(1f)).fillMaxHeight().testTag("trip-picks"),
                                PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("播放顺序 · ${selected.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    undo?.let { previous -> TextButton({ change(previous) }, enabled = !saving) { Text("撤销") } }
                                    if (selected.isNotEmpty()) TextButton({ change(plan.copy(items = emptyList()), true) },
                                        enabled = !saving) { Text("清空") }
                                }
                                if (selected.isEmpty()) {
                                    Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                                        Icon(Icons.Filled.PlaylistPlay, null, Modifier.size(38.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text("先挑最想看的", style = MaterialTheme.typography.titleMedium)
                                        Text("按剩余时间补齐，手选顺序会保留。", style = MaterialTheme.typography.bodySmall)
                                        if (!wide) TextButton({ review = false }) { Text("去选片") }
                                    }
                                } else {
                                    TripTimeline(selected, remaining)
                                    LazyColumn(Modifier.weight(1f).fillMaxWidth().smoothWheelScroll(queue, LocalWheelSpeed.current)
                                        .testTag("trip-order"), state = queue) {
                                        itemsIndexed(selected, key = { _, v -> v.key }) { index, item ->
                                            Row(Modifier.animateItem().fillMaxWidth().padding(vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center) {
                                                    Text((index + 1).toString(), style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                }
                                                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                                    Text(item.video.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    val time = if (item.seconds > 0) formatClock(item.seconds * 1000L) else "时长未知"
                                                    Text("$time · ${item.status}", style = MaterialTheme.typography.bodySmall,
                                                        color = if (item.file == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                                                }
                                                if (index > 0) AliStageIconButton(Icons.Filled.ArrowUpward, "上移第 ${index+1} 条", {
                                                    val next = plan.items.toMutableList()
                                                    next.add(index - 1, next.removeAt(index))
                                                    change(plan.copy(items = next))
                                                }, enabled = !saving)
                                                AliStageIconButton(Icons.Filled.Close, "移出第 ${index+1} 条", {
                                                    change(plan.copy(items = plan.items.filterNot { it.partKey == item.key }), true)
                                                }, enabled = !saving)
                                            }
                                        }
                                    }
                                    Text(if (!autoplay) "自动连播已关闭，可在播放器中手动切换" else "${available.size} / ${selected.size} 已就绪 · 仅播放本地文件",
                                        Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        if (available.isNotEmpty()) LibraryChip(Icons.Filled.PlayArrow,
                                            if (available.size == selected.size) "离线播放" else "播放已就绪", { onPlay(available) }, selected = true)
                                        if (missing > 0) LibraryChip(Icons.Filled.Download, "下载 $missing 项", onDownload, enabled = !saving)
                                        if (missing == 0 && available.size < selected.size)
                                            LibraryChip(Icons.Filled.Downloading, "查看任务", onLibrary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripTimeControls(
    minutes: Int, remaining: Int, unknown: Boolean, compact: Boolean, choose: (Int) -> Unit, customize: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val over = remaining < 0
    val full = remaining == 0 && !unknown
    val time = when {
        over -> "超出 ${formatClock(abs(remaining) * 1000L)}"
        unknown -> "含未知时长"
        full -> "刚好排满"
        else -> "还可选 ${formatClock(remaining * 1000L)}"
    }
    val accent = if (over) colors.error else colors.primary
    val progress by animateFloatAsState(
        (1f - remaining / (minutes * 60f)).coerceIn(0f, 1f),
        animationSpec = aliSpring(AliSpring.Snappy),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val singleRow = maxWidth >= 600.dp * fontScale
        val collapse = compact || maxWidth < 295.dp * fontScale
        val small = !singleRow || compact
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(if (small) 38.dp else 46.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress }, modifier = Modifier.fillMaxSize().testTag("trip-time-progress"),
                        color = accent, trackColor = colors.surfaceContainerHighest, strokeWidth = 4.dp,
                    )
                    Icon(when {
                        over -> Icons.Filled.PriorityHigh
                        full -> Icons.Filled.Check
                        else -> Icons.Filled.Schedule
                    }, null, Modifier.size(if (small) 19.dp else 23.dp), tint = accent)
                }
                Column(Modifier.weight(1f)) {
                    Text("随身片单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(time, style = MaterialTheme.typography.bodySmall,
                        color = if (over || full) accent else colors.onSurfaceVariant)
                }
                if (singleRow) {
                    TripDurationPicker(minutes, choose, customize, Modifier.width(370.dp * fontScale))
                } else if (collapse) {
                    LibraryChip(Icons.Filled.Edit, "$minutes 分钟", customize)
                }
            }
            if (!singleRow && !collapse) TripDurationPicker(minutes, choose, customize, Modifier.fillMaxWidth())
        }
    }
}

private val tripPresets = listOf(20, 45, 90)

@Composable
private fun TripPresets(minutes: Int?, choose: (Int) -> Unit, modifier: Modifier) {
    AliStageTabs(tripPresets.map { "$it 分钟" }, tripPresets.indexOf(minutes), { choose(tripPresets[it]) },
        modifier, floating = true, drag = AliTabDrag.None)
}

@Composable
private fun TripDurationPicker(minutes: Int, choose: (Int) -> Unit, customize: () -> Unit, modifier: Modifier) {
    val custom = minutes !in tripPresets
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TripPresets(minutes, choose, Modifier.weight(1f))
        LibraryChip(Icons.Filled.Edit, if (custom) "$minutes 分钟" else "自定义", customize, selected = custom)
    }
}

@Composable
private fun TripTimeline(items: List<PlanVideo>, remaining: Int) {
    val colors = MaterialTheme.colorScheme
    val used = items.sumOf { it.seconds }
    if (used <= 0) return
    val total = used + remaining.coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
            drawRect(colors.surfaceContainerHighest)
            var x = 0f
            for (item in items) {
                val width = size.width * item.seconds / total
                if (width > 0) {
                    drawRect(if (item.file != null) colors.primary else colors.primary.copy(alpha = .42f),
                        androidx.compose.ui.geometry.Offset(x, 0f),
                        androidx.compose.ui.geometry.Size((width - 2.dp.toPx()).coerceAtLeast(1f), size.height))
                }
                x += width
            }
        }
        Text("已安排 ${formatClock(used * 1000L)} · 可离线 ${formatClock(items.filter { it.file != null }.sumOf { it.seconds } * 1000L)}",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun EmptyTrip(importLinks: () -> Unit, later: () -> Unit, single: () -> Unit) {
    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current),
            state = list, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            item {
                Text("从哪里选片？", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 4.dp))
            }
            item {
                VideoListRow("批量粘贴链接", "", importLinks, panel = true, coverPlaceholder = false, videoActions = false,
                    leading = { Icon(Icons.Filled.PlaylistAdd, null, Modifier.padding(10.dp)) },
                    meta = { Text("每行一个链接或 BV 号，保留分 P 和粘贴顺序", style = MaterialTheme.typography.bodySmall) },
                    trailing = { Icon(Icons.Filled.ChevronRight, null) })
            }
            item {
                VideoListRow("从稍后再看挑选", "", later, panel = true, coverPlaceholder = false, videoActions = false,
                    leading = { Icon(Icons.Filled.Schedule, null, Modifier.padding(10.dp)) },
                    meta = { Text("按可用时间搭配视频，确认后再下载", style = MaterialTheme.typography.bodySmall) },
                    trailing = { Icon(Icons.Filled.ChevronRight, null) })
            }
            item {
                VideoListRow("只下载一条", "", single, panel = true, coverPlaceholder = false, videoActions = false,
                    leading = { Icon(Icons.Filled.Download, null, Modifier.padding(10.dp)) },
                    meta = { Text("选择画质、分 P、字幕和弹幕", style = MaterialTheme.typography.bodySmall) },
                    trailing = { Icon(Icons.Filled.ChevronRight, null) })
            }
        }
    }
}
