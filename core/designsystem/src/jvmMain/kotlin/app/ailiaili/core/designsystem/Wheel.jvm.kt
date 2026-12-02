package app.ailiaili.core.designsystem

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

private class WheelState {
    val filter = WheelFilter()
    var job: Job? = null
    var lastFrame = 0L
}

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.smoothWheelScroll(state: ScrollableState, speedPercent: Int, reverseLayout: Boolean): Modifier = composed {
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalAliReducedMotion.current
    val wheel = remember(state, reducedMotion, reverseLayout) { WheelState() }
    DisposableEffect(wheel) { onDispose { wheel.job?.cancel() } }
    onPointerEvent(PointerEventType.Scroll, pass = PointerEventPass.Initial) { event ->
        val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
        if (dy == 0f) return@onPointerEvent
        val delta = if (reverseLayout) -dy else dy
        val distance = delta * 48f * (speedPercent.coerceIn(100, 500) / 100f)
        if ((delta > 0 && !state.canScrollForward) || (delta < 0 && !state.canScrollBackward)) {
            wheel.filter.reset()
            return@onPointerEvent
        }
        if (reducedMotion) {
            if (state.dispatchRawDelta(distance) != 0f) event.changes.forEach { it.consume() }
            return@onPointerEvent
        }
        event.changes.forEach { it.consume() }
        wheel.filter.feed(distance)
        if (wheel.job?.isActive != true) {
            wheel.lastFrame = 0L
            wheel.job = scope.launch {
                while (isActive) {
                    if (wheel.filter.settled()) {
                        wheel.filter.reset()
                        break
                    }
                    val now = withFrameNanos { it }
                    val dt = if (wheel.lastFrame == 0L) 1f / 60f
                    else ((now - wheel.lastFrame) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    wheel.lastFrame = now
                    val step = wheel.filter.step(dt)
                    var consumed = 0f
                    if (abs(step) >= 0.1f) {
                        runCatching { state.scroll { consumed = scrollBy(step) } }
                        wheel.filter.correct(step - consumed)
                    }
                    if (abs(step) >= 1f && abs(consumed) < .1f) {
                        wheel.filter.reset()
                        break
                    }
                }
            }
        }
    }
}
