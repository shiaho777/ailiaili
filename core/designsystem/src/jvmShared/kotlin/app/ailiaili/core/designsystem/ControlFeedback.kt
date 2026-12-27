package app.ailiaili.core.designsystem

import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.interaction.MutableInteractionSource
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
        val overlay = press * .10f + hover * .08f * (1f - press)
        if (overlay > 0f) drawRect(ink.copy(alpha = overlay))
        if (keyboardFocus) {
            val inset = 4.dp.toPx()
            val halfLength = 9.dp.toPx()
            val markCenter = if (leadingMark) {
                Offset(if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset, center.y)
            } else {
                Offset(center.x, size.height - inset)
            }
            val delta = if (leadingMark) Offset(0f, halfLength) else Offset(halfLength, 0f)
            drawLine(focusColor, markCenter - delta, markCenter + delta, 3.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
fun Modifier.browsePress(
    interaction: MutableInteractionSource,
    shape: Shape = MaterialTheme.shapes.large,
): Modifier {
    val hovered by interaction.collectIsHoveredAsState()
    val overlay by animateColorAsState(
        if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = .07f) else Color.Transparent,
        aliSpring(AliSpring.Snappy),
    )
    val motion = if (mochiReduceMotion()) this else mochiPressDeform(scale = .985f, follow = 0.dp)
    return motion.stagePress(interaction, shape).drawWithContent {
        drawContent()
        if (overlay.alpha > 0f) drawOutline(shape.createOutline(size, layoutDirection, this), overlay)
    }
}
