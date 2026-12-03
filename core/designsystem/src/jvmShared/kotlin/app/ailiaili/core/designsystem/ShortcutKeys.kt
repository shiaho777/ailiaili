package app.ailiaili.core.designsystem

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.shortcutBinding

val LocalDesktopShortcuts = compositionLocalOf<Map<DesktopShortcut, String>> { emptyMap() }

private val shortcutKeyNames = buildMap {
    val letters = listOf(Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
        Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z)
    letters.forEachIndexed { index, key -> put(key, ('A' + index).toString()) }
    listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
        .forEachIndexed { index, key -> put(key, index.toString()) }
    listOf(Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6, Key.F7, Key.F8, Key.F9, Key.F10, Key.F11, Key.F12)
        .forEachIndexed { index, key -> put(key, "F${index + 1}") }
    put(Key.Spacebar, "Space")
    put(Key.DirectionLeft, "Left")
    put(Key.DirectionRight, "Right")
    put(Key.DirectionUp, "Up")
    put(Key.DirectionDown, "Down")
    put(Key.MoveHome, "Home")
    put(Key.MoveEnd, "End")
    put(Key.PageUp, "PageUp")
    put(Key.PageDown, "PageDown")
    put(Key.Minus, "Minus")
    put(Key.Equals, "Equals")
}

fun KeyEvent.shortcutChord(ignoreShift: Boolean = false): String? {
    val keyName = shortcutKeyNames[key] ?: return null
    return buildString {
        if (isCtrlPressed) append("Ctrl+")
        if (isAltPressed) append("Alt+")
        if (isShiftPressed && !ignoreShift) append("Shift+")
        if (isMetaPressed) append("Meta+")
        append(keyName)
    }
}

fun KeyEvent.desktopShortcut(overrides: Map<DesktopShortcut, String>, ignoreShift: Boolean = false): DesktopShortcut? {
    val binding = shortcutChord(ignoreShift) ?: return null
    return DesktopShortcut.entries.firstOrNull { overrides.shortcutBinding(it) == binding }
}
