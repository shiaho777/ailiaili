package app.ailiaili.core.designsystem

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

enum class AliSpring {
    Snappy,

    Spatial,

    Gentle,

    Bouncy,
}

fun <T> aliSpring(kind: AliSpring = AliSpring.Spatial): SpringSpec<T> = when (kind) {
    AliSpring.Snappy -> spring(dampingRatio = .9f, stiffness = 1200f)
    AliSpring.Spatial -> spring(dampingRatio = .78f, stiffness = 420f)
    AliSpring.Gentle -> spring(dampingRatio = 1f, stiffness = 220f)
    AliSpring.Bouncy -> spring(dampingRatio = .55f, stiffness = 520f)
}

suspend fun Animatable<Float, AnimationVector1D>.aliSpringTo(
    target: Float,
    velocity: Float = 0f,
    kind: AliSpring = AliSpring.Spatial,
) {
    animateTo(target, aliSpring(kind), initialVelocity = velocity)
}

enum class AliNavigationMotion { Tab, Open, Back, Axis }

fun AnimatedContentTransitionScope<*>.aliScreenTransition(
    motion: AliNavigationMotion,
    offset: IntOffset = IntOffset.Zero,
): ContentTransform {
    val shift = aliSpring<IntOffset>(AliSpring.Spatial)
    val fade = aliSpring<Float>(AliSpring.Gentle)
    return when (motion) {
        AliNavigationMotion.Tab -> (fadeIn(fade) + scaleIn(aliSpring(AliSpring.Gentle), initialScale = .985f)) togetherWith
            ExitTransition.KeepUntilTransitionsFinished

        AliNavigationMotion.Open -> (slideIn(shift) { offset } + fadeIn(fade)) togetherWith
            ExitTransition.KeepUntilTransitionsFinished

        AliNavigationMotion.Back -> (EnterTransition.None togetherWith
            (slideOut(shift) { offset } + fadeOut(fade))).apply {
            targetContentZIndex = -1f
        }

        AliNavigationMotion.Axis -> (slideIn(shift) { offset } + fadeIn(fade) +
            scaleIn(aliSpring(AliSpring.Spatial), initialScale = .97f)) togetherWith
            (slideOut(shift) { -offset } + scaleOut(aliSpring(AliSpring.Spatial), targetScale = .97f))
    }
}

@Composable
fun AnimatedVisibilityScope.aliTransitionBlur(max: Dp = 18.dp): Modifier {
    val radius = transition.animateDp(
        transitionSpec = { aliSpring(AliSpring.Gentle) },
        label = "ali-transition-blur",
    ) { state -> if (state == EnterExitState.Visible) 0.dp else max }
    val active by remember(radius) { derivedStateOf { radius.value > .5.dp } }
    if (!active) return Modifier
    return Modifier.graphicsLayer {
        val px = radius.value.toPx()
        renderEffect = if (px > 0f) BlurEffect(px, px, TileMode.Clamp) else null
        clip = true
    }
}

@Composable
fun Modifier.biliPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = aliSpring(if (pressed) AliSpring.Snappy else AliSpring.Bouncy),
        label = "biliPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
