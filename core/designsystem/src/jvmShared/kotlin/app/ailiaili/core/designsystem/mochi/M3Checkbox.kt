@file:app.ailiaili.core.designsystem.mochi.AdaptedFromMochi

package app.ailiaili.core.designsystem.mochi

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.floor
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.glow.mochiPressIndication
import app.ailiaili.core.designsystem.mochi.parts.G2OutlineCache
import app.ailiaili.core.designsystem.mochi.parts.M3ColorSpring
import app.ailiaili.core.designsystem.mochi.parts.M3EmphasizedAccelerateEasing
import app.ailiaili.core.designsystem.mochi.parts.M3EmphasizedDecelerateEasing
import app.ailiaili.core.designsystem.mochi.parts.M3StandardEasing
import app.ailiaili.core.designsystem.mochi.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.utils.rememberMochiHaptics

@Composable
public fun M3Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3CheckboxColors = M3CheckboxDefaults.colors(),
) {
    M3CheckboxImpl(
        state = ToggleableState(checked),
        onClick = if (onCheckedChange != null) ({ onCheckedChange(!checked) }) else null,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    )
}

@Composable
public fun M3TriStateCheckbox(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3CheckboxColors = M3CheckboxDefaults.colors(),
) {
    M3CheckboxImpl(state = state, onClick = onClick, modifier = modifier, enabled = enabled, colors = colors)
}

@Composable
private fun M3CheckboxImpl(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3CheckboxColors = M3CheckboxDefaults.colors(),
) {
    val reduce = m3ReduceMotion()
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val currentOnClick by rememberUpdatedState(onClick)
    val interactionSource = remember { MutableInteractionSource() }
    val motion = remember { CheckMotion(state) }
    LaunchedEffect(state) {
        val from = motion.state
        if (from == state) return@LaunchedEffect
        motion.state = state
        if (reduce) {
            motion.trim.snapTo(if (state == ToggleableState.Off) 0f else 1f)
            motion.scale.snapTo(1f)
            motion.boxScale.snapTo(1f)
            motion.gravitation.snapTo(if (state == ToggleableState.Indeterminate) 1f else 0f)
            return@LaunchedEffect
        }

        launch {
            motion.boxScale.snapTo(BoxSquashScale)
            motion.boxScale.animateTo(1f, MochiMotionTokens.Bounce)
        }
        when (state) {
            ToggleableState.Off -> {

                motion.scale.animateTo(AnticipationScale, tween(AnticipationMillis, easing = M3StandardEasing))
                motion.scale.animateTo(ExitScale, tween(CheckOutMillis, easing = M3EmphasizedAccelerateEasing))
                motion.trim.snapTo(0f)
            }

            ToggleableState.On, ToggleableState.Indeterminate -> {
                val target = if (state == ToggleableState.Indeterminate) 1f else 0f
                if (from == ToggleableState.Off) {

                    motion.scale.snapTo(EnterScale)
                    launch { motion.trim.animateTo(1f, tween(CheckDrawInMillis, easing = M3EmphasizedDecelerateEasing)) }
                    launch { motion.scale.animateTo(1f, MochiMotionTokens.Bounce) }
                    motion.gravitation.snapTo(target)
                } else {
                    launch { motion.gravitation.animateTo(target, MochiMotionTokens.Bounce) }

                    if (motion.trim.value < 1f) {
                        launch { motion.trim.animateTo(1f, tween(CheckDrawInMillis, easing = M3EmphasizedDecelerateEasing)) }
                    }
                    if (motion.scale.value != 1f) {
                        launch { motion.scale.animateTo(1f, MochiMotionTokens.Bounce) }
                    }
                }
            }
        }
    }

    val boxTarget = colors.box(enabled, state)
    val borderTarget = colors.border(enabled, state)
    val checkTarget = colors.check(enabled, state)
    val boxColor by if (enabled &&
        !reduce
    ) {
        animateColorAsState(boxTarget, M3ColorSpring, label = "box")
    } else {
        rememberUpdatedState(boxTarget)
    }
    val borderColor by if (enabled && !reduce) {
        animateColorAsState(
            borderTarget,
            M3ColorSpring,
            label = "border",
        )
    } else {
        rememberUpdatedState(borderTarget)
    }
    val checkColor by if (enabled &&
        !reduce
    ) {
        animateColorAsState(checkTarget, M3ColorSpring, label = "check")
    } else {
        rememberUpdatedState(checkTarget)
    }

    val interactive = onClick != null
    val input = if (!interactive) {
        Modifier.semantics {
            role = Role.Checkbox
            toggleableState = state
            if (!enabled) disabled()
        }
    } else {
        Modifier
            .sizeIn(minWidth = M3CheckboxDefaults.TouchSize, minHeight = M3CheckboxDefaults.TouchSize)
            .mochiFocusRing(MochiCapsule, inset = 4.dp)
            .triStateToggleable(
                state = state,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = mochiPressIndication(MochiCapsule),
            ) {
                currentHaptics.confirm()
                currentOnClick?.invoke()
            }
    }

    CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
        Box(modifier.then(input), contentAlignment = Alignment.Center) {
            Spacer(
                Modifier
                    .graphicsLayer {

                        val s = motion.boxScale.value.coerceAtMost(1f)
                        scaleX = s
                        scaleY = s
                    }
                    .size(M3CheckboxDefaults.Size)
                    .drawCheckboxBox(boxColor, borderColor),
            )

            MochiBlurVisibility(visible = state != ToggleableState.Off, transition = MochiBlurTransitions.Subtle) {
                Spacer(
                    Modifier
                        .size(M3CheckboxDefaults.Size)
                        .drawCheckMark(motion.trim, motion.scale, motion.gravitation, checkColor),
                )
            }
        }
    }
}

private class CheckMotion(state: ToggleableState) {
    var state: ToggleableState = state
    val boxScale = Animatable(1f)
    val trim = Animatable(if (state == ToggleableState.Off) 0f else 1f)
    val scale = Animatable(1f)
    val gravitation = Animatable(if (state == ToggleableState.Indeterminate) 1f else 0f)
}

private fun Modifier.drawCheckboxBox(boxColor: Color, borderColor: Color): Modifier = drawWithCache {
    val strokePx = floor(M3CheckboxDefaults.StrokeWidth.toPx())
    val cornerPx = M3CheckboxDefaults.CornerRadius.toPx()
    val boxCache = G2OutlineCache()
    val borderCache = G2OutlineCache()
    onDrawBehind {
        val side = size.minDimension
        if (boxColor == borderColor) {
            if (boxColor.alpha > 0f) drawOutline(boxCache.get(side, side, cornerPx), boxColor)
        } else {
            if (boxColor.alpha > 0f) {
                val inner = side - strokePx * 2f
                translate(strokePx, strokePx) {
                    drawOutline(boxCache.get(inner, inner, (cornerPx - strokePx).coerceAtLeast(0f)), boxColor)
                }
            }
            if (borderColor.alpha > 0f) {
                val half = strokePx / 2f
                val outer = side - strokePx
                translate(half, half) {
                    drawOutline(
                        borderCache.get(outer, outer, (cornerPx - half).coerceAtLeast(0f)),
                        borderColor,
                        style = Stroke(strokePx),
                    )
                }
            }
        }
    }
}

private fun Modifier.drawCheckMark(
    trim: Animatable<Float, AnimationVector1D>,
    scaleAnim: Animatable<Float, AnimationVector1D>,
    gravitation: Animatable<Float, AnimationVector1D>,
    checkColor: Color,
): Modifier = drawWithCache {
    val strokePx = floor(M3CheckboxDefaults.StrokeWidth.toPx())
    val fullCheck = Path()
    val measure = PathMeasure()
    val segment = Path()
    onDrawBehind {
        val t = trim.value
        if (t <= 0f) return@onDrawBehind
        val side = size.minDimension
        val g = gravitation.value

        fullCheck.rewind()
        fullCheck.moveTo(side * 0.25f, side * 0.5f)
        fullCheck.lineTo(side * lerp(0.4f, 0.5f, g), side * lerp(0.65f, 0.5f, g))
        fullCheck.lineTo(side * 0.75f, side * lerp(0.3f, 0.5f, g))
        measure.setPath(fullCheck, false)
        segment.rewind()
        measure.getSegment(0f, measure.length * t, segment, true)

        scale(scaleAnim.value.coerceAtLeast(0f), scaleAnim.value.coerceAtLeast(0f), pivot = size.center) {
            drawPath(segment, checkColor, style = Stroke(strokePx, cap = StrokeCap.Square))
        }
    }
}

private const val BoxSquashScale = 0.85f

private const val EnterScale = 0.5f

private const val AnticipationScale = 1.06f

private const val AnticipationMillis = 60

private const val ExitScale = 0.6f

private const val CheckOutMillis = 150

private const val CheckDrawInMillis = 250
