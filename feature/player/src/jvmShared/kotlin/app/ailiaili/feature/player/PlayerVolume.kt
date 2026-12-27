package app.ailiaili.feature.player

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStageSeekBar
import app.ailiaili.core.designsystem.AliVideoGlyph
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.BiliMeter
import app.ailiaili.core.designsystem.BiliSlider
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.model.DesktopShortcut
import kotlin.math.roundToInt

internal const val PlayerVolumeStep = 5

internal fun playerVolumePercent(volume: Float): Int =
    (volume.takeIf { it.isFinite() } ?: .8f).coerceIn(0f, 1f).times(100).roundToInt()

internal class PlayerVolumeWheel {
    private var remainder = 0f
    private var steppingSpeed = false
    private var lastEvent: Long? = null
    private var lastStep: Long? = null
    private var direction = 0

    fun scroll(delta: Float, steppingSpeed: Boolean, atMs: Long): Int {
        if (!delta.isFinite() || delta == 0f) return 0
        val sign = if (delta > 0) 1 else -1
        if (steppingSpeed != this.steppingSpeed || sign != direction ||
            lastEvent?.let { atMs - it !in 0..180 } == true
        ) reset()
        this.steppingSpeed = steppingSpeed
        direction = sign
        lastEvent = atMs
        if (!steppingSpeed && lastStep?.let { atMs - it < 75 } == true) return 0
        remainder += if (steppingSpeed) delta else delta.coerceIn(-1f, 1f)
        val notches = remainder.toInt()
        remainder -= notches
        if (notches != 0) lastStep = atMs
        return notches
    }

    fun reset() {
        lastEvent = null
        lastStep = null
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
) {
    Box {
        Row(
            modifier = if (inline) Modifier.width(182.dp).focusGroup() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerShortcutButton(
                volumeIcon(percent),
                if (percent == 0) "解除静音" else "静音",
                DesktopShortcut.Mute,
                onMute,
                modifier = Modifier.semantics { stateDescription = "$percent%" },
                overVideo = true,
            )
            if (inline) {
                VolumeSlider(percent, onVolumeChange, sliderInteraction, overVideo = true)
                VolumePercent(percent)
            } else {
                PlayerControlLabel(
                    "$percent%", { onMenuOpen(!menuOpen) }, active = menuOpen, minWidth = 44.dp,
                    hint = "调节音量", compact = true,
                )
            }
        }
        if (!inline) {
            AliStageMenu(expanded = menuOpen, onDismissRequest = { onMenuOpen(false) }, alignStart = true) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VolumeSlider(percent, onVolumeChange, sliderInteraction)
                    VolumePercent(percent, overVideo = false)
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
    overVideo: Boolean = false,
) {
    val change = { fraction: Float -> onVolumeChange(playerVolumePercent(fraction)) }
    val track = Modifier.width(94.dp).height(44.dp)
        .semantics {
            contentDescription = "音量"
            stateDescription = "$percent%"
        }.playerSliderMouse(interaction, change)
    if (overVideo) {
        AliStageSeekBar(percent / 100f, change, {}, track, interactionSource = interaction)
    } else {
        BiliSlider(percent / 100f, change, 0f..1f, {}, track)
    }
}

@Composable
private fun VolumePercent(percent: Int, overVideo: Boolean = true) {
    Text(
        "$percent%",
        modifier = Modifier.padding(start = 4.dp).widthIn(min = 36.dp),
        maxLines = 1,
        color = if (overVideo) AliColors.StageInk else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
    )
}

@Composable
internal fun PlayerVolumeFeedback(percent: Int, modifier: Modifier = Modifier) {
    val accent = aliPlaybackAccent()
    Row(
        modifier.height(44.dp).semantics(mergeDescendants = true) { stateDescription = "音量 $percent%" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AliVideoGlyph(volumeIcon(percent), Modifier.size(22.dp))
        BiliMeter(
            percent / 100f,
            Modifier.width(92.dp).height(6.dp),
            color = accent,
            trackColor = Color.White.copy(alpha = .36f),
        )
        AliVideoText("$percent%", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
    }
}
