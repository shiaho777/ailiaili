package app.ailiaili.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun DanmakuDelayControl(delayMs: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = when {
        delayMs > 0 -> "延后 ${delayMs / 1000.0} 秒"
        delayMs < 0 -> "提前 ${-delayMs / 1000.0} 秒"
        else -> "与视频同步"
    }
    val marker by animateFloatAsState(
        targetValue = (delayMs.coerceIn(-30_000, 30_000) / 30_000f).coerceIn(-1f, 1f),
        animationSpec = aliSpring(AliSpring.Spatial),
        label = "danmaku-delay-marker",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(aliSpring(AliSpring.Gentle)) + scaleIn(aliSpring(AliSpring.Spatial), initialScale = .96f))
                    .togetherWith(
                        fadeOut(aliSpring(AliSpring.Snappy)) +
                            scaleOut(aliSpring(AliSpring.Spatial), targetScale = .96f),
                    )
            },
            label = "danmaku-delay-label",
        ) { current ->
            Text(current, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
        Box(
            Modifier.fillMaxWidth().height(18.dp).drawWithCache {
                val thickness = 3.dp.toPx()
                val radius = 4.dp.toPx()
                onDrawBehind {
                    val mid = size.width / 2f
                    val head = mid + marker * mid
                    drawLine(colors.outlineVariant, Offset(0f, center.y), Offset(size.width, center.y), thickness, StrokeCap.Round)
                    if (marker != 0f) drawLine(colors.onSurface, Offset(mid, center.y), Offset(head, center.y), thickness, StrokeCap.Round)
                    drawCircle(colors.onSurface, radius, Offset(head, center.y))
                }
            },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DelayPill("提前 0.5 秒", enabled = delayMs > -30_000) { onChange((delayMs - 500).coerceAtLeast(-30_000)) }
            DelayPill("重置", enabled = delayMs != 0) { onChange(0) }
            DelayPill("延后 0.5 秒", enabled = delayMs < 30_000) { onChange((delayMs + 500).coerceAtMost(30_000)) }
        }
    }
}

@Composable
private fun DelayPill(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .biliPressScale(interaction, .96f)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surfaceContainerHigh)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface.copy(alpha = if (enabled) 1f else .38f),
            maxLines = 1,
        )
    }
}
