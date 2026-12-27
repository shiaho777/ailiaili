package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.historyProgress

@Composable
internal fun HistoryNeighbors(
    entry: HistoryEntry, entries: List<HistoryEntry>, vm: HistoryViewModel, close: () -> Unit, open: (HistoryEntry) -> Unit,
) {
    val window = historyWindow(entries, entry.key)
    val list = rememberLazyListState()
    AliStageDialog(
        spacious = true,
        onDismissRequest = close,
        title = { Text("前后观看记录") },
        text = {
            StageLazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp).smoothWheelScroll(list, LocalWheelSpeed.current),
                state = list) {
                items(window, key = { it.key }) { row ->
                    val current = row.key == entry.key
                    VideoListRow(
                        title = row.video.title, cover = row.video.cover, selected = current, panel = true, coverWidth = 76.dp,
                        videoActions = false, onClick = { open(row) }, coverProgress = row.video.historyProgress()?.fraction,
                        meta = {
                            val parts = listOf(if (current) "当前记录" else "", row.day, row.time)
                            Text(parts.filter(String::isNotEmpty).joinToString(" "), style = MaterialTheme.typography.bodySmall)
                        },
                    )
                }
                if (vm.hasMore && window.lastOrNull() == entries.lastOrNull() && window.indexOf(entry) >= window.size - 3) {
                    item { BiliPaginationFooter(vm.loading, vm.error, if (vm.error != null) vm::retry else vm::loadMore) }
                }
            }
        },
        confirmButton = { BiliTextButton(close) { Text("返回历史") } },
    )
}

@Composable
internal fun HistoryNotes(entry: HistoryEntry, close: () -> Unit, open: (ResumePlayback) -> Unit) {
    val list = rememberLazyListState()
    AliStageDialog(
        spacious = true,
        onDismissRequest = close, title = { Text("时间笔记 · ${entry.notes.size}") },
        text = {
            StageLazyColumn(Modifier.fillMaxWidth().heightIn(max = 430.dp).smoothWheelScroll(list, LocalWheelSpeed.current),
                state = list) {
                item { Text(entry.video.title, Modifier.padding(8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                items(entry.notes.sortedBy { it.playback.positionMs }, key = { it.id }) { note ->
                    VideoListRow(note.text.ifBlank { note.playback.partLabel.ifBlank { "已标记的时间点" } }, "",
                        { open(note.playback) }, panel = true, coverPlaceholder = false, videoActions = false,
                        leading = { Text(formatClock(note.playback.positionMs), color = MaterialTheme.colorScheme.primary) })
                }
            }
        },
        confirmButton = { BiliTextButton(close) { Text("关闭") } },
    )
}
