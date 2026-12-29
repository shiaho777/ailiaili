package app.ailiaili.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiBadge
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSegmentedBehavior
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor as MochiContentColor
import ui.feice.mochi.utils.MochiHapticProfile

@Composable
fun StageButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    fill: Color = Color.Transparent,
    padding: PaddingValues = PaddingValues(horizontal = 6.dp),
    minHeight: Dp = 44.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val style = MochiButtonStyle.Text
    MochiButton(
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {},
        enabled = enabled,
        style = style,
        colors = MochiButtonDefaults.colors(style).copy(
            container = fill,
            content = ink,
            disabledContent = ink.copy(alpha = .38f),
            pressedContainer = ink.copy(alpha = .16f),
            glow = Color.Transparent,
        ),
        behavior = ControlBehavior,
        contentPadding = padding,
        minHeight = minHeight,
    ) {
        CompositionLocalProvider(LocalContentColor provides MochiContentColor.current) { content() }
    }
}

@Composable
fun StageSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalContentColor provides ink) {
        MochiSurface(modifier, enabled, shape, color, ink, onClick, content)
    }
}

@Composable
fun StageOptionRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
    selected: Boolean? = null,
    checked: Boolean? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    leadingSize: Dp = 20.dp,
) {
    val fill by animateColorAsState(
        if (checked == true || selected == true) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        aliSpring(AliSpring.Snappy),
    )
    MochiListRow(
        title = label,
        subtitle = detail,
        modifier = modifier.clip(MaterialTheme.shapes.medium).background(fill),
        enabled = enabled,
        selected = selected,
        toggleableState = checked?.let { ToggleableState(it) },
        role = if (checked == null) Role.Button else Role.Checkbox,
        leading = leading,
        leadingSize = leadingSize,
        trailing = trailing,
        onClick = onClick,
    )
}

@Composable
fun stageIcon(name: String, filled: Boolean = false): ImageVector {
    val style = if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline
    return checkNotNull(rememberMochiLucideIcon(name, style)) { "未知的 Mochi Lucide 图标 $name" }
}

@Composable
fun StageGlyph(icon: ImageVector, size: Dp, color: Color = LocalContentColor.current) {
    MochiMorphIcon(icon, tint = color, size = size, blur = 0.dp)
}

@Composable
fun StageValue(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    MochiBlurText(text, modifier, color, style, maxLines = 1, overflow = TextOverflow.Ellipsis, transition = MochiBlurTransitions.Depth)
}

@Composable
fun StageDraftDot(visible: Boolean, modifier: Modifier = Modifier) {
    MochiBadge(if (visible) "" else null, modifier, color = aliPlaybackAccent())
}

@Composable
fun StageSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    MochiSegmentedControl(
        selectedIndex = selected,
        onSelect = onSelect,
        items = remember(labels) { labels.toImmutableList() },
        modifier = modifier,
        colors = MochiSegmentedDefaults.colors(
            track = colors.surfaceContainerHighest,
            thumb = colors.secondaryContainer,
            selectedContent = colors.onSecondaryContainer,
            content = colors.onSurfaceVariant,
        ),
        behavior = MochiSegmentedBehavior(
            height = 42.dp,
            segmentPadding = 6.dp,
            gel = 0f,
            trail = 0f,
            pressScale = .96f,
            hapticProfile = MochiHapticProfile.Rich,
        ),
    )
}

@Composable
fun Modifier.stagePress(
    source: MutableInteractionSource,
    shape: Shape = MaterialTheme.shapes.small,
    color: Color = MaterialTheme.colorScheme.primary,
): Modifier = mochiFocusRing(shape, color = color)
    .indication(source, mochiPressIndication(shape, overlay = color.copy(alpha = .14f), glow = Color.Transparent))

@Composable
fun StageAvatar(size: Dp, content: @Composable BoxScope.() -> Unit) {
    MochiAvatar(size = size, content = content)
}
