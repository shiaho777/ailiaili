package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

object AliColors {
    val PaleBlue = Color(0xFFE3ECFF)
    val DeepBlue = Color(0xFF12357F)
    val Ink = Color(0xFF15161A)
    val StageInk = Color(0xFFF2F2F4)
    val StageMedia = Color(0xFF08080A)
    val StagePanel = Color(0xFF16161A)
    val StageMuted = Color(0xFFB4B7BF)
}

enum class AliMaterial { Panel, Inset, Floating, Playback, Accent }

val ColorScheme.selectionSurface: Color
    get() = if (contrastRatio(onSurfaceVariant, secondaryContainer) >= 4.5f) secondaryContainer else primaryContainer

val ColorScheme.onSelectionSurface: Color
    get() = if (selectionSurface == secondaryContainer) onSecondaryContainer else onPrimaryContainer

internal fun ColorScheme.fillFor(material: AliMaterial): Color = when (material) {
    AliMaterial.Panel -> if (surface == background) surfaceContainerLow else surface
    AliMaterial.Inset -> surfaceContainer
    AliMaterial.Floating -> surfaceContainerHigh
    AliMaterial.Playback -> AliColors.StagePanel
    AliMaterial.Accent -> primaryContainer
}

@Composable
fun Modifier.aliMaterial(
    material: AliMaterial,
    shape: Shape = RectangleShape,
    elevated: Boolean = false,
    tinted: Boolean = false,
    opacity: Float = 1f,
    shadowed: Boolean = true,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .36f
    val media = material == AliMaterial.Playback
    val floating = material == AliMaterial.Floating || media
    val base = colors.fillFor(material)
    val edge = when {
        tinted && media -> aliPlaybackAccent().copy(alpha = .55f)
        tinted -> colors.primary.copy(alpha = .45f)
        media -> AliColors.StageInk.copy(alpha = .10f)
        floating -> colors.outlineVariant.copy(alpha = .28f)
        else -> Color.Transparent
    }
    val drop = if (shadowed && (elevated || floating)) Modifier.dropShadow(
        shape = shape,
        shadow = Shadow(
            radius = if (floating) 12.dp else 8.dp,
            offset = DpOffset(0.dp, if (floating) 4.dp else 2.dp),
            color = Color.Black.copy(alpha = if (dark || media) .42f else .10f),
        ),
    ) else Modifier
    return then(drop).clip(shape)
        .background(base.copy(alpha = base.alpha * opacity))
        .then(if (edge.alpha > 0f) Modifier.border(if (tinted) 1.5.dp else 1.dp, edge, shape) else Modifier)
}

@Composable
fun Modifier.aliAmbient(onMedia: Boolean = false): Modifier =
    background(if (onMedia) AliColors.StageMedia else MaterialTheme.colorScheme.background)

@Composable
fun aliPlaybackAccent(): Color {
    val colors = MaterialTheme.colorScheme
    return remember(colors) { colors.playbackAccent() }
}

internal fun ColorScheme.playbackAccent(): Color {
    val accent = if (background.luminance() < .36f) primary else inversePrimary
    return readableAccent(accent, AliColors.StagePanel, dark = true)
}

internal fun contrastRatio(first: Color, second: Color): Float {
    val a = first.luminance()
    val b = second.luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

internal fun readableAccent(accent: Color, background: Color, dark: Boolean): Color {
    if (contrastRatio(accent, background) >= 4.5f) return accent
    val fallback = if (dark) AliColors.StageInk else AliColors.Ink
    var low = 0f
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2f
        if (contrastRatio(lerp(accent, fallback, middle), background) >= 4.5f) {
            high = middle
        } else {
            low = middle
        }
    }
    val adjusted = lerp(accent, fallback, high)
    return if (contrastRatio(adjusted, background) >= 4.5f) adjusted else fallback
}
