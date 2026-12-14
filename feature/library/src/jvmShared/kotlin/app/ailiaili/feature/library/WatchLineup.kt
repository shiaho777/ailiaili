package app.ailiaili.feature.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlin.math.abs

internal fun timeBudget(text: String, now: LocalTime): Int? {
    text.toIntOrNull()?.let { return it.takeIf { n -> n in 1..180 } }
    val parts = text.replace('：', ':').split(':')
    if (parts.size != 2 || parts[1].length != 2) return null
    val hour = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val minute = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    val seconds = (hour * 3600 + minute * 60 - now.toSecondOfDay()).mod(86400)
    return (seconds / 60).takeIf { it in 1..180 }
}

@Composable
private fun WatchTimeDialog(minutes: Int, close: () -> Unit, choose: (Int) -> Unit) {
    var text by remember { mutableStateOf(minutes.toString()) }
    val now by produceState(LocalTime.now()) {
        while (true) { delay(1000); value = LocalTime.now() }
    }
    val budget = timeBudget(text, now)
    AliStageDialog(
        onDismissRequest = close, title = { Text("有多少时间？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { if (it.length <= 5) text = it }, Modifier.fillMaxWidth(),
                    label = { Text("分钟数或结束时间") }, singleLine = true, isError = budget == null)
                Text("输入 1–180 分钟，或输入 22:30 这样的时间。", style = MaterialTheme.typography.bodySmall)
                if (budget != null) Text("本次按 $budget 分钟搭配", color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = { TextButton({ budget?.let(choose) }, enabled = budget != null) { Text("确定") } },
        dismissButton = { TextButton(close) { Text("取消") } },
    )
}

@Composable
internal fun WatchLineupPanel(
    mix: WatchMix, plan: WatchLineup, change: (WatchMix) -> Unit, start: (List<VideoItem>) -> Unit,
    modifier: Modifier = Modifier, replace: (WatchMix) -> Unit = change, close: (() -> Unit)? = null,
) {
    val list = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val presets = listOf(10, 20, 30, 45, 60)
    var custom by remember { mutableStateOf(false) }
    if (custom) WatchTimeDialog(mix.minutes, { custom = false }) {
        change(mix.copy(minutes = it))
        custom = false
    }
    val suggestions = plan.videos.filterNot { it.stableKey in mix.fixed }
    val action = if (plan.remaining < 0 || plan.unknown) "仍然播放" else "播放片单"
    Column(modifier.testTag("later-lineup"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("这次看", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (mix.fixed.isNotEmpty()) TextButton({ change(mix.copy(fixed = emptyList(), skipped = emptySet())) }) { Text("清除手选") }
            AliStageIconButton(Icons.Filled.EditCalendar, "自定义可用时间", { custom = true })
            if (close != null) AliStageIconButton(Icons.Filled.Close, "收起片单", close)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().smoothWheelScroll(list, LocalWheelSpeed.current).testTag("later-plan-list"),
            state = list, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                AliStageTabs(presets.map { "$it 分" }, presets.indexOf(mix.minutes),
                    { change(mix.copy(minutes = presets[it])) }, Modifier.fillMaxWidth(), drag = AliTabDrag.None)
                WatchTimeSummary(plan)
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BiliFilterChip(mix.fill, { change(mix.copy(fill = !mix.fill)) }, { Text("自动补齐") })
                    Spacer(Modifier.weight(1f))
                    if (mix.skipped.isNotEmpty()) TextButton({ change(mix.copy(skipped = emptySet())) }) { Text("重置排除") }
                    if (suggestions.isNotEmpty()) TextButton({
                        replace(mix.copy(skipped = mix.skipped + suggestions.map { it.stableKey }))
                    }) { Text("换一组") }
                }
            }
            if (plan.videos.isEmpty()) item {
                val message = when {
                    !mix.fill -> "点视频旁的 ＋，按选择顺序加入。"
                    mix.skipped.isNotEmpty() -> "已换过所有合适的视频，重置排除后可重新搭配。"
                    else -> "当前结果没有适合这段时间的视频。可增加时间，或点 ＋ 手选。"
                }
                Text(message, Modifier.padding(10.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            itemsIndexed(plan.videos, key = { _, item -> item.stableKey }) { index, video ->
                val manual = video.stableKey in mix.fixed
                val time = if (video.durationSec > 0) formatClock(video.watchSeconds(plan.speed) * 1000L) else "时长未知"
                val interaction = remember { MutableInteractionSource() }
                Row(Modifier.fillMaxWidth().animateItem().clip(MaterialTheme.shapes.small)
                    .aliControlFeedback(interaction, leadingMark = true)
                    .clickable(interactionSource = interaction, indication = null, onClickLabel = "从这里播放") {
                        start(plan.videos.drop(index))
                    }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(26.dp).background(if (manual) colors.primary else colors.surfaceContainerHighest, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = if (manual) colors.onPrimary else colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(video.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOf(if (manual) "手选" else "推荐", time, video.author).filter(String::isNotBlank).joinToString(" · "),
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (!manual) {
                        AliStageIconButton(Icons.Filled.LockOpen, "保留${video.title}", { change(mix.toggle(video.stableKey)) })
                    } else if (index > 0) {
                        AliStageIconButton(Icons.Filled.ArrowUpward, "上移${video.title}", {
                            val keys = mix.fixed.toMutableList()
                            val i = keys.indexOf(video.stableKey)
                            val before = keys.indexOf(plan.videos[index - 1].stableKey)
                            keys.add(before, keys.removeAt(i))
                            change(mix.copy(fixed = keys))
                        })
                    }
                    AliStageIconButton(Icons.Filled.Close, "临时排除${video.title}", { change(mix.exclude(video.stableKey)) })
                }
            }
        }
        if (plan.videos.isNotEmpty()) {
            Text(when {
                !plan.autoPlay && plan.videos.size > 1 -> "自动连播已关闭，可在播放器中手动切换。"
                mix.fill -> "手选优先，从筛选结果补齐。播完片单即停。"
                else -> "只播放手选视频，播完片单即停。"
            }, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        BiliPrimaryButton({ start(plan.videos) }, enabled = plan.videos.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PlayArrow, null, Modifier.size(19.dp))
            Spacer(Modifier.width(6.dp))
            Text(action)
        }
    }
}

@Composable
private fun WatchTimeSummary(plan: WatchLineup) {
    val colors = MaterialTheme.colorScheme
    val now by produceState(LocalTime.now()) {
        while (true) { delay(15000); value = LocalTime.now() }
    }
    val end = now.plusSeconds(plan.seconds.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))
    val left = formatClock(abs(plan.remaining) * 1000L)
    val status = when {
        plan.unknown -> "含未知时长"
        plan.remaining < 0 -> "超出 $left"
        plan.remaining == 0 -> "刚好排满"
        else -> "余 $left"
    }
    val accent = if (plan.remaining < 0) colors.error else colors.primary
    Column(Modifier.fillMaxWidth().aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${plan.videos.size} 条 · ${formatClock(plan.seconds * 1000L)}", Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(status, color = accent, style = MaterialTheme.typography.labelMedium)
        }
        Canvas(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(colors.surfaceContainerHighest)) {
            val unit = size.width / maxOf(plan.minutes * 60, plan.seconds)
            var leftPx = 0f
            plan.videos.forEachIndexed { index, video ->
                val gapSeconds = if (index > 0 && plan.autoPlay) app.ailiaili.core.model.QUEUE_COUNTDOWN_SECONDS else 0
                val width = (video.watchSeconds(plan.speed) + gapSeconds) * unit
                val gap = if (index == 0) 0f else minOf(2.dp.toPx(), width / 3)
                drawRect(if (index % 2 == 0) accent else accent.copy(alpha = .62f), Offset(leftPx + gap, 0f), Size(width - gap, size.height))
                leftPx += width
            }
        }
        val hint = if (plan.seconds > 0 && !plan.unknown) " · 预计 $end 看完" else ""
        Text("${plan.minutes} 分钟 · ${plan.speed}×$hint", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
