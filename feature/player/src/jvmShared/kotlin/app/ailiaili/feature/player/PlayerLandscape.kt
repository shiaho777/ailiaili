package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.StageButton
import app.ailiaili.core.designsystem.StageGlyph
import app.ailiaili.core.designsystem.StageValue
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.model.formatCount

internal data class PlayerBattery(val percent: Int, val charging: Boolean)

internal fun playerBattery(level: Int, scale: Int, charging: Boolean): PlayerBattery? =
    if (scale > 0 && level in 0..scale) PlayerBattery(((100L * level + scale / 2) / scale).toInt(), charging) else null

@Composable
internal expect fun rememberPlayerBattery(): PlayerBattery?

private val headerShadow = Shadow(Color.Black, Offset(0f, 1f), 4f)

@Composable
internal fun PlayerLandscapeHeader(
    title: String,
    battery: PlayerBattery?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val titleSpace = 84.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
        val actionsWidth = (maxWidth - 68.dp - titleSpace).coerceAtLeast(maxWidth * .45f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            key(title) {
                Text(
                    title,
                    Modifier.weight(1f).padding(horizontal = 6.dp)
                        .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 450, velocity = 44.dp),
                    color = AliColors.StageInk, maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.titleMedium.copy(shadow = headerShadow, fontWeight = FontWeight.SemiBold),
                )
            }
            Row(
                Modifier.widthIn(max = actionsWidth)
                    .padding(horizontal = 4.dp)
                    .background(AliColors.StagePanel.copy(alpha = .55f), MaterialTheme.shapes.large)
                    .clip(MaterialTheme.shapes.large)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
            if (battery != null) BatteryStatus(battery)
        }
    }
}

@Composable
internal fun PlayerCountAction(
    icon: ImageVector,
    label: String,
    count: Long?,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val accent = aliPlaybackAccent()
    val ink = if (active) accent else AliColors.StageInk
    StageButton(
        onClick,
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics {
            contentDescription = label
            selected = active
        },
        enabled = enabled,
        ink = ink,
        fill = if (active) accent.copy(alpha = .18f) else Color.Transparent,
        padding = PaddingValues(horizontal = 8.dp),
    ) {
        StageGlyph(icon, 19.dp)
        if (count != null) StageValue(
            formatCount(count).ifEmpty { "0" },
            MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            Modifier.padding(start = 5.dp),
        )
    }
}

@Composable
private fun BatteryStatus(battery: PlayerBattery) {
    val icon = when {
        battery.charging -> Icons.Rounded.BatteryChargingFull
        battery.percent <= 5 -> Icons.Rounded.BatteryAlert
        battery.percent <= 15 -> Icons.Rounded.Battery1Bar
        battery.percent <= 30 -> Icons.Rounded.Battery2Bar
        battery.percent <= 45 -> Icons.Rounded.Battery3Bar
        battery.percent <= 60 -> Icons.Rounded.Battery4Bar
        battery.percent <= 75 -> Icons.Rounded.Battery5Bar
        battery.percent <= 90 -> Icons.Rounded.Battery6Bar
        else -> Icons.Rounded.BatteryFull
    }
    val ink = when {
        battery.charging -> Color(0xFFA3E4BC)
        battery.percent <= 15 -> Color(0xFFFFACA0)
        else -> AliColors.StageInk
    }
    Row(Modifier.padding(horizontal = 6.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, if (battery.charging) "充电中" else "电量",
            Modifier.size(18.dp).playerTopContrast(icon, 18.dp), tint = ink)
        AliVideoText("${battery.percent}%", color = AliColors.StageInk,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
    }
}
