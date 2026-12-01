package app.ailiaili.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStageSeekBar
import kotlin.math.roundToInt

internal const val PlayerVolumeStep = 5

internal fun playerVolumePercent(volume: Float): Int =
    (volume.takeIf { it.isFinite() } ?: .8f).coerceIn(0f, 1f).times(100).roundToInt()

internal class PlayerVolumeWheel {
    private var remainder = 0f
    private var steppingSpeed = false

    fun scroll(delta: Float, steppingSpeed: Boolean): Int {
        if (!delta.isFinite() || delta == 0f) return 0
        if (steppingSpeed != this.steppingSpeed || delta * remainder < 0f) reset()
        this.steppingSpeed = steppingSpeed
        remainder += delta
        val notches = remainder.toInt()
        remainder -= notches
        return notches
    }

    fun reset() {
        remainder = 0f
    }
}

private fun volumeIcon(percent: Int) = when {
    percent == 0 -> Icons.AutoMirrored.Filled.VolumeOff
    percent < 50 -> Icons.AutoMirrored.Filled.VolumeDown
    else -> Icons.AutoMirrored.Filled.VolumeUp
}

@Composable
internal fun PlayerVolumeControl(
    percent: Int,
    inline: Boolean,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    onMute: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    sliderInteraction: MutableInteractionSource,
    reducedMotion: Boolean,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val dragging by sliderInteraction.collectIsDraggedAsState()
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val showSlider = inline && (hovered || dragging || focused && keyboard)
    Box {
        Row(
            modifier = if (inline) {
                Modifier.widthIn(min = 56.dp).hoverable(hover)
                    .onFocusChanged { focused = it.hasFocus }.focusGroup()
            } else {
                Modifier
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AliStageIconButton(
                volumeIcon(percent),
                if (percent == 0) "解除静音" else "静音",
                onMute,
                modifier = Modifier.semantics { stateDescription = "$percent%" },
                overVideo = true,
            )
            if (inline) {
                AnimatedVisibility(
                    visible = showSlider,
                    enter = if (reducedMotion) EnterTransition.None else
                        expandHorizontally(animationSpec = tween(150), expandFrom = Alignment.Start),
                    exit = if (reducedMotion) ExitTransition.None else
                        shrinkHorizontally(animationSpec = tween(150), shrinkTowards = Alignment.Start),
                ) {
                    VolumeSlider(percent, onVolumeChange, sliderInteraction, inline = true)
                }
            } else {
                AliStageIconButton(
                    Icons.Filled.ExpandMore,
                    "调节音量",
                    { onMenuOpen(!menuOpen) },
                    modifier = Modifier.size(36.dp),
                    selected = menuOpen,
                    overVideo = true,
                )
            }
        }
        if (!inline) {
            AliStageMenu(expanded = menuOpen, onDismissRequest = { onMenuOpen(false) }) {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    VolumeSlider(percent, onVolumeChange, sliderInteraction, inline = false)
                }
            }
        }
    }
}

@Composable
private fun VolumeSlider(
    percent: Int,
    onVolumeChange: (Int) -> Unit,
    interaction: MutableInteractionSource,
    inline: Boolean,
) {
    var preview by remember { mutableStateOf<Int?>(null) }
    val dragging by interaction.collectIsDraggedAsState()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AliStageSeekBar(
            value = percent / 100f,
            onValueChange = { onVolumeChange(playerVolumePercent(it)) },
            onValueChangeFinished = {},
            interactionSource = interaction,
            onMedia = inline,
            modifier = Modifier.width(if (inline) 94.dp else 136.dp).height(44.dp)
                .semantics {
                    contentDescription = "音量"
                    stateDescription = "$percent%"
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Enter -> {
                                    val mouse = event.changes.firstOrNull { it.type == PointerType.Mouse }
                                    if (mouse != null) {
                                        val inset = 10.dp.toPx()
                                        preview = playerVolumePercent(
                                            (mouse.position.x - inset) / (size.width - 2 * inset).coerceAtLeast(1f),
                                        )
                                    }
                                }
                                PointerEventType.Exit -> preview = null
                            }
                        }
                    }
                },
        )
        val text = if (dragging) percent else preview ?: percent
        Text(
            "$text%",
            modifier = Modifier.width(36.dp),
            color = if (inline) AliColors.StageInk else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
internal fun PlayerVolumeFeedback(percent: Int, visible: Boolean, reducedMotion: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(120)),
        exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(220)),
    ) {
        Row(
            Modifier.background(AliColors.StageMedia.copy(alpha = .75f), MaterialTheme.shapes.medium)
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .semantics { stateDescription = "音量 $percent%" },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(volumeIcon(percent), null, modifier = Modifier.size(18.dp), tint = AliColors.StageInk)
            Text("$percent%", color = AliColors.StageInk, style = MaterialTheme.typography.labelLarge)
        }
    }
}
