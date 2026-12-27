@file:app.ailiaili.core.designsystem.mochi.AdaptedFromMochi

package app.ailiaili.core.designsystem.mochi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

@Immutable
public data class M3CheckboxColors(
    val checkedBox: Color,
    val uncheckedBox: Color,
    val disabledCheckedBox: Color,
    val disabledUncheckedBox: Color,
    val disabledIndeterminateBox: Color,
    val checkedBorder: Color,
    val uncheckedBorder: Color,
    val disabledBorder: Color,
    val disabledUncheckedBorder: Color,
    val disabledIndeterminateBorder: Color,
    val checkedCheck: Color,
    val uncheckedCheck: Color,
    val disabledCheck: Color,
) {
    internal fun box(enabled: Boolean, state: ToggleableState): Color = when {
        !enabled -> when (state) {
            ToggleableState.On -> disabledCheckedBox
            ToggleableState.Indeterminate -> disabledIndeterminateBox
            ToggleableState.Off -> disabledUncheckedBox
        }

        state == ToggleableState.Off -> uncheckedBox

        else -> checkedBox
    }

    internal fun border(enabled: Boolean, state: ToggleableState): Color = when {
        !enabled -> when (state) {
            ToggleableState.On -> disabledBorder
            ToggleableState.Indeterminate -> disabledIndeterminateBorder
            ToggleableState.Off -> disabledUncheckedBorder
        }

        state == ToggleableState.Off -> uncheckedBorder

        else -> checkedBorder
    }

    internal fun check(enabled: Boolean, state: ToggleableState): Color = when {
        !enabled -> disabledCheck
        state == ToggleableState.Off -> uncheckedCheck
        else -> checkedCheck
    }
}

public object M3CheckboxDefaults {

    public val Size: Dp = 18.dp

    public val CornerRadius: Dp = 2.dp

    public val StrokeWidth: Dp = 2.dp

    public val TouchSize: Dp = 44.dp

    @Composable
    public fun colors(
        checkedBox: Color = MochiTheme.colorScheme.primary,
        uncheckedBox: Color = Color.Transparent,
        disabledCheckedBox: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledUncheckedBox: Color = Color.Transparent,
        disabledIndeterminateBox: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        checkedBorder: Color = MochiTheme.colorScheme.primary,
        uncheckedBorder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledUncheckedBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledIndeterminateBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        checkedCheck: Color = MochiTheme.colorScheme.onPrimary,
        uncheckedCheck: Color = Color.Transparent,
        disabledCheck: Color = MochiTheme.colorScheme.surface,
    ): M3CheckboxColors = remember(
        checkedBox,
        uncheckedBox,
        disabledCheckedBox,
        disabledUncheckedBox,
        disabledIndeterminateBox,
        checkedBorder,
        uncheckedBorder,
        disabledBorder,
        disabledUncheckedBorder,
        disabledIndeterminateBorder,
        checkedCheck,
        uncheckedCheck,
        disabledCheck,
    ) {
        M3CheckboxColors(
            checkedBox,
            uncheckedBox,
            disabledCheckedBox,
            disabledUncheckedBox,
            disabledIndeterminateBox,
            checkedBorder,
            uncheckedBorder,
            disabledBorder,
            disabledUncheckedBorder,
            disabledIndeterminateBorder,
            checkedCheck,
            uncheckedCheck,
            disabledCheck,
        )
    }
}
