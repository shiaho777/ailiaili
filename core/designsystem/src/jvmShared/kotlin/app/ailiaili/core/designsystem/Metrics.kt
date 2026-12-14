package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 数据展示的统一语言。
 *
 * 所有“图标 + 数值 + 标签”的统计都走 [MetricChip] / [MetricFlow]；
 * 所有“数值 + 标签”的大数字（空间页粉丝、我的页动态数）走 [MetricStat]；
 * 视频卡底部这种轻量元信息走 [MetaRow]。
 */
enum class MetricTone {
    Neutral,
    Accent,
    Play,
    Danmaku,
    Like,
    Coin,
    Favorite,
    Online,
    Date,
}

data class MetricSpec(
    val icon: ImageVector,
    val value: String,
    val label: String = "",
    val tone: MetricTone = MetricTone.Neutral,
)

enum class MetricChipSize { Compact, Regular }

@Composable
fun metricToneColor(tone: MetricTone): Color = when (tone) {
    MetricTone.Accent -> MaterialTheme.colorScheme.primary
    MetricTone.Online -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun MetricChip(
    spec: MetricSpec,
    modifier: Modifier = Modifier,
    size: MetricChipSize = MetricChipSize.Regular,
    onClick: (() -> Unit)? = null,
) {
    val compact = size == MetricChipSize.Compact
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val clickable = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .biliPressScale(interaction)
    }
    Row(
        modifier = modifier.then(clickable).padding(
            horizontal = if (onClick == null) 1.dp else if (compact) 9.dp else 11.dp,
            vertical = if (compact) 4.dp else 6.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            modifier = Modifier.size(if (compact) 12.dp else 14.dp),
            tint = metricToneColor(spec.tone),
        )
        Text(
            text = spec.value,
            color = colors.onSurface,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        if (spec.label.isNotBlank()) {
            Text(
                text = spec.label,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetricFlow(
    metrics: List<MetricSpec>,
    modifier: Modifier = Modifier,
    size: MetricChipSize = MetricChipSize.Regular,
    onMetricClick: ((MetricSpec) -> Unit)? = null,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (size == MetricChipSize.Compact) 6.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (size == MetricChipSize.Compact) 6.dp else 8.dp),
    ) {
        metrics.forEach { spec ->
            MetricChip(
                spec = spec,
                size = size,
                onClick = if (onMetricClick == null) null else ({ onMetricClick(spec) }),
            )
        }
    }
}

@Composable
fun MetricStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val clickable = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .biliPressScale(interaction)
    }
    Column(
        modifier = modifier.then(clickable).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = label,
            modifier = Modifier.padding(top = 3.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

data class MetaSpec(
    val icon: ImageVector,
    val text: String,
    val tone: MetricTone = MetricTone.Neutral,
)

@Composable
fun MetaRow(
    items: List<MetaSpec>,
    modifier: Modifier = Modifier,
    maxItems: Int = 2,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.take(maxItems).forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = metricToneColor(item.tone),
                )
                Text(
                    text = item.text,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun BiliSectionHeader(
    title: String,
    action: String? = null,
    modifier: Modifier = Modifier,
    onAction: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!action.isNullOrBlank() && onAction != null) {
            val interaction = remember { MutableInteractionSource() }
            Text(
                text = action,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .aliControlFeedback(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onAction()
                    }
                    .biliPressScale(interaction)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}
