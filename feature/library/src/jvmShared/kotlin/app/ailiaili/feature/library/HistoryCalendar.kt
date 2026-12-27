package app.ailiaili.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun HistoryCalendar(
    days: Map<String, Int>, today: LocalDate, selected: String, oldest: String?, more: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val current = YearMonth.from(today)
    var monthKey by rememberSaveable(selected) {
        mutableStateOf(if (selected.isEmpty()) current.toString() else selected.take(7))
    }
    val month = YearMonth.parse(monthKey)
    val first = month.atDay(1).dayOfWeek.value - 1
    val last = first + month.lengthOfMonth()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${month.year} 年 ${month.monthValue} 月", Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            AliStageIconButton(Icons.Filled.ChevronLeft, "上个月", { monthKey = month.minusMonths(1).toString() })
            AliStageIconButton(Icons.Filled.ChevronRight, "下个月", { monthKey = month.plusMonths(1).toString() },
                enabled = month < current)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            for (label in "一二三四五六日") Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(label.toString(), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        repeat((last + 6) / 7) { line ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val index = line * 7 + column
                    if (index !in first until last) Spacer(Modifier.weight(1f)) else {
                        val date = month.atDay(index - first + 1)
                        val key = date.toString()
                        val count = days[key] ?: 0
                        val active = selected == key
                        val interaction = remember { MutableInteractionSource() }
                        val ink = when {
                            active -> colors.onPrimary
                            date > today -> colors.onSurface.copy(alpha = .32f)
                            count > 0 -> colors.primary
                            else -> colors.onSurfaceVariant
                        }
                        val detail = when {
                            date > today -> "未来日期"
                            count > 0 -> "已加载 $count 条"
                            more && (oldest == null || key <= oldest) -> "可加载更早记录"
                            else -> "无匹配记录"
                        }
                        Box(Modifier.weight(1f).height(37.dp)
                            .semantics { contentDescription = "$key，$detail" }
                            .clip(MaterialTheme.shapes.small).aliControlFeedback(interaction, leadingMark = true)
                            .clickable(interactionSource = interaction, indication = null, enabled = date <= today, role = Role.Button) {
                                onSelect(if (active) "" else key)
                            }, contentAlignment = Alignment.Center) {
                            val style = when {
                                active -> Modifier.background(colors.primary, CircleShape)
                                date == today -> Modifier.border(1.dp, colors.primary, CircleShape)
                                count > 0 -> Modifier.background(colors.primaryContainer, CircleShape)
                                else -> Modifier
                            }
                            Box(Modifier.size(30.dp).then(style), contentAlignment = Alignment.Center) {
                                Text(date.dayOfMonth.toString(), color = ink, style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (count > 0 || active) FontWeight.Bold else FontWeight.Normal)
                                if (count > 0) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                                    .size(3.dp).background(ink, CircleShape))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BiliTextButton({ monthKey = current.toString(); onSelect(today.toString()) }) { Text("今天") }
            Spacer(Modifier.weight(1f))
            BiliTextButton({ monthKey = current.toString(); onSelect("") }, enabled = selected.isNotEmpty() || month != current) {
                Text("全部日期")
            }
        }
    }
}

@Composable
internal fun HistoryFilterList(counts: Map<HistoryFilter, Int>, active: HistoryFilter, select: (HistoryFilter) -> Unit) {
    val colors = MaterialTheme.colorScheme
    counts.forEach { (filter, count) ->
        val selected = active == filter
        val icon = when (filter) {
            HistoryFilter.All -> Icons.Filled.History
            HistoryFilter.Watching -> Icons.Filled.PlayCircleOutline
            HistoryFilter.Short -> Icons.Filled.Timer
            HistoryFilter.Finished -> Icons.Filled.TaskAlt
            HistoryFilter.Noted -> Icons.Filled.Bookmarks
            HistoryFilter.Live -> Icons.Filled.Sensors
        }
        val ink = if (selected) colors.onPrimaryContainer else colors.onSurface
        val interaction = remember { MutableInteractionSource() }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(MaterialTheme.shapes.medium)
                .then(if (selected) Modifier.background(colors.primaryContainer) else Modifier)
                .aliControlFeedback(interaction, leadingMark = true)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button) { select(filter) }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, null, Modifier.size(19.dp), tint = ink)
            Text(filter.label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = ink)
            Text(count.toString(), style = MaterialTheme.typography.labelMedium,
                color = if (selected) ink else colors.onSurfaceVariant)
        }
    }
}
