package app.ailiaili.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import java.awt.Point
import java.awt.event.MouseEvent

actual fun Modifier.hoverAware(onIntent: (Boolean) -> Unit, onHover: (Boolean) -> Unit): Modifier =
    pointerInput(onIntent, onHover) {
        awaitPointerEventScope {
            var last: Point? = null
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val mouse = event.nativeEvent as? MouseEvent
                when (event.type) {
                    PointerEventType.Enter -> {
                        last = mouse?.locationOnScreen
                        onHover(true)
                    }
                    PointerEventType.Move -> if (mouse?.id == MouseEvent.MOUSE_MOVED) {
                        val next = mouse.locationOnScreen
                        if (next != last) onIntent(true)
                        last = next
                    }
                    PointerEventType.Scroll -> onIntent(false)
                    PointerEventType.Exit -> {
                        last = null
                        onIntent(false)
                        onHover(false)
                    }
                }
            }
        }
    }
