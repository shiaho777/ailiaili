package app.ailiaili.core.designsystem

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.navigation.*
import ui.feice.mochi.theme.defaultMotionScheme

enum class AliSpring {
    Snappy,

    Spatial,

    Gentle,

    Bouncy,
}

internal val expressiveMotion = defaultMotionScheme().copy(menu = MochiMotions.ExpressiveDefault)

private fun AliSpring.motion(): FiniteAnimationSpec<Float> = when (this) {
    AliSpring.Snappy -> expressiveMotion.fastEffects
    AliSpring.Spatial -> expressiveMotion.defaultSpatial
    AliSpring.Gentle -> expressiveMotion.slowEffects
    AliSpring.Bouncy -> expressiveMotion.fastSpatial
}

fun <T> aliSpring(kind: AliSpring = AliSpring.Spatial): FiniteAnimationSpec<T> {
    val spec = kind.motion() as? SpringSpec<Float> ?: return spring()
    return spring(spec.dampingRatio, spec.stiffness)
}

suspend fun Animatable<Float, AnimationVector1D>.aliSpringTo(
    target: Float,
    velocity: Float = 0f,
    kind: AliSpring = AliSpring.Spatial,
) {
    animateTo(target, kind.motion(), initialVelocity = velocity)
}

val stageFadeIn: FiniteAnimationSpec<Float>
    @Composable get() = if (mochiReduceMotion()) snap() else MochiMotionTokens.Fade

val stageFadeOut: FiniteAnimationSpec<Float>
    @Composable get() = if (mochiReduceMotion()) snap() else MochiMotionTokens.FadeOut

private val revealMotion = MochiBlurTransitions.Appear.copy(
    blur = 0.dp,
    scale = .96f,
    enter = MochiMotionTokens.Present,
    exit = MochiMotionTokens.Settle,
)

internal fun Modifier.stageActive(active: Boolean): Modifier =
    if (active) this else clearAndSetSemantics {}.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

@Composable
fun StageReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    MochiBlurVisibility(visible, modifier.stageActive(visible), revealMotion, alignment, content)
}

@Composable
fun <T> StageSwap(
    target: T,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopStart,
    content: @Composable (T) -> Unit,
) {
    MochiBlurCrossfade(target, modifier, MochiBlurTransitions.Depth, contentAlignment = alignment) { page ->
        Box(Modifier.stageActive(page == target), contentAlignment = alignment) {
            content(page)
        }
    }
}

fun Modifier.stageHeight(): Modifier = mochiAnimateHeight()

enum class StageMotion { Channel, Detail, Vertical, Zoom }

@Composable
fun <T : Any> StageNavigation(
    pages: List<T>,
    onBack: () -> Unit,
    id: (T) -> String,
    motion: (T) -> StageMotion,
    predictiveBack: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val canvas = MaterialTheme.colorScheme.background
    MochiNavDisplay(
        backStack = pages,
        onBack = onBack,
        modifier = modifier.fillMaxSize().background(canvas).clipToBounds(),
        contentKey = id,
        defaultTransition = MochiPageTransition.MaterialSharedAxisX,
        pageTransition = {
            when (motion(it)) {
                StageMotion.Channel -> MochiPageTransition.MaterialFadeThrough
                StageMotion.Detail -> MochiPageTransition.MaterialSharedAxisX
                StageMotion.Vertical -> MochiPageTransition.MaterialSharedAxisY
                StageMotion.Zoom -> MochiPageTransition.MaterialSharedAxisZ
            }
        },
        spec = MochiNavDefaults.spec(pushBackdrop = canvas, backdrop = canvas, cancel = MochiMotionTokens.Settle),
        predictiveBack = predictiveBack,
        windowGlass = false,
    ) { page ->
        val navigator = MochiNavigator.current
        val top = navigator == null || navigator.current == id(page)
        if (top || navigator.isTransitioning) {
            Box(Modifier.fillMaxSize().background(canvas).stageActive(top)) {
                content(page)
            }
        }
    }
}

@Composable
fun Modifier.stagePlayback(covered: Boolean, active: Boolean): Modifier {
    val reveal = animateFloatAsState(
        if (covered) 0f else 1f,
        if (mochiReduceMotion() || covered) snap() else MochiMotionTokens.Present,
        label = "playback-reveal",
    )
    return stageActive(active).graphicsLayer {
        val progress = reveal.value.coerceIn(0f, 1f)
        alpha = progress
        scaleX = .96f + .04f * progress
        scaleY = scaleX
    }
}

@Composable
fun stagePlayerEnter(): EnterTransition = if (mochiReduceMotion()) EnterTransition.None else
    fadeIn(MochiMotionTokens.Fade) + scaleIn(MochiMotionTokens.Present, initialScale = .94f)

@Composable
fun stagePlayerExit(): ExitTransition = if (mochiReduceMotion()) ExitTransition.None else
    fadeOut(MochiMotionTokens.FadeOut) + scaleOut(MochiMotionTokens.Settle, targetScale = .96f)

@Composable
fun Modifier.biliPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    if (mochiReduceMotion()) return this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) MochiMotionTokens.PressDown else MochiMotionTokens.PressRelease,
        label = "biliPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
