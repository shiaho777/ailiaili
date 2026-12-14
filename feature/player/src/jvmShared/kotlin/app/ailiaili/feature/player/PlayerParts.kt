package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoPage
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.playbackReachedEnd

internal fun matchingParts(pages: List<VideoPage>, query: String): List<VideoPage> {
    val term = query.trim()
    if (term.isBlank()) return pages
    val number = term.removePrefix("P").removePrefix("p").toIntOrNull()
    return pages.filter { it.page == number || it.part.contains(term, ignoreCase = true) }
        .sortedByDescending { it.page == number }
}

@Composable
internal fun PlayerParts(
    pages: List<VideoPage>,
    current: Int,
    state: LazyListState,
    progress: (VideoPage) -> Long,
    onSelect: (VideoPage) -> Unit,
    onSearchFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    currentDurationMs: Long = 0L,
) {
    val colors = MaterialTheme.colorScheme
    var query by remember(pages) { mutableStateOf("") }
    val results = remember(pages, query) { matchingParts(pages, query) }
    val active = pages.getOrNull(current)
    val next = pages.getOrNull(current + 1)
    val total = remember(pages) { pages.sumOf { it.durationSec.toLong() } * 1000 }
    DisposableEffect(Unit) { onDispose { onSearchFocus(false) } }
    LaunchedEffect(active, results) {
        val target = if (query.isBlank()) current else 0
        if (target >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == target }) {
            state.scrollToItem((target - 1).coerceAtLeast(0))
        }
    }
    Column(modifier.padding(horizontal = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (query.isNotBlank()) "匹配 ${results.size} 集"
                else if (total > 0) "共 ${pages.size} 集 · ${formatClock(total)}" else "共 ${pages.size} 集",
                Modifier.weight(1f).padding(start = 6.dp), style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (active != null) TextButton(onClick = {
                query = ""
                state.requestScrollToItem(current)
            }) { Text("定位当前  P${active.page}", style = MaterialTheme.typography.labelMedium) }
        }
        if (pages.size > 5) {
            BiliSearchField(query, {
                query = it
                state.requestScrollToItem(if (it.isBlank()) current.coerceAtLeast(0) else 0)
            }, null, "查找标题或集数", Modifier.fillMaxWidth().padding(bottom = 6.dp)
                .onFocusChanged { onSearchFocus(it.hasFocus) }.focusGroup(), accessibilityLabel = "查找分集")
        }
        if (results.isEmpty()) {
            Text("没有匹配的分集", Modifier.padding(16.dp), color = colors.onSurfaceVariant)
            TextButton({ query = "" }) { Text("显示全部分集") }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f).smoothWheelScroll(state, LocalWheelSpeed.current),
            state = state, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(results, key = { it.page }) { part ->
                val playing = active == part
                val source = remember { MutableInteractionSource() }
                val position = progress(part)
                val duration = if (playing && currentDurationMs > 0) currentDurationMs else part.durationSec * 1000L
                val watched = playbackReachedEnd(position, duration)
                val ink = if (playing) colors.onPrimaryContainer else colors.onSurface
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .then(if (playing) Modifier.background(colors.primaryContainer) else Modifier)
                        .aliControlFeedback(source, leadingMark = true)
                        .semantics { selected = playing }
                        .clickable(source, null, role = Role.Button, onClickLabel = "播放第 ${part.page} 集") { onSelect(part) }
                        .heightIn(min = 58.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("P${part.page}", style = MaterialTheme.typography.labelLarge,
                        color = if (playing) ink else colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(part.part.ifBlank { "第 ${part.page} 集" }, color = ink, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (playing) FontWeight.Bold else FontWeight.Medium)
                        val meta = listOfNotNull(
                            when {
                                playing -> "正在播放"
                                watched -> "已看完"
                                position >= 5000 -> "上次看到 ${formatClock(position)}"
                                part == next -> "下一集"
                                else -> null
                            },
                            if (duration > 0) formatClock(duration) else null,
                        )
                        if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                            color = if (playing) ink else colors.onSurfaceVariant)
                        if (position > 0 && duration > 0) {
                            LinearProgressIndicator(
                                progress = { if (watched) 1f else (position.toFloat() / duration).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                color = if (playing) ink else colors.primary, trackColor = ink.copy(alpha = .13f),
                                drawStopIndicator = {},
                            )
                        }
                    }
                    if (playing) Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp), tint = ink)
                }
            }
        }
    }
}
