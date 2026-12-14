package app.ailiaili.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatClock
import coil3.compose.AsyncImage

internal class HomeQueue {
    var selecting by mutableStateOf(false)
    var editing by mutableStateOf(false)
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    private var previous by mutableStateOf<List<VideoItem>?>(null)
    val canUndo get() = previous != null

    private fun change(next: List<VideoItem>) {
        if (items == next) return
        previous = items
        items = next
    }

    fun undo() {
        items = previous ?: return
        previous = null
    }

    fun toggle(item: VideoItem) {
        if (item.isLive || item.bvid.isBlank()) return
        change(if (items.any { it.bvid == item.bvid }) items.filterNot { it.bvid == item.bvid } else items + item)
    }

    fun candidates(shown: List<VideoItem>): List<VideoItem> {
        val seen = items.mapTo(hashSetOf()) { it.bvid }
        return shown.filter { !it.isLive && it.bvid.isNotBlank() && seen.add(it.bvid) }
    }

    fun append(shown: List<VideoItem>) = change(items + candidates(shown))

    fun move(item: VideoItem, delta: Int) {
        val from = items.indexOfFirst { it.bvid == item.bvid }
        val to = from + delta
        if (from !in items.indices || to !in items.indices) return
        change(items.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun shortestFirst() = change(items.sortedBy { it.durationSec.takeIf { seconds -> seconds > 0 } ?: Int.MAX_VALUE })
    fun reverse() = change(items.reversed())
    fun shuffle() {
        val next = items.shuffled()
        change(if (items.size > 1 && next == items) items.drop(1) + items.first() else next)
    }
    fun clear() = change(emptyList())

    fun play(from: Int = 0, onPlay: (List<VideoItem>) -> Unit) {
        if (from !in items.indices) return
        onPlay(items.drop(from))
        editing = false
        selecting = false
    }
}

private fun List<VideoItem>.queueDuration(): String {
    val duration = sumOf { it.durationSec.coerceAtLeast(0).toLong() } * 1000L
    val prefix = if (any { it.durationSec <= 0 }) "至少 " else ""
    return if (duration > 0) "$prefix${formatClock(duration)}" else ""
}

internal fun List<VideoItem>.queueSummary() = listOf("$size 条", queueDuration()).filter(String::isNotEmpty).joinToString(" · ")

@Composable
internal fun QueueBar(queue: HomeQueue, shown: List<VideoItem>, onPlay: (List<VideoItem>) -> Unit) {
    val filled = queue.items.isNotEmpty()
    val colors = MaterialTheme.colorScheme
    val available = remember(queue.items, shown) { queue.candidates(shown) }
    var menu by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
        .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large).padding(5.dp)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val wide = maxWidth >= 608.dp * scale
        val small = maxWidth < 390.dp * scale
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (wide) 6.dp else 0.dp)) {
            AliStageIconButton(Icons.Filled.Close, "结束选片", { queue.selecting = false })
            Column(Modifier.weight(1f)) {
                Text(if (filled) "已选 ${queue.items.size} 条" else "选片",
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1)
                Text(if (filled) queue.items.queueDuration().ifBlank { "时长未知" }
                    else if (wide) "点击封面加入队列，可跨频道选择" else "点选视频",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!small) AliStageIconButton(Icons.AutoMirrored.Filled.Undo, "撤销上次选片操作", queue::undo, enabled = queue.canUndo)
            Box {
                BiliHeaderAction(Icons.AutoMirrored.Filled.PlaylistAdd, "批量加入", { menu = true }, showLabel = wide, tonal = false)
                AliStageMenu(menu, { menu = false }) {
                    if (small) HomeMenuEntry("撤销上次选片操作", Icons.AutoMirrored.Filled.Undo, queue.canUndo) {
                        menu = false
                        queue.undo()
                    }
                    if (available.size > 5) HomeMenuEntry("加入前 5 条未选视频", Icons.Filled.Add) {
                        menu = false
                        queue.append(available.take(5))
                    }
                    HomeMenuEntry(if (available.isEmpty()) "没有可加入的视频" else "加入当前结果中未选的 ${available.size} 条",
                        Icons.Filled.DoneAll, available.isNotEmpty()) {
                        menu = false
                        queue.append(available)
                    }
                }
            }
            BiliHeaderAction(Icons.Filled.Tune, "编排", { queue.editing = true }, enabled = filled || queue.canUndo,
                showLabel = wide, tonal = false)
            BiliPrimaryButton({ queue.play(onPlay = onPlay) }, enabled = filled) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Text("连播")
            }
        }
    }
}

@Composable
internal fun QueueSidebar(queue: HomeQueue, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val state = rememberLazyListState()
    val entries = queue.items
    var lastSize by remember { mutableIntStateOf(entries.size) }
    LaunchedEffect(entries) {
        val added = entries.size > lastSize
        lastSize = entries.size
        if (added) state.scrollToItem(entries.lastIndex)
    }
    Column(modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large).padding(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("播放顺序", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            QueueSortMenu(queue)
        }
        if (entries.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, Modifier.size(36.dp), tint = colors.primary)
                Spacer(Modifier.height(10.dp))
                Text("从左侧挑选视频", style = MaterialTheme.typography.titleSmall)
                Text("切换频道也会保留已选内容", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        } else LazyColumn(Modifier.weight(1f).smoothWheelScroll(state, LocalWheelSpeed.current), state = state,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(entries, key = { _, video -> video.bvid }) { index, video ->
                MediaPickRow(video, index, index == 0, Modifier.animateItem(),
                    if (index == 0) "第一条" else "移到队首", if (index == 0) null else ({ queue.move(video, -index) })) {
                    AliStageIconButton(Icons.Filled.Close, "移出队列：${video.title}", { queue.toggle(video) }, Modifier.size(34.dp))
                }
            }
        }
        if (entries.size > 1) Text("点视频移到队首", Modifier.padding(start = 6.dp, top = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun QueueSortMenu(queue: HomeQueue) {
    var menu by remember { mutableStateOf(false) }
    Box {
        AliStageIconButton(Icons.AutoMirrored.Filled.Sort, "调整播放顺序", { menu = true }, enabled = queue.items.size > 1)
        AliStageMenu(menu, { menu = false }) {
            HomeMenuEntry("短片优先", Icons.Filled.Timer) { menu = false; queue.shortestFirst() }
            HomeMenuEntry("倒序排列", Icons.Filled.SwapVert) { menu = false; queue.reverse() }
            HomeMenuEntry("随机打乱", Icons.Filled.Shuffle) { menu = false; queue.shuffle() }
        }
    }
}

@Composable
internal fun MediaPickRow(
    video: VideoItem, index: Int, highlighted: Boolean, modifier: Modifier,
    action: String, onClick: (() -> Unit)?, directory: Boolean = false, trailing: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink = if (highlighted) colors.onPrimaryContainer else colors.onSurface
    val fill = when {
        highlighted -> AliMaterial.Accent
        directory -> AliMaterial.Panel
        else -> AliMaterial.Inset
    }
    Row(modifier.fillMaxWidth().aliMaterial(fill, MaterialTheme.shapes.medium)
        .padding(end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
            .then(if (onClick == null) Modifier else Modifier.aliControlFeedback(interaction, leadingMark = true)
                .clickable(interaction, null, role = Role.Button, onClickLabel = action, onClick = onClick))
            .padding(horizontal = 7.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val time = when {
                video.isLive -> "直播"
                video.durationSec > 0 -> formatClock(video.durationSec * 1000L)
                else -> video.durationText.ifBlank { "时长未知" }
            }
            val cover = if (directory) Modifier.size(88.dp, 54.dp) else Modifier.size(68.dp, 44.dp)
            Box(cover.aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small)) {
                if (video.cover.isNotBlank()) AsyncImage(cdnThumb(video.cover, 180, 100), null,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Text(if (directory) time else "${index + 1}", Modifier.align(if (directory) Alignment.BottomEnd else Alignment.BottomStart)
                    .aliMaterial(AliMaterial.Playback, MaterialTheme.shapes.extraSmall, shadowed = false).padding(horizontal = 5.dp, vertical = 1.dp),
                    color = AliColors.StageInk, style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(video.title, style = MaterialTheme.typography.titleSmall, color = ink,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val prefix = when {
                    !directory -> time
                    highlighted -> "当前"
                    else -> "${index + 1}"
                }
                Text(listOf(prefix, video.author).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = .78f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

@Composable
internal fun QueueDialog(queue: HomeQueue, onPlay: (List<VideoItem>) -> Unit, onSelect: () -> Unit) {
    val state = rememberLazyListState()
    var clearing by remember(queue.items) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val entries = queue.items
    AliStageDialog(
        onDismissRequest = { queue.editing = false },
        keepActionsVisible = true,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("临时队列", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(entries.queueSummary(), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                AliStageIconButton(Icons.AutoMirrored.Filled.Undo, "撤销编排", queue::undo, enabled = queue.canUndo)
                QueueSortMenu(queue)
                AliStageIconButton(Icons.Filled.Close, "关闭队列", { queue.editing = false })
            }
        },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (entries.isEmpty()) "还没有选片" else if (clearing) "清空这 ${entries.size} 条？" else "点视频从该条开始连播",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    if (clearing) TextButton({ clearing = false }) { Text("取消") }
                    if (entries.isNotEmpty()) TextButton({ if (clearing) queue.clear() else clearing = true }) {
                        Text(if (clearing) "确认清空" else "清空", color = if (clearing) colors.error else colors.onSurfaceVariant)
                    }
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 410.dp).smoothWheelScroll(state, LocalWheelSpeed.current),
                    state = state, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(entries, key = { _, video -> video.bvid }) { index, video ->
                        BoxWithConstraints(Modifier.animateItem()) {
                            val narrow = maxWidth < 380.dp * LocalDensity.current.fontScale
                            MediaPickRow(video, index, index == 0, Modifier, "从第 ${index + 1} 条开始连播",
                                { queue.play(index, onPlay) }) {
                                if (narrow) {
                                    var open by remember { mutableStateOf(false) }
                                    Box {
                                        AliStageIconButton(Icons.Filled.MoreVert, "编排第 ${index + 1} 条", { open = true })
                                        AliStageMenu(open, { open = false }) {
                                            HomeMenuEntry("移到队首", Icons.Filled.VerticalAlignTop, index > 0) {
                                                open = false
                                                queue.move(video, -index)
                                            }
                                            HomeMenuEntry("上移", Icons.Filled.KeyboardArrowUp, index > 0) { open = false; queue.move(video, -1) }
                                            HomeMenuEntry("下移", Icons.Filled.KeyboardArrowDown, index < entries.lastIndex) { open = false; queue.move(video, 1) }
                                            HomeMenuEntry("移除", Icons.Filled.Close) { open = false; queue.toggle(video) }
                                        }
                                    }
                                } else {
                                    AliStageIconButton(Icons.Filled.VerticalAlignTop, "置顶第 ${index + 1} 条", { queue.move(video, -index) },
                                        Modifier.size(34.dp), enabled = index > 0)
                                    AliStageIconButton(Icons.Filled.KeyboardArrowUp, "上移第 ${index + 1} 条", { queue.move(video, -1) },
                                        Modifier.size(34.dp), enabled = index > 0)
                                    AliStageIconButton(Icons.Filled.KeyboardArrowDown, "下移第 ${index + 1} 条", { queue.move(video, 1) },
                                        Modifier.size(34.dp), enabled = index < entries.lastIndex)
                                    AliStageIconButton(Icons.Filled.Close, "移除第 ${index + 1} 条", { queue.toggle(video) }, Modifier.size(34.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton({ queue.editing = false; onSelect() }) { Text("继续选片") } },
        confirmButton = {
            BiliPrimaryButton({ queue.play(onPlay = onPlay) }, enabled = entries.isNotEmpty()) { Text("按顺序播放") }
        },
    )
}
