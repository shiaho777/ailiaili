package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.historyProgress
import java.time.LocalDate

@Composable
internal fun HistoryTimeline(
    vm: HistoryViewModel, shown: List<HistoryEntry>, list: LazyListState, more: Boolean, today: LocalDate,
    wide: Boolean, spacious: Boolean, restricted: Boolean, editing: Boolean, picked: Set<String>,
    next: () -> Unit, reset: () -> Unit, manage: () -> Unit, toggle: (HistoryEntry) -> Unit,
    open: (VideoItem, Long?) -> Unit, author: (VideoItem) -> Unit, around: (HistoryEntry) -> Unit,
    notes: (HistoryEntry) -> Unit, remove: (HistoryEntry) -> Unit,
) {
    if (shown.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                vm.loading -> BiliLoadingState(label = if (restricted) "正在查找更早的记录…" else "正在加载历史…")
                vm.error != null -> BiliPaginationFooter(false, vm.error, vm::retry, retryLabel = "重试")
                else -> BiliEmptyState(
                    when {
                        more -> "已加载的记录中没有匹配项"
                        restricted -> "没找到符合条件的记录"
                        vm.items.isNotEmpty() -> "观看记录已被内容筛选隐藏"
                        else -> "还没有观看记录"
                    }, icon = Icons.Filled.History, action = {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (more) TextButton(next) { Text("继续向前查找") }
                            if (restricted) TextButton(reset) { Text("清除筛选") }
                            else if (vm.items.isNotEmpty()) TextButton(manage) { Text("调整内容筛选") }
                        }
                    },
                )
            }
        }
        return
    }
    val groups = remember(shown) { shown.groupBy { it.day } }
    LazyColumn(Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current).testTag("history-list"),
        state = list, contentPadding = PaddingValues(bottom = 12.dp)) {
        groups.forEach { (day, rows) ->
            stickyHeader(key = "day-$day") {
                Row(Modifier.fillMaxWidth().aliAmbient().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(historyLabel(day, today), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text("${rows.size} 条", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            items(rows, key = { it.key }) { row ->
                HistoryRow(row, wide, spacious, if (editing) row.key in picked else null, vm.mutating, { toggle(row) },
                    { open(row.video, it) }, { author(row.video) }, { around(row) }, { notes(row) }, { remove(row) })
            }
        }
        if (vm.error != null || vm.loading || more && !editing) item {
            BiliPaginationFooter(vm.loading, vm.error, if (vm.error == null) next else vm::retry)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryRow(
    row: HistoryEntry, wide: Boolean, spacious: Boolean, checked: Boolean?, busy: Boolean,
    toggle: () -> Unit, open: (Long?) -> Unit, author: () -> Unit, around: () -> Unit,
    notes: () -> Unit, remove: () -> Unit,
) {
    val item = row.video
    val colors = MaterialTheme.colorScheme
    val canRemove = !busy && checked == null
    val swipeRemove by rememberUpdatedState(if (canRemove) remove else null)
    val swipe = rememberSwipeToDismissBoxState(confirmValueChange = {
        if (it == SwipeToDismissBoxValue.EndToStart) swipeRemove?.invoke()
        false
    })
    val menu: @Composable (() -> Unit) -> Unit = { close ->
        if (!item.isLive) {
            DropdownMenuItem(text = { Text("从头播放") }, leadingIcon = { Icon(Icons.Filled.Replay, null) },
                onClick = { close(); open(0L) })
        }
        DropdownMenuItem(text = { Text("查看前后记录") }, leadingIcon = { Icon(Icons.Filled.ViewTimeline, null) },
            onClick = { close(); around() })
        if (row.notes.isNotEmpty()) DropdownMenuItem(text = { Text("时间笔记 · ${row.notes.size}") },
            leadingIcon = { Icon(Icons.Filled.Bookmarks, null) }, onClick = { close(); notes() })
        if (item.ownerMid > 0) DropdownMenuItem(text = { Text("查看主页") }, leadingIcon = { Icon(Icons.Filled.Person, null) },
            onClick = { close(); author() })
        DropdownMenuItem(text = { Text("删除记录", color = colors.error) }, enabled = canRemove,
            leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = colors.error) }, onClick = { close(); remove() })
    }
    SwipeToDismissBox(state = swipe, enableDismissFromStartToEnd = false, enableDismissFromEndToStart = canRemove,
        backgroundContent = {
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(Modifier.fillMaxSize().padding(end = 22.dp), contentAlignment = Alignment.CenterEnd) {
                    Icon(Icons.Filled.DeleteOutline, "删除记录", tint = colors.error)
                }
            }
        }) {
        VideoListRow(
            title = item.title, cover = item.cover, author = item.author, ownerMid = item.ownerMid,
            aid = if (item.isLive) 0L else item.aid, badge = item.durationText, checked = checked, panel = true,
            modifier = Modifier.aliAmbient(), selected = checked == true, coverProgress = item.historyProgress()?.fraction,
            coverWidth = if (spacious) 118.dp else if (checked == null) 92.dp else 76.dp,
            onClick = { if (checked != null) toggle() else open(row.startMs) },
            onLongClick = if (canRemove) toggle else null, videoActions = checked == null,
            extraMenuItems = if (checked == null) menu else null,
            leading = if (wide) ({
                Text(row.time, Modifier.width(44.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }) else null,
            meta = {
                val byline = listOf(if (wide) "" else row.time, item.author).filter(String::isNotBlank).joinToString(" · ")
                if (byline.isNotBlank()) Text(byline, color = colors.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                val hint = listOf(if (item.isLive) "" else row.status,
                    if (!spacious && row.notes.isNotEmpty()) "${row.notes.size} 条笔记" else "")
                    .filter(String::isNotBlank).joinToString(" · ")
                if (hint.isNotEmpty()) Text(hint, color = if (row.stage == WatchStage.Started) colors.primary else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            menuButtonLabel = if (checked == null) "更多操作 · ${item.title}" else null,
            trailing = if (checked != null || !spacious) null else ({
                if (row.notes.isNotEmpty()) AliStageIconButton(Icons.Filled.Bookmark, "查看时间笔记", notes)
                row.startMs?.takeIf { it > 0L }?.let { start ->
                    LibraryChip(Icons.Filled.PlayArrow, "续看 ${formatClock(start)}", { open(start) })
                }
            }),
        )
    }
}

@Composable
internal fun HistorySelection(count: Int, total: Int, busy: Boolean, all: () -> Unit, delete: () -> Unit, clear: () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        LibraryChip(Icons.Filled.DoneAll, if (count > 0 && count == total) "取消全选" else "全选", all, enabled = total > 0)
        LibraryChip(Icons.Filled.DeleteOutline, "删除所选 ($count)", delete, enabled = !busy && count > 0, danger = true)
        AliStageIconButton(Icons.Filled.DeleteSweep, "清空全部云端历史", clear, enabled = !busy)
    }
}

@Composable
internal fun HistoryDeleteDialog(targets: List<VideoItem>, cancel: () -> Unit, confirm: () -> Unit) {
    val all = targets.isEmpty()
    val subject = targets.singleOrNull()?.let { "「${it.title}」" } ?: "所选 ${targets.size} 条记录"
    AliStageDialog(
        onDismissRequest = cancel,
        title = { Text(if (all) "清空全部云端历史？" else "删除观看记录？") },
        text = {
            val effect = if (all) "将清空当前账号的所有视频和直播记录，包括筛选范围之外的记录。" else "将从当前账号的云端历史中删除$subject。"
            Text("${effect}此操作无法撤销，本机笔记和缓存会保留。")
        },
        confirmButton = {
            TextButton(confirm) { Text(if (all) "清空全部" else "确认删除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(cancel) { Text("取消") } },
    )
}
