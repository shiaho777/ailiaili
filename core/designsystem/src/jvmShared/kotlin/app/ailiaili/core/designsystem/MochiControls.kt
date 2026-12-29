package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonBehavior
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiTooltip
import ui.feice.mochi.basic.MochiVerticalDivider
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.MochiWavyProgressRing
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.theme.LocalContentColor as MochiContentColor

internal val ControlBehavior = MochiButtonBehavior(
    pressScale = .96f,
    follow = 0.dp,
    cancelSlop = 8.dp,
    yieldToScroll = true,
)

@Composable
fun stageIcon(name: String, filled: Boolean = false): ImageVector {
    val style = if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline
    val key = if (LocalLayoutDirection.current == LayoutDirection.Rtl) when (name) {
        "arrow-left" -> "arrow-right"
        "arrow-right" -> "arrow-left"
        "chevron-left" -> "chevron-right"
        "chevron-right" -> "chevron-left"
        "reply" -> "forward"
        "forward" -> "reply"
        "undo-2" -> "redo-2"
        else -> name
    } else name
    return checkNotNull(rememberMochiLucideIcon(key, style)) { "未知的 Mochi Lucide 图标 $key" }
}

@Composable
fun BiliTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp),
    content: @Composable RowScope.() -> Unit,
) = ActionButton(MochiButtonStyle.Text, onClick, modifier, enabled, contentPadding, content)

@Composable
fun BiliTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    content: @Composable RowScope.() -> Unit,
) = ActionButton(MochiButtonStyle.Tonal, onClick, modifier, enabled, contentPadding, content)

@Composable
fun BiliPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp),
    content: @Composable RowScope.() -> Unit,
) {
    ActionButton(MochiButtonStyle.Filled, onClick, modifier, enabled, contentPadding, content)
}

@Composable
internal fun ActionButton(
    style: MochiButtonStyle,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    padding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MochiButtonDefaults.colors(style)
    MochiButton(
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {},
        enabled = enabled,
        style = style,
        colors = colors.copy(glow = Color.Transparent, pressedContainer = colors.content.copy(alpha = .10f)),
        minHeight = if (style == MochiButtonStyle.Text) 40.dp else 44.dp,
        behavior = ControlBehavior,
        contentPadding = padding,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MochiContentColor.current,
            LocalTextStyle provides MaterialTheme.typography.labelLarge,
        ) { content() }
    }
}

@Composable
fun BiliTaskProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    active: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    MochiWavyProgressBar(
        progress = progress?.coerceIn(0f, 1f),
        modifier = modifier,
        active = active,
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

@Composable
fun BiliTaskProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit,
) {
    MochiWavyProgressRing(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeWidth = 4.dp,
        amplitude = 1.dp,
        content = content,
    )
}

@Composable
fun BiliSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
) {
    MochiMaterialTheme(useMochiControls = false) {
        MochiSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}

@Composable
fun BiliCounter(value: Int, suffix: String, modifier: Modifier = Modifier) {
    MochiCounterText(value.toLong(), modifier, MaterialTheme.colorScheme.primary, MaterialTheme.typography.labelLarge) { "$it$suffix" }
}

@Composable
fun BiliTooltip(text: String, content: @Composable () -> Unit) {
    MochiTooltip(text, content = content)
}

@Composable
fun BiliHorizontalDivider(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.outlineVariant) {
    MochiHorizontalDivider(modifier, color = color)
}

@Composable
fun BiliVerticalDivider(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.outlineVariant) {
    MochiVerticalDivider(modifier, color = color)
}
