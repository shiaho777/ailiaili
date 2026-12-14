package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.PersonalLibrary
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.formatClock

internal fun TimeNote.matches(query: String): Boolean {
    val video = playback.video
    val fields = listOf(text, video.title, video.author, video.bvid, playback.partLabel, formatClock(playback.positionMs))
    return query.trim().split(' ').all { word -> fields.any { it.contains(word, ignoreCase = true) } }
}

@Composable
internal fun NoteLibrary(
    library: PersonalLibrary, query: String, changeQuery: (String) -> Unit, list: LazyListState,
    open: (ResumePlayback) -> Unit, manageFilters: () -> Unit,
) {
    val notes by library.notes.collectAsState()
    val allowed = rememberFilteredEntries(notes) { ContentFilter.allows(it.playback.video) }
    val shown = remember(allowed, query) { if (query.isBlank()) allowed else allowed.filter { it.matches(query) } }
    var editing by remember { mutableStateOf<TimeNote?>(null) }
    editing?.let { note -> TimeNoteEditor(library, note) { editing = null } }
    if (notes.isNotEmpty() || query.isNotEmpty()) {
        BiliSearchField(
            query, { changeQuery(it); list.requestScrollToItem(0) }, onSearch = null,
            placeholder = "搜索笔记、视频或 UP 主", accessibilityLabel = "搜索时间笔记",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
    when {
        notes.isEmpty() -> BiliEmptyState("还没有时间笔记", Modifier.fillMaxSize(),
            message = "在视频标题旁点「记下此刻」，就能从这里回到那一秒。", icon = Icons.Filled.Bookmarks)
        allowed.isEmpty() -> BiliEmptyState("笔记已被内容筛选隐藏", Modifier.fillMaxSize(),
            action = { TextButton(onClick = manageFilters) { Text("调整内容筛选") } })
        shown.isEmpty() -> BiliEmptyState("没找到相关笔记", Modifier.fillMaxSize(),
            action = { TextButton(onClick = { changeQuery("") }) { Text("清除搜索") } })
        else -> {
            Text("本机保存 · ${shown.size} 条", Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(
                Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current), state = list,
                contentPadding = PaddingValues(bottom = shellBottomClearance() + 12.dp),
            ) {
                items(shown, key = { it.id }) { note ->
                    val mark = note.playback
                    val video = mark.video
                    val time = formatClock(mark.positionMs)
                    VideoListRow(
                        title = note.text.ifBlank { video.title }, cover = video.cover, badge = time,
                        onClick = { open(mark) }, panel = true, videoActions = false, coverWidth = 98.dp,
                        coverPlaceholder = false,
                        leading = if (video.cover.isNotBlank()) null else ({
                            Text(time, Modifier.aliMaterial(AliMaterial.Accent, MaterialTheme.shapes.small).padding(10.dp),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }),
                        coverProgress = if (mark.durationMs > 0) (mark.positionMs.toFloat() / mark.durationMs).coerceIn(0f, 1f) else null,
                        meta = {
                            val details = listOf(if (note.text.isBlank()) "" else video.title, mark.partLabel, video.author)
                            Text(details.filter(String::isNotBlank).joinToString(" · ").ifBlank { video.bvid },
                                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailing = { AliStageIconButton(Icons.Filled.Edit, "编辑 $time 的笔记", { editing = note }) },
                    )
                }
            }
        }
    }
}
