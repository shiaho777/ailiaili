package app.ailiaili.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBadge
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape

@Composable
fun BiliMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean? = null,
    showCheck: Boolean = false,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val active = selected == true
    val ink = when {
        destructive -> colors.error
        active -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    val fill by animateColorAsState(
        if (active) colors.secondaryContainer else Color.Transparent,
        aliSpring(AliSpring.Snappy),
    )
    CompositionLocalProvider(LocalContentColor provides ink) {
        MochiListRow(
            title = text,
            modifier = modifier.fillMaxWidth().padding(vertical = 1.dp).clip(MaterialTheme.shapes.large).background(fill),
            onClick = onClick,
            leading = leadingIcon,
            trailing = trailingIcon,
            enabled = enabled,
            checked = showCheck && active,
            selected = selected,
            role = Role.Button,
            destructive = destructive,
        )
    }
}

@Composable
fun BiliToastHost(message: String?, onFinished: (String) -> Unit) {
    val state = rememberMochiToastState()
    LaunchedEffect(message) {
        if (message != null) {
            state.enqueue(message, durationMillis = 1800)
            onFinished(message)
        }
    }
    MochiToastHost(state, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
fun BiliSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val state = rememberMochiToastState()
    val data = hostState.currentSnackbarData
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(data) {
        if (data == null) return@LaunchedEffect
        val visuals = data.visuals
        val timeout = when (visuals.duration) {
            SnackbarDuration.Short -> 4000L
            SnackbarDuration.Long -> 10000L
            SnackbarDuration.Indefinite -> Long.MAX_VALUE
        }
        val duration = accessibility?.calculateRecommendedTimeoutMillis(
            timeout, containsIcons = false, containsText = true, containsControls = visuals.actionLabel != null,
        ) ?: timeout
        state.enqueue(visuals.message, visuals.actionLabel, durationMillis = duration,
            onClick = if (visuals.actionLabel == null) null else data::performAction)
        data.dismiss()
    }
    Box(modifier) { MochiToastHost(state, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
}

@Composable
fun BiliMeter(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    MochiWavyProgressBar(
        progress = progress.coerceIn(0f, 1f),
        modifier = modifier,
        active = false,
        color = color,
        trackColor = trackColor,
        strokeWidth = 3.dp,
        amplitude = 0.dp,
        gap = 2.dp,
    )
}

@Composable
fun BiliSendButton(
    enabled: Boolean,
    busy: Boolean,
    onSend: () -> Unit,
    label: String = "发送",
    busyLabel: String = "正在发送",
) {
    val colors = MaterialTheme.colorScheme
    val ready = enabled && !busy
    val fill by animateColorAsState(
        if (ready || busy) colors.primary else colors.surfaceContainerHighest,
        aliSpring(AliSpring.Snappy),
    )
    val ink = if (ready || busy) colors.onPrimary else colors.onSurfaceVariant.copy(alpha = .6f)
    val style = MochiButtonStyle.Filled
    MochiIconButton(
        onClick = onSend,
        enabled = ready,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = if (busy) busyLabel else label },
        size = 48.dp,
        style = style,
        colors = MochiButtonDefaults.colors(style).copy(
            container = fill, disabledContainer = fill, content = ink, disabledContent = ink, glow = Color.Transparent,
        ),
        behavior = ControlBehavior,
    ) {
        StageSwap(busy, alignment = Alignment.Center) { sending ->
            if (sending) BiliBusyIndicator(Modifier.size(20.dp), ink)
            else StageGlyph(Icons.AutoMirrored.Filled.Send, 19.dp, ink)
        }
    }
}

@Composable
fun biliControlShape(
    interaction: InteractionSource,
    selected: Boolean = false,
    resting: Dp = 12.dp,
): Shape {
    val pressed by interaction.collectIsPressedAsState()
    return rememberMochiAnimatedCornerShape(when {
        pressed -> 8.dp
        selected -> 22.dp
        else -> resting
    })
}

@Composable
fun Modifier.biliSelection(interaction: InteractionSource, selected: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        if (selected) colors.primaryContainer else colors.surfaceContainer,
        aliSpring(AliSpring.Snappy),
    )
    return biliPressScale(interaction, .98f).clip(biliControlShape(interaction, selected)).background(fill)
}

@Composable
fun Modifier.biliAction(onClickLabel: String, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return biliPressScale(source).clip(MaterialTheme.shapes.small).aliControlFeedback(source)
        .clickable(source, null, enabled = enabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
}

@Composable
fun BiliStatusDot(visible: Boolean) {
    MochiBadge(if (visible) "" else null, color = MaterialTheme.colorScheme.primary)
}
