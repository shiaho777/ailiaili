package app.ailiaili.feature.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import app.ailiaili.core.model.ViewChapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

internal fun tapSide(x: Float, width: Int) = when {
    x < width / 3f -> -1
    x > width * 2f / 3f -> 1
    else -> 0
}

internal class TapSeekSequence(private val scope: CoroutineScope, private val stepSeconds: Int) {
    private var pending: Job? = null
    private var side = 0
    private var anchor = 0L
    private var last = 0L
    private var seconds = 0
    private var media = ""

    fun press(direction: Int, time: Long, tag: String) {
        if (direction != side || tag != media || time - last !in 0..200L) {
            cancel()
        } else {
            pending?.cancel()
            pending = null
        }
    }

    fun release(
        direction: Int,
        time: Long,
        tag: String,
        paired: Boolean,
        position: Long,
        duration: Long,
        seek: (Long) -> Unit,
    ): Int? {
        val continuing = side != 0 && side == direction && media == tag
        if (!continuing && (!paired || direction == 0)) {
            cancel()
            return null
        }
        if (!continuing) {
            anchor = position.coerceAtLeast(0L)
            side = direction
            media = tag
            seconds = 0
        }
        last = time
        seconds += stepSeconds
        val target = (anchor + direction * seconds * 1000L).coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
        if (!continuing) {
            seek(target)
        } else {
            pending = scope.launch {
                delay(200)
                side = 0
                pending = null
                seek(target)
            }
        }
        return seconds
    }

    fun cancel() {
        side = 0
        pending?.cancel()
        pending = null
    }
}

internal class ChapterCrossings(private val chapters: List<ViewChapter>) {
    private var lastPulse: Long? = null

    fun crossed(from: Long, to: Long, time: Long): Boolean {
        if (from == to || lastPulse?.let { time - it < 90L } == true) return false
        val low = minOf(from, to)
        val high = maxOf(from, to)
        if (chapters.none { it.fromSec * 1000L > low && it.fromSec * 1000L <= high }) return false
        lastPulse = time
        return true
    }
}

internal fun Modifier.chapterHaptics(
    chapters: List<ViewChapter>,
    duration: Long,
    pulse: () -> Unit,
): Modifier {
    if (duration <= 0 || chapters.isEmpty()) return this
    return pointerInput(chapters, duration) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type != PointerType.Touch) return@awaitEachGesture
            val inset = TimelineInset.toPx()
            val span = (size.width - 2 * inset).coerceAtLeast(1f)
            fun position(x: Float) = (((x - inset) / span).coerceIn(0f, 1f) * duration).toLong()
            val crossings = ChapterCrossings(chapters)
            var previous = position(down.position.x)
            var dragging = false
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                if (change.id != down.id || !change.pressed) break
                if (!dragging) {
                    if (abs(change.position.x - down.position.x) <= viewConfiguration.touchSlop) continue
                    dragging = true
                }
                val next = position(change.position.x)
                if (crossings.crossed(previous, next, change.uptimeMillis)) pulse()
                previous = next
            }
        }
    }
}
