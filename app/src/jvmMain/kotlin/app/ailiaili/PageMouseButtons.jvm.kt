package app.ailiaili

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun Modifier.pageMouseButtons(move: (Int) -> Unit): Modifier =
    onPointerEvent(PointerEventType.Press, PointerEventPass.Initial) { event ->
        val direction = when (event.button) {
            PointerButton.Back -> -1
            PointerButton.Forward -> 1
            else -> return@onPointerEvent
        }
        event.changes.forEach { it.consume() }
        move(direction)
    }
