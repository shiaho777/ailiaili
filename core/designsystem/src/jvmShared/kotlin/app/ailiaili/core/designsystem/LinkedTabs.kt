package app.ailiaili.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.mochiBlurReveal
import ui.feice.mochi.navigation.rememberMochiNavSettled

enum class AliTabDrag { None, Immediate, Hold }

private const val AliTabHoldMillis = 450L

@Composable
fun AliLinkedTabs(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    drag: AliTabDrag = AliTabDrag.Immediate,
    indicatorColor: Color = MaterialTheme.colorScheme.primaryContainer,
    indicatorInset: Dp = 0.dp,
    indicatorCorner: Dp = Dp.Unspecified,
    itemSpacing: Dp = 0.dp,
    itemMinHeight: Dp = 44.dp,
    itemShape: Shape = CircleShape,
    itemWeight: (Int, Boolean) -> Float = { _, _ -> 1f },
    leadingMark: Boolean = false,
    focusColor: Color = MaterialTheme.colorScheme.primary,
    pressScale: Float = .96f,
    item: @Composable BoxScope.(Int, Boolean) -> Unit,
) {
    if (count <= 0) return
    val reduce = mochiReduceMotion()
    val haptic = LocalHapticFeedback.current
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)
    val bounds = remember(count) { mutableStateListOf<Rect>().apply { repeat(count) { add(Rect.Zero) } } }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var pointer by remember { mutableFloatStateOf(0f) }
    var hover by remember { mutableIntStateOf(selected) }
    val hasSelection = selected in 0 until count
    val active = bounds[selected.coerceIn(0, count - 1)]
    val pillStart = animateFloatAsState(
        targetValue = if (dragging) pointer - active.alongSize(vertical) / 2f else active.alongStart(vertical),
        animationSpec = if (dragging || reduce) snap() else aliSpring(AliSpring.Spatial),
        label = "aliTabStart",
    )
    val pillLength = animateFloatAsState(
        targetValue = active.alongSize(vertical),
        animationSpec = aliSpring(AliSpring.Spatial),
        label = "aliTabLength",
    )
    val weights = if (vertical) {
        emptyList()
    } else {
        (0 until count).map { index ->
            animateFloatAsState(
                targetValue = itemWeight(index, index == selected),
                animationSpec = aliSpring(AliSpring.Spatial),
                label = "aliTabWeight",
            ).value
        }
    }
    val begin: (Float) -> Unit = { position ->
        dragging = true
        pointer = position
        hover = current
    }
    val follow: (Float) -> Unit = { position ->
        pointer = position
        val next = bounds.indexOfFirst { position >= it.alongStart(vertical) && position <= it.alongEnd(vertical) }
            .takeIf { it >= 0 }
            ?: bounds.indices.minByOrNull { abs(bounds[it].alongCenter(vertical) - position) }
            ?: current
        if (next != hover) {
            hover = next
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            select(next)
        }
    }
    val end: () -> Unit = { dragging = false }
    val tabItem: @Composable (Modifier, Int, Boolean) -> Unit = { itemModifier, index, activeItem ->
        val interaction = remember { MutableInteractionSource() }
        Box(
            itemModifier
                .heightIn(min = itemMinHeight)
                .onGloballyPositioned { bounds[index] = it.boundsInWindow().translate(-origin) }
                .clip(itemShape)
                .aliControlFeedback(interaction, leadingMark = leadingMark, focusColor = focusColor)
                .selectable(
                    selected = activeItem,
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Tab,
                ) {
                    if (!activeItem) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    select(index)
                }
                .biliPressScale(interaction, pressScale),
            contentAlignment = Alignment.Center,
        ) {
            item(index, activeItem)
        }
    }
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInWindow() }
            .then(
                if (drag == AliTabDrag.None) {
                    Modifier
                } else {
                    Modifier.pointerInput(count, vertical, drag) {
                        aliTabDrag(vertical, drag == AliTabDrag.Hold, begin, follow, end)
                    }
                },
            )
            .selectableGroup(),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val rest = bounds[selected.coerceIn(0, count - 1)].alongStart(vertical)
                    val sigma = if (reduce) 0f else (abs(pillStart.value - rest) * .09f).coerceAtMost(4f)
                    renderEffect = if (sigma > .5f) BlurEffect(sigma, sigma, TileMode.Decal) else null
                }
                .drawBehind {
                    val rect = bounds[selected.coerceIn(0, count - 1)]
                    val from = pillStart.value
                    val length = pillLength.value
                    if (!hasSelection || length <= 0f || rect.height <= 0f) return@drawBehind
                    val inset = indicatorInset.toPx()
                    val left = if (vertical) rect.left + inset else from + inset
                    val top = if (vertical) from + inset else rect.top + inset
                    val width = if (vertical) rect.width - 2 * inset else length - 2 * inset
                    val height = if (vertical) length - 2 * inset else rect.height - 2 * inset
                    if (width <= 0f || height <= 0f) return@drawBehind
                    val corner = if (indicatorCorner == Dp.Unspecified) {
                        height / 2
                    } else {
                        indicatorCorner.toPx().coerceAtMost(height / 2)
                    }
                    drawRoundRect(indicatorColor, Offset(left, top), Size(width, height), CornerRadius(corner))
                },
        )
        if (vertical) {
            Column(verticalArrangement = Arrangement.spacedBy(itemSpacing)) {
                repeat(count) { index -> tabItem(Modifier, index, index == selected) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(count) { index -> tabItem(Modifier.weight(weights[index]), index, index == selected) }
            }
        }
    }
}

@Composable
fun <T> AliTabContent(
    target: T,
    modifier: Modifier = Modifier,
    blur: Dp = 3.dp,
    scale: Float = .995f,
    content: @Composable (T) -> Unit,
) {
    val settle = remember { Animatable(1f) }
    val reduce = mochiReduceMotion()
    val pageSettled = rememberMochiNavSettled()
    LaunchedEffect(target, reduce) {
        if (reduce || !pageSettled.value) {
            settle.snapTo(1f)
            return@LaunchedEffect
        }
        settle.snapTo(0f)
        settle.animateTo(1f, MochiMotionTokens.Page)
    }
    val settled by remember { derivedStateOf { settle.value >= .999f } }
    Box(
        if (settled) {
            modifier
        } else {
            modifier.graphicsLayer {
                val progress = settle.value
                mochiBlurReveal(progress, blur = blur, rise = 6.dp)
                alpha = .7f + .3f * alpha
                val size = scale + (1f - scale) * progress
                scaleX = size
                scaleY = size
            }
        },
    ) {
        content(target)
    }
}

@Composable
internal fun Modifier.tabRowDrag(count: Int, selected: Int, drag: AliTabDrag, onSelect: (Int) -> Unit): Modifier {
    if (drag == AliTabDrag.None || count < 2) return this
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)
    val feedback = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    return pointerInput(count, drag, layoutDirection) {
        var last = current
        fun follow(x: Float) {
            val logical = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x
            val index = (logical * count / size.width.coerceAtLeast(1)).toInt().coerceIn(0, count - 1)
            if (last != index) {
                last = index
                feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                select(index)
            }
        }
        aliTabDrag(false, drag == AliTabDrag.Hold, { last = current }, ::follow, {})
    }
}

private suspend fun PointerInputScope.aliTabDrag(
    vertical: Boolean,
    hold: Boolean,
    onStart: (Float) -> Unit,
    onMove: (Float) -> Unit,
    onEnd: () -> Unit,
) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        if (hold) {
            var bailed = false
            withTimeoutOrNull(AliTabHoldMillis) {
                while (!bailed) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed || change.isConsumed ||
                        (change.position - down.position).getDistance() > slop
                    ) {
                        bailed = true
                    }
                }
            }
            if (bailed) return@awaitEachGesture
        }
        val origin = if (vertical) down.position.y else down.position.x
        var started = hold
        if (started) onStart(origin)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed || change.isConsumed) break
            val along = if (vertical) change.position.y else change.position.x
            if (!started) {
                val cross = if (vertical) change.position.x - down.position.x else change.position.y - down.position.y
                if (abs(cross) > abs(along - origin) && abs(cross) > slop) break
                if (abs(along - origin) <= slop) continue
                started = true
                onStart(along)
            }
            onMove(along)
            change.consume()
        }
        if (started) onEnd()
    }
}

private fun Rect.alongStart(vertical: Boolean): Float = if (vertical) top else left

private fun Rect.alongEnd(vertical: Boolean): Float = if (vertical) bottom else right

private fun Rect.alongCenter(vertical: Boolean): Float = if (vertical) center.y else center.x

private fun Rect.alongSize(vertical: Boolean): Float = if (vertical) height else width
