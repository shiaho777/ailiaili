@file:app.ailiaili.core.designsystem.mochi.AdaptedFromMochi

package app.ailiaili.core.designsystem.mochi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

@Immutable
public data class M3SwitchColors(
    val checkedThumb: Color,
    val checkedTrack: Color,
    val checkedBorder: Color,
    val checkedIcon: Color,
    val uncheckedThumb: Color,
    val uncheckedTrack: Color,
    val uncheckedBorder: Color,
    val uncheckedIcon: Color,
    val disabledCheckedThumb: Color,
    val disabledCheckedTrack: Color,
    val disabledCheckedBorder: Color,
    val disabledCheckedIcon: Color,
    val disabledUncheckedThumb: Color,
    val disabledUncheckedTrack: Color,
    val disabledUncheckedBorder: Color,
    val disabledUncheckedIcon: Color,
) {
    internal fun thumb(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedThumb else disabledUncheckedThumb
        checked -> checkedThumb
        else -> uncheckedThumb
    }

    internal fun track(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedTrack else disabledUncheckedTrack
        checked -> checkedTrack
        else -> uncheckedTrack
    }

    internal fun border(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedBorder else disabledUncheckedBorder
        checked -> checkedBorder
        else -> uncheckedBorder
    }

    internal fun icon(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedIcon else disabledUncheckedIcon
        checked -> checkedIcon
        else -> uncheckedIcon
    }
}

public object M3SwitchDefaults {

    public val TrackWidth: Dp = 52.dp

    public val TrackHeight: Dp = 32.dp

    public val UncheckedThumbSize: Dp = 16.dp

    public val CheckedThumbSize: Dp = 24.dp

    public val PressedThumbSize: Dp = 28.dp

    @Deprecated("按住时改为手指处发亮，不再绘制圆形按压层")
    public val StateLayerSize: Dp = 40.dp

    public val TrackOutlineWidth: Dp = 2.dp

    public val IconSize: Dp = 16.dp

    public val TouchHeight: Dp = 44.dp

    @Composable
    public fun colors(
        checkedThumb: Color = MochiTheme.colorScheme.onPrimary,
        checkedTrack: Color = MochiTheme.colorScheme.primary,
        checkedBorder: Color = Color.Transparent,
        checkedIcon: Color = MochiTheme.colorScheme.run {

            onPrimaryContainer.readableOn(checkedThumb) ?: primary
        },
        uncheckedThumb: Color = MochiTheme.colorScheme.run {
            val track = surfaceContainerHighest

            outline.readableOn(track) ?: onSurfaceVariant.readableOn(track) ?: onSurface
        },
        uncheckedTrack: Color = MochiTheme.colorScheme.surfaceContainerHighest,
        uncheckedBorder: Color = MochiTheme.colorScheme.outline,
        uncheckedIcon: Color = MochiTheme.colorScheme.run {

            surfaceContainerHighest.readableOn(uncheckedThumb) ?: onSurface
        },
        disabledCheckedThumb: Color = MochiTheme.colorScheme.surface,
        disabledCheckedTrack: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.12f).compositeOver(MochiTheme.colorScheme.surface),
        disabledCheckedBorder: Color = Color.Transparent,
        disabledCheckedIcon: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedThumb: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedTrack: Color = MochiTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = 0.12f,
        ).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.12f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedIcon: Color = MochiTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = 0.38f,
        ).compositeOver(MochiTheme.colorScheme.surface),
    ): M3SwitchColors = remember(
        checkedThumb,
        checkedTrack,
        checkedBorder,
        checkedIcon,
        uncheckedThumb,
        uncheckedTrack,
        uncheckedBorder,
        uncheckedIcon,
        disabledCheckedThumb,
        disabledCheckedTrack,
        disabledCheckedBorder,
        disabledCheckedIcon,
        disabledUncheckedThumb,
        disabledUncheckedTrack,
        disabledUncheckedBorder,
        disabledUncheckedIcon,
    ) {
        M3SwitchColors(
            checkedThumb,
            checkedTrack,
            checkedBorder,
            checkedIcon,
            uncheckedThumb,
            uncheckedTrack,
            uncheckedBorder,
            uncheckedIcon,
            disabledCheckedThumb,
            disabledCheckedTrack,
            disabledCheckedBorder,
            disabledCheckedIcon,
            disabledUncheckedThumb,
            disabledUncheckedTrack,
            disabledUncheckedBorder,
            disabledUncheckedIcon,
        )
    }
}

private fun Color.readableOn(track: Color): Color? {
    val composited = compositeOver(track)
    return if (contrastRatio(composited, track) >= MinThumbTrackContrast) composited else null
}

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return if (l1 > l2) (l1 + 0.05f) / (l2 + 0.05f) else (l2 + 0.05f) / (l1 + 0.05f)
}

private const val MinThumbTrackContrast = 1.75f
