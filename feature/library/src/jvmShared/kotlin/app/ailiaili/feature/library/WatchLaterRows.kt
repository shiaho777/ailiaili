package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*

@Composable
internal fun LaterSearch(query: String, change: (String) -> Unit, order: LaterOrder, select: (LaterOrder) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        val label = maxWidth >= 420.dp
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BiliSearchField(query, change, null, "搜索标题、UP 主或 BV 号", Modifier.weight(1f), accessibilityLabel = "搜索稍后再看")
            Box {
                var menu by remember { mutableStateOf(false) }
                if (label) LibraryChip(Icons.Filled.Sort, order.label, { menu = true })
                else AliStageIconButton(Icons.Filled.Sort, "排序 · ${order.label}", { menu = true }, selected = order != LaterOrder.Recent)
                AliStageMenu(menu, { menu = false }) {
                    LaterOrder.entries.forEach { option ->
                        AliStageMenuOption(option.label, order == option) { menu = false; select(option) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LaterActions(
    items: List<VideoItem>, filtered: Boolean, completed: Int, busy: Boolean, play: () -> Unit, clean: () -> Unit,
) {
    if (items.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LibraryChip(Icons.Filled.PlayArrow, if (filtered) "播放结果 · ${items.size}" else "播放全部 · ${items.size}", play)
        Spacer(Modifier.weight(1f))
        if (completed > 0) TextButton(clean, enabled = !busy) {
            Icon(Icons.Filled.DoneAll, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("整理已看完 · $completed")
        }
    }
}

@Composable
internal fun LaterRow(
    item: VideoItem, pinned: Boolean, manual: Boolean, checked: Boolean?, toggle: () -> Unit,
    open: () -> Unit, author: () -> Unit, fromHere: () -> Unit, pin: () -> Unit, offline: () -> Unit,
    remove: () -> Unit, add: () -> Unit, modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = maxWidth < 440.dp
        val duration = item.durationText.ifBlank { if (item.durationSec > 0) formatClock(item.durationSec * 1000L) else "" }
        val progress = item.historyProgress()?.takeIf { item.historyProgressSec != 0 }
        VideoListRow(
            item.title, item.cover, if (checked == null) open else toggle, badge = duration,
            coverWidth = if (compact) 82.dp else 116.dp, panel = true, checked = checked, selected = manual,
            author = item.author, ownerMid = item.ownerMid, coverProgress = progress?.fraction,
            onLongClick = if (checked == null) toggle else null, videoActions = checked == null,
            stackActions = compact, menuButtonLabel = if (checked == null) "更多操作 · ${item.title}" else null,
            extraMenuItems = if (checked != null) null else ({ close ->
                DropdownMenuItem(text = { Text(if (pinned) "取消置顶" else "置顶") },
                    leadingIcon = { Icon(Icons.Filled.PushPin, null) }, onClick = { close(); pin() })
                DropdownMenuItem(text = { Text("从这里连播") }, leadingIcon = { Icon(Icons.Filled.PlayArrow, null) },
                    onClick = { close(); fromHere() })
                if (item.ownerMid > 0) DropdownMenuItem(text = { Text("查看 UP 主") }, leadingIcon = { Icon(Icons.Filled.Person, null) },
                    onClick = { close(); author() })
                if (item.cid > 0) DropdownMenuItem(text = { Text("加入随身片单") }, leadingIcon = { Icon(Icons.Filled.Download, null) },
                    onClick = { close(); offline() })
                DropdownMenuItem(text = { Text("移出稍后再看", color = colors.error) },
                    leadingIcon = { Icon(Icons.Filled.RemoveCircleOutline, null, tint = colors.error) },
                    enabled = item.aid > 0, onClick = { close(); remove() })
            }),
            meta = {
                val label = when {
                    item.stage() == WatchStage.Finished -> "已看完"
                    item.stage() == WatchStage.Started && item.durationSec > 0 && item.cid > 0 ->
                        "还剩 ${formatClock(item.durationSec * 1000L - item.watchLaterStartMs())}"
                    item.stage() == WatchStage.Started -> progress?.label.orEmpty()
                    item.watchLaterAddedAt > 0 -> "${formatRelativeTime(item.watchLaterAddedAt)}加入"
                    item.stage() == WatchStage.New -> "未看"
                    else -> ""
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (pinned) Icon(Icons.Filled.PushPin, "已置顶", Modifier.size(14.dp), tint = colors.primary)
                    if (item.author.isNotEmpty()) Text(item.author, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (label.isNotBlank()) Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (item.stage() == WatchStage.Started) colors.primary else colors.onSurfaceVariant)
            },
            trailing = if (checked != null) null else ({
                AliStageIconButton(if (manual) Icons.Filled.Check else Icons.Filled.Add,
                    if (manual) "取消手选 · ${item.title}" else "加入这次看 · ${item.title}", add, selected = manual)
            }),
        )
    }
}

@Composable
internal fun LaterSelection(
    selected: List<VideoItem>, total: Int, busy: Boolean, allowClear: Boolean,
    all: () -> Unit, play: () -> Unit, offline: () -> Unit, remove: () -> Unit, clear: () -> Unit,
) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        val count = selected.size
        LibraryChip(Icons.Filled.DoneAll, if (total > 0 && count == total) "取消全选" else "全选", all, enabled = total > 0)
        LibraryChip(Icons.Filled.PlayArrow, "播放 $count", play, enabled = count > 0)
        AliStageIconButton(Icons.Filled.Download, "加入随身片单", offline, enabled = selected.any { it.cid > 0 })
        AliStageIconButton(Icons.Filled.RemoveCircleOutline, "移出所选", remove, enabled = !busy && count > 0)
        if (allowClear) AliStageIconButton(Icons.Filled.DeleteSweep, "清空稍后再看", clear)
    }
}

internal data class LaterRemoval(val items: List<VideoItem>, val finished: Boolean = false, val all: Boolean = false)

@Composable
internal fun LaterRemovalDialog(request: LaterRemoval, cancel: () -> Unit, confirm: () -> Unit) {
    val list = rememberLazyListState()
    AliStageDialog(
        onDismissRequest = cancel,
        title = { Text(when {
            request.all -> "清空稍后再看？"
            request.finished -> "移出已看完的 ${request.items.size} 条？"
            else -> "移出所选 ${request.items.size} 条？"
        }) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp).smoothWheelScroll(list, LocalWheelSpeed.current),
                state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(when {
                        request.all -> "这会清空当前账号的全部稍后再看，包括置顶视频。此操作无法撤销。"
                        request.finished -> "只移出当前结果中已看完且未置顶的视频。观看历史和本地缓存会保留。"
                        else -> "从账号的稍后再看中移出以下视频，观看历史和本地缓存会保留。"
                    })
                }
                itemsIndexed(request.items) { i, item ->
                    Text("${i + 1}   ${item.title}", maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(confirm) { Text(if (request.all) "清空全部" else "确认移出", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(cancel) { Text("取消") } },
    )
}
