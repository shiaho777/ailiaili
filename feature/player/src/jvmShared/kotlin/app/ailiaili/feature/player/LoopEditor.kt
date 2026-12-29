package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.formatClock
import kotlin.math.roundToLong

internal data class LoopEdit(val start: Boolean, val range: Pair<Long, Long>) {
    val position get() = if (start) range.first else range.second
    val label get() = if (start) "A" else "B"

    fun move(delta: Long, duration: Long): LoopEdit {
        val target = position + delta
        return copy(range = if (start) {
            target.coerceIn(0L, range.second - 1001) to range.second
        } else {
            range.first to target.coerceIn(range.first + 1001, duration)
        })
    }
}

@Composable
internal fun LoopEditor(
    range: Pair<Long, Long>,
    duration: Long,
    edit: LoopEdit?,
    onPreview: (LoopEdit?) -> Unit,
    onChange: (Pair<Long, Long>) -> Unit,
) {
    if (range.first < 0 || range.second > duration || range.second - range.first <= 1000) return
    val preview by rememberUpdatedState(onPreview)
    val commit by rememberUpdatedState(onChange)
    val focused = LocalWindowInfo.current.isWindowFocused
    BoxWithConstraints(Modifier.fillMaxWidth().height(26.dp)) {
        val width = minOf(28.dp, maxWidth / 2)
        val span = (maxWidth - TimelineInset * 2).coerceAtLeast(1.dp)
        val shown = edit?.range ?: range
        fun center(ms: Long) = TimelineInset + span * (ms.toFloat() / duration)
        val split = ((center(shown.first) + center(shown.second)) / 2).coerceIn(width, maxWidth - width)
        val left = (center(shown.first) - width / 2).coerceIn(0.dp, split - width)
        val right = (center(shown.second) - width / 2).coerceIn(split, maxWidth - width)
        for (start in listOf(true, false)) {
            val handle = LoopEdit(start, shown)
            var hasFocus by remember { mutableStateOf(false) }
            Box(
                Modifier.offset(x = if (start) left else right).width(width).fillMaxHeight()
                    .semantics {
                        contentDescription = "循环 " + handle.label + " 点"
                        stateDescription = formatClock(handle.position)
                    }
                    .onKeyEvent { event ->
                        val delta = when (event.key) {
                            Key.DirectionLeft -> -1000L
                            Key.DirectionRight -> 1000L
                            else -> return@onKeyEvent false
                        }
                        if (event.type == KeyEventType.KeyDown && edit == null) {
                            val next = handle.move(delta, duration).range
                            if (next != range) commit(next)
                        }
                        true
                    }
                    .onFocusChanged { hasFocus = it.isFocused }
                    .focusable(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    handle.label,
                    Modifier.background(
                        if (hasFocus || edit?.start == start) Color.White else Color(0xFFF4CA8D),
                        RoundedCornerShape(5.dp),
                    ).padding(horizontal = 6.dp, vertical = 1.dp),
                    color = Color(0xFF352318), style = MaterialTheme.typography.labelSmall, maxLines = 1,
                )
            }
        }
        val bounds by rememberUpdatedState(left to right)
        Box(Modifier.matchParentSize().pointerInput(range, duration, maxWidth, focused) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                val x = down.position.x
                val start = when {
                    x in bounds.first.toPx()..(bounds.first + width).toPx() -> true
                    x in bounds.second.toPx()..(bounds.second + width).toPx() -> false
                    else -> return@awaitEachGesture
                }
                down.consume()
                val initial = LoopEdit(start, range)
                try {
                    preview(initial)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.singleOrNull { it.id == down.id } ?: break
                        if (pointer.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                        val p = pointer.position
                        if (p.x !in 0f..size.width.toFloat() || p.y !in -size.height.toFloat()..size.height * 2f) break
                        pointer.consume()
                        val next = initial.move(((p.x - x) / span.toPx() * duration).roundToLong(), duration)
                        if (!pointer.pressed) {
                            if (!event.buttons.isPrimaryPressed && next.range != range) commit(next.range)
                            break
                        }
                        preview(next)
                    }
                } finally {
                    preview(null)
                }
            }
        })
    }
}
