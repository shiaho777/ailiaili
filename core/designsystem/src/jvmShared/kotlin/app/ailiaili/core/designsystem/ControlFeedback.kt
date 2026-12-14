package app.ailiaili.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun InteractionSource.hasKeyboardFocus(): Boolean {
    val focused by collectIsFocusedAsState()
    return focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
}

@Composable
fun Modifier.aliControlFeedback(
    interaction: InteractionSource,
    leadingMark: Boolean = false,
    focusColor: Color = MaterialTheme.colorScheme.primary,
    surfaceFeedback: Boolean = true,
): Modifier {
    val keyboardFocus = interaction.hasKeyboardFocus()
    val hovered = if (surfaceFeedback) interaction.collectIsHoveredAsState() else null
    val pressed = if (surfaceFeedback) interaction.collectIsPressedAsState() else null
    val ink = MaterialTheme.colorScheme.onSurface
    val isPressed = pressed?.value == true
    val press by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = aliSpring(if (isPressed) AliSpring.Snappy else AliSpring.Spatial),
        label = "ali-press",
    )
    val hover by animateFloatAsState(
        targetValue = if (hovered?.value == true) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Gentle),
        label = "ali-hover",
    )
    return drawWithContent {
        drawContent()
        val overlay = press * .10f + hover * .045f * (1f - press)
        if (overlay > 0f) drawRect(ink.copy(alpha = overlay))
        if (keyboardFocus) {
            val inset = 4.dp.toPx()
            val halfLength = 7.dp.toPx()
            val markCenter = if (leadingMark) {
                Offset(if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset, center.y)
            } else {
                Offset(center.x, size.height - inset)
            }
            val delta = if (leadingMark) Offset(0f, halfLength) else Offset(halfLength, 0f)
            drawLine(focusColor, markCenter - delta, markCenter + delta, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}
