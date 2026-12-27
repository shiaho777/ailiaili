@file:app.ailiaili.core.designsystem.mochi.AdaptedFromMochi

package app.ailiaili.core.designsystem.mochi

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiAxisBlur
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import app.ailiaili.core.designsystem.mochi.parts.G2OutlineCache
import app.ailiaili.core.designsystem.mochi.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

@Composable
public fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3SwitchColors = M3SwitchDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.Rich,
) {
    M3Switch(checked, onCheckedChange, modifier, enabled, colors, hapticProfile, null)
}

@Composable
public fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3SwitchColors = M3SwitchDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.Rich,
    thumbContent: (@Composable () -> Unit)?,
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = m3ReduceMotion()
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    val interactionSource = remember { MutableInteractionSource() }

    val position = remember { MochiSpringState(if (checked) 1f else 0f) }

    val press = remember { MochiSpringState(0f) }
    val glow = rememberMochiGlowState()

    var held by remember { mutableStateOf(false) }
    val keyboardPressed by interactionSource.collectIsPressedAsState()
    val pressed = held || keyboardPressed
    val currentHeld by rememberUpdatedState(held)
    val currentReduce by rememberUpdatedState(reduce)

    val thumbSpeedPx = remember { mutableFloatStateOf(0f) }

    val jelly = remember { mutableFloatStateOf(0f) }

    val geom = remember(density) { SwitchGeometry(density) }
    LaunchedEffect(reduce, geom) {
        thumbSpeedPx.floatValue = 0f
        jelly.floatValue = 0f
        if (reduce) return@LaunchedEffect
        val wobble = MochiFollowSpring(JellyResponse, JellyDamping)

        while (true) {
            snapshotFlow { position.isRunning || held }.first { it }
            var lastP = position.value
            var lastT = withFrameNanos { it }
            wobble.snapTo(Offset(jelly.floatValue, 0f))
            while (true) {
                val now = withFrameNanos { it }
                val p = position.value
                val dt = ((now - lastT) / 1e9f).coerceIn(1e-4f, 0.05f)
                val inst = abs(p - lastP) * geom.travel / dt

                val prev = thumbSpeedPx.floatValue
                val tau = if (inst >= prev) BlurSpeedTauUp else BlurSpeedTauDown
                thumbSpeedPx.floatValue = prev + (inst - prev) * (1f - exp(-dt / tau))
                lastP = p
                lastT = now
                val target = geom.stretchFor(p)
                jelly.floatValue = wobble.step(Offset(target, 0f), dt).x
                val settled = target == 0f && abs(jelly.floatValue) < 5e-4f && abs(wobble.velocity.x) < 5e-3f
                if (settled && !position.isRunning && !held) break
            }
            thumbSpeedPx.floatValue = 0f
            jelly.floatValue = 0f
        }
    }

    LaunchedEffect(checked, reduce) {
        val target = if (checked) 1f else 0f
        if (reduce) {
            position.snapTo(target)
        } else if (position.targetValue != target) {

            position.animateTo(target, SlideSpring)
        }
    }
    LaunchedEffect(pressed, reduce) {
        val target = if (pressed) 1f else 0f
        if (reduce) press.snapTo(target) else press.animateTo(target, MochiMotionTokens.Settle)
    }

    val interactive = onCheckedChange != null
    val input = if (!interactive) {
        Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            if (!enabled) disabled()
        }
    } else {
        Modifier
            .sizeIn(minWidth = M3SwitchDefaults.TrackWidth, minHeight = M3SwitchDefaults.TouchHeight)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
            ) {
                currentHaptics.confirm()
                currentOnChange?.invoke(it)
            }
            .then(
                if (enabled) {
                    Modifier.m3ThumbDrag(
                        rtl = rtl,
                        geom = geom,
                        position = position,
                        scope = scope,
                        haptics = { currentHaptics },
                        checked = { currentChecked },
                        held = { currentHeld },
                        reduce = { currentReduce },
                        onHeldChange = { held = it },
                        onToggle = { target ->
                            currentHaptics.confirm()
                            currentOnChange?.invoke(target)
                        },
                    )
                } else {
                    Modifier
                },
            )
    }

    val slideRate: () -> Float = remember(density) {
        {
            val speed = with(density) { thumbSpeedPx.floatValue.toDp() }
            val t = ((speed - SlideRateMinSpeed) / (SlideRateFullSpeed - SlideRateMinSpeed)).coerceIn(0f, 1f)
            t * t * (3f - 2f * t)
        }
    }
    val blurRadiusX: () -> Dp = remember(slideRate) { { ThumbBlurMax * slideRate() } }

    CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
        Box(modifier.then(input), contentAlignment = Alignment.Center) {
            val trackCache = remember { G2OutlineCache() }
            val borderCache = remember { G2OutlineCache() }
            val thumbCache = remember { G2OutlineCache() }
            Box(
                Modifier
                    .size(M3SwitchDefaults.TrackWidth, M3SwitchDefaults.TrackHeight)

                    .graphicsLayer {
                        val rect = geom.track(position.value, jelly.floatValue, rtl)
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = rect.left
                        translationY = rect.top
                        scaleX = rect.width / geom.trackWidth
                        scaleY = rect.height / geom.trackHeight
                    }
                    .then(if (interactive) Modifier.mochiFocusRing(MochiCapsule, inset = (-2).dp) else Modifier)
                    .drawBehind {

                        val p = colorProgress(position.value)
                        val trackColor = if (enabled) lerp(colors.uncheckedTrack, colors.checkedTrack, p) else colors.track(false, checked)
                        val borderColor = if (enabled) colors.uncheckedBorder else colors.border(false, checked)
                        val borderAlpha = if (enabled) 1f - p else 1f
                        drawOutline(trackCache.capsule(size.width, size.height), trackColor)
                        if (borderAlpha > 0f && borderColor.alpha > 0f) {

                            translate(geom.outline / 2f, geom.outline / 2f) {
                                drawOutline(
                                    borderCache.capsule(size.width - geom.outline, size.height - geom.outline),
                                    borderColor,
                                    alpha = borderAlpha * borderColor.alpha,
                                    style = Stroke(geom.outline),
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {

                Spacer(
                    Modifier
                        .fillMaxSize()
                        .mochiAxisBlur(overflow = ThumbBlurMax, radiusX = blurRadiusX, radiusY = { 0.dp })
                        .drawBehind {
                            val p = position.value.coerceIn(0f, 1f)
                            val k = press.value.coerceIn(0f, 1f)

                            val thumbColor = if (enabled) {
                                lerp(colors.uncheckedThumb, colors.checkedThumb, colorProgress(position.value))
                            } else {
                                colors.thumb(false, checked)
                            }
                            val cx = geom.thumbCenter(position.value, rtl)

                            val diameter = lerp(
                                lerp(geom.uncheckedThumb, geom.checkedThumb, p),
                                lerp(geom.uncheckedPressedThumb, geom.pressedThumb, p),
                                k,
                            )
                            val stretch = ThumbStretch * slideRate()
                            val w = diameter * (1f + stretch)
                            val h = diameter * jellyCrossScale(stretch)
                            translate(cx - w / 2f, (size.height - h) / 2f) {
                                drawOutline(thumbCache.capsule(w, h), thumbColor)
                            }
                        },
                )
                if (thumbContent != null) {
                    Box(
                        Modifier
                            .graphicsLayer {
                                val p = colorProgress(position.value)
                                val cx = geom.thumbCenter(position.value, rtl)

                                val origin = if (rtl) geom.trackWidth - geom.thumbBox else 0f
                                translationX = cx - geom.thumbBox / 2f - origin
                                val iconColor = if (enabled) {
                                    lerp(colors.uncheckedIcon, colors.checkedIcon, p)
                                } else {
                                    colors.icon(false, checked)
                                }
                                colorFilter = ColorFilter.tint(iconColor)
                            }
                            .size(M3SwitchDefaults.CheckedThumbSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurVisibility(visible = checked, transition = MochiBlurTransitions.Subtle) {
                            thumbContent()
                        }
                    }
                }
                if (interactive && enabled) {

                    Spacer(Modifier.fillMaxSize().mochiPressGlow(glow, MochiCapsule))
                }
            }
        }
    }
}

private fun Modifier.m3ThumbDrag(
    rtl: Boolean,
    geom: SwitchGeometry,
    position: MochiSpringState,
    scope: CoroutineScope,
    haptics: () -> MochiHaptics,
    checked: () -> Boolean,
    held: () -> Boolean,
    reduce: () -> Boolean,
    onHeldChange: (Boolean) -> Unit,
    onToggle: (Boolean) -> Unit,
): Modifier = pointerInput(rtl, geom) {
    val dirSign = if (rtl) -1f else 1f
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        onHeldChange(true)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        val slop = viewConfiguration.touchSlop
        var dx = 0f
        var dy = 0f
        var dragged = false
        var canceled = false
        var released = false
        var dragBase = position.value
        var side = dragBase > 0.5f

        var dragTarget = dragBase
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) {
                    canceled = true
                    break
                }
                if (!change.pressed) {

                    if (dragged) {
                        change.consume()
                        released = true
                    }
                    break
                }
                val delta = change.positionChange()
                dx += delta.x * dirSign
                dy += delta.y
                tracker.addPosition(change.uptimeMillis, change.position)
                if (!dragged) {

                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        canceled = true
                        break
                    }
                    if (abs(dx) > slop) {
                        dx -= sign(dx) * slop
                        dragged = true

                        dragBase = position.value
                        dragTarget = dragBase
                        side = dragBase > 0.5f
                    }
                }
                if (dragged) {

                    change.consume()
                    val raw = dragBase + dx / geom.travel
                    val target = if (reduce()) raw.coerceIn(0f, 1f) else geom.dragProgress(raw)
                    dragTarget = target

                    scope.launch { position.snapTo(target) }
                    val now = target > 0.5f
                    if (now != side) {
                        side = now
                        haptics().tick()
                    }
                }
            }
        } finally {
            onHeldChange(false)
        }
        when {
            released && !canceled -> {

                val velocityPx = tracker.calculateVelocity().x * dirSign
                val speed = (velocityPx / geom.travel).coerceIn(-FlingMaxVelocity, FlingMaxVelocity)

                val velocity = if (dragTarget in 0f..1f) speed else speed * PulledVelocityScale
                val target = when {
                    velocityPx > geom.flingVelocity -> true
                    velocityPx < -geom.flingVelocity -> false
                    else -> dragTarget > 0.5f
                }
                if (target != checked()) onToggle(target)

                scope.launch {
                    if (reduce()) {
                        position.snapTo(if (target) 1f else 0f)
                    } else {
                        position.animateTo(if (target) 1f else 0f, SlideSpring, initialVelocity = velocity)
                    }
                }

                scope.launch {
                    repeat(PendingWriteBackFrames) { withFrameNanos { } }
                    val back = checked()
                    if (!held() && back != target) {
                        if (reduce()) {
                            position.snapTo(if (back) 1f else 0f)
                        } else {
                            position.animateTo(if (back) 1f else 0f, SlideSpring)
                        }
                    }
                }
            }

            dragged -> {

                scope.launch {
                    if (reduce()) {
                        position.snapTo(if (checked()) 1f else 0f)
                    } else {
                        position.animateTo(if (checked()) 1f else 0f, SlideSpring)
                    }
                }
            }
        }
    }
}

private class SwitchGeometry(density: Density) {
    val trackWidth: Float = with(density) { 52.dp.toPx() }
    val trackHeight: Float = with(density) { 32.dp.toPx() }

    private val maxPull: Float = with(density) { 14.dp.toPx() }

    private val pullSlack: Float = with(density) { 0.3.dp.toPx() }
    val outline: Float = with(density) { 2.dp.toPx() }
    val uncheckedThumb: Float = with(density) { 16.dp.toPx() }
    val checkedThumb: Float = with(density) { 24.dp.toPx() }
    val pressedThumb: Float = with(density) { M3SwitchDefaults.PressedThumbSize.toPx() }

    val uncheckedPressedThumb: Float = pressedThumb - outline * 2f
    val thumbCenterStart: Float = with(density) { 16.dp.toPx() }
    val thumbCenterEnd: Float = with(density) { 36.dp.toPx() }
    val thumbBox: Float = with(density) { 24.dp.toPx() }

    val travel: Float = thumbCenterEnd - thumbCenterStart

    val flingVelocity: Float = with(density) { FlingVelocityThreshold.toPx() }

    private fun overshoot(progress: Float, rtl: Boolean): Float {
        val over = ((progress - progress.coerceIn(0f, 1f)) * travel).coerceIn(-maxPull, maxPull)
        return if (rtl) -over else over
    }

    private fun pull(over: Float): Float = over * abs(over) / (abs(over) + pullSlack)

    fun stretchFor(progress: Float): Float = abs(pull(overshoot(progress, false))) * PullStretch / trackWidth

    fun track(progress: Float, jelly: Float, rtl: Boolean): Rect {
        val p = progress.coerceIn(0f, 1f)
        val anchor = trackWidth * if (rtl) 1f - p else p
        val scaleX = 1f + jelly
        val left = pull(overshoot(progress, rtl)) + anchor * (1f - scaleX)
        val height = trackHeight / (1f + jelly * JellyCross)
        val top = (trackHeight - height) / 2f
        return Rect(left, top, left + trackWidth * scaleX, top + height)
    }

    fun thumbCenter(progress: Float, rtl: Boolean): Float {
        val center = lerp(thumbCenterStart, thumbCenterEnd, progress.coerceIn(0f, 1f))
        val over = overshoot(progress, rtl)
        return (if (rtl) trackWidth - center else center) + over - pull(over)
    }

    fun dragProgress(raw: Float): Float {
        val inside = raw.coerceIn(0f, 1f)
        return inside + rubberBand((raw - inside) * travel, trackWidth, maxPull) / travel
    }
}

private fun colorProgress(position: Float): Float {
    val t = ((position - ColorChangeStart) / (1f - ColorChangeStart * 2f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private const val ColorChangeStart = 0.22f

private val SlideSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.52f, stiffness = MochiMotions.stiffnessFor(0.36f), visibilityThreshold = 0.0005f)

private const val PullStretch = 0.7f

private const val JellyResponse = 0.32f
private const val JellyDamping = 0.38f

private const val JellyCross = 0.8f

private const val ThumbStretch = 0.14f

private val FlingVelocityThreshold: Dp = 300.dp

private const val FlingMaxVelocity = 12f

private const val PulledVelocityScale = 0.3f

private const val PendingWriteBackFrames = 8

private val ThumbBlurMax: Dp = 3.dp

private val SlideRateMinSpeed: Dp = 24.dp

private val SlideRateFullSpeed: Dp = 240.dp

private const val BlurSpeedTauUp = 0.022f

private const val BlurSpeedTauDown = 0.010f
