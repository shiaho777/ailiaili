package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.SubtitleCue
import app.ailiaili.core.model.formatClock
import kotlin.math.roundToLong

internal fun SubtitleCue.displayAt(delaySec: Double): Long =
    ((from + delaySec) * 1000).roundToLong().coerceAtLeast(0L)

internal fun transcriptIndex(cues: List<SubtitleCue>, positionMs: Long, delaySec: Double): Int {
    val match = cues.binarySearchBy(positionMs) { it.displayAt(delaySec) }
    return if (match >= 0) match else (-match - 2).coerceAtLeast(0)
}

@Composable
internal fun Transcript(
    cues: List<SubtitleCue>,
    delaySec: Double,
    position: () -> Long,
    jump: (Long) -> Unit,
    mark: ((Long, String) -> Unit)?,
    close: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filter = query.trim()
    val results = remember(cues, filter) {
        if (filter.isEmpty()) cues else cues.filter { it.text.contains(filter, ignoreCase = true) }
    }
    var current by remember(cues) { mutableIntStateOf(transcriptIndex(cues, position(), delaySec)) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = current)
    val colors = MaterialTheme.colorScheme
    AliStageDialog(
        onDismissRequest = close,
        title = { Text("查找台词") },
        text = {
            BoxWithConstraints {
                Column(Modifier.heightIn(max = (maxHeight - 68.dp).coerceIn(110.dp, 440.dp))) {
                    BiliSearchField(query, {
                        query = it
                        list.requestScrollToItem(if (it.isBlank()) current else 0)
                    }, null, "输入台词中的关键词", Modifier.fillMaxWidth(), accessibilityLabel = "搜索字幕")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("共 ${results.size} 句", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = {
                            query = ""
                            current = transcriptIndex(cues, position(), delaySec)
                            list.requestScrollToItem(current)
                        }) { Text("定位当前") }
                    }
                    if (results.isEmpty()) Text("没有匹配的台词", Modifier.padding(12.dp))
                    LazyColumn(
                        state = list, modifier = Modifier.fillMaxWidth().weight(1f, fill = false)
                            .smoothWheelScroll(list, LocalWheelSpeed.current),
                    ) {
                        itemsIndexed(results) { index, cue ->
                            val ms = cue.displayAt(delaySec)
                            val clock = formatClock(ms)
                            val source = remember { MutableInteractionSource() }
                            val active = filter.isEmpty() && index == current
                            Row(
                                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                                    .then(if (active) Modifier.background(colors.primaryContainer) else Modifier)
                                    .aliControlFeedback(source, leadingMark = true)
                                    .clickable(source, null, role = Role.Button, onClickLabel = "跳到 $clock") { jump(ms) }
                                    .heightIn(min = 48.dp).padding(start = 10.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(clock, style = MaterialTheme.typography.labelLarge,
                                    color = if (active) colors.onPrimaryContainer else colors.primary)
                                val sentence = buildAnnotatedString {
                                    append(cue.text)
                                    if (filter.isNotEmpty()) {
                                        val hit = SpanStyle(color = colors.onPrimary, background = colors.primary)
                                        var at = cue.text.indexOf(filter, ignoreCase = true)
                                        while (at >= 0) {
                                            addStyle(hit, at, at + filter.length)
                                            at = cue.text.indexOf(filter, at + filter.length, ignoreCase = true)
                                        }
                                    }
                                }
                                Text(sentence, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium,
                                    color = if (active) colors.onPrimaryContainer else colors.onSurface)
                                if (mark != null) AliStageIconButton(Icons.Filled.BookmarkAdd, "保存 $clock 的台词", { mark(ms, cue.text) })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("关闭") } },
    )
}
