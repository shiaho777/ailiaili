package app.ailiaili.feature.player

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.StageButton
import app.ailiaili.core.designsystem.StageValue
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.model.formatCount
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon

internal data class PlayerBattery(val percent: Int, val charging: Boolean)

internal fun playerBattery(level: Int, scale: Int, charging: Boolean): PlayerBattery? =
    if (scale > 0 && level in 0..scale) PlayerBattery(((100L * level + scale / 2) / scale).toInt(), charging) else null

@Composable
internal expect fun rememberPlayerBattery(): PlayerBattery?

@Composable
internal fun PlayerLandscapeHeader(
    title: String,
    battery: PlayerBattery?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.(showCounts: Boolean) -> Unit,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val titleSpace = minOf(96.dp * scale, maxWidth * .34f)
            val actionSpace = maxWidth - titleSpace
            val showCounts = actionSpace >= (PlayerControlSize + 48.dp * scale) * 4
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                key(title) {
                    Text(
                        title,
                        Modifier.weight(1f).padding(horizontal = 6.dp)
                            .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 450, velocity = 44.dp),
                        color = AliColors.StageInk, maxLines = 1, softWrap = false,
                        style = MaterialTheme.typography.titleMedium.copy(shadow = playerTextShadow, fontWeight = FontWeight.SemiBold),
                    )
                }
                Row(
                    Modifier.widthIn(max = actionSpace).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions(showCounts) }
            }
        }
        if (battery != null) BatteryStatus(battery)
    }
}

@Composable
internal fun PlayerCountAction(
    icon: String,
    label: String,
    count: Long?,
    showCount: Boolean,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val value = count?.let { formatCount(it).ifEmpty { "0" } }
    StageButton(
        onClick,
        Modifier.widthIn(min = PlayerControlSize).semantics {
            contentDescription = label
            selected = active
            if (!showCount && value != null) stateDescription = value
        },
        enabled = enabled,
        ink = if (active) aliPlaybackAccent() else AliColors.StageInk,
        padding = PaddingValues(horizontal = 9.dp),
        minHeight = PlayerControlSize,
    ) {
        MochiLucideIcon(icon, style = if (active) MochiIconStyle.Filled else MochiIconStyle.Outline, size = 22.dp)
        if (showCount && value != null) StageValue(
            value,
            MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", shadow = playerTextShadow),
        )
    }
}

@Composable
private fun BatteryStatus(battery: PlayerBattery) {
    val icon = when {
        battery.charging -> "battery-charging"
        battery.percent <= 5 -> "battery-exclamation-point"
        battery.percent <= 20 -> "battery-low"
        battery.percent <= 65 -> "battery-medium"
        else -> "battery-full"
    }
    val iconSize = 24.dp
    Row(
        Modifier.padding(start = 10.dp, end = (PlayerControlSize - iconSize) / 2).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AliVideoText("${battery.percent}%", color = AliColors.StageInk,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
        MochiLucideIcon(
            icon, size = iconSize, contentDescription = if (battery.charging) "充电中" else "电量",
            tint = if (!battery.charging && battery.percent <= 15) MaterialTheme.colorScheme.error else AliColors.StageInk,
        )
    }
}
