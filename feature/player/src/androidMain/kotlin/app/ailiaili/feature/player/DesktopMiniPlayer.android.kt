package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.KeyEvent

@Composable
internal actual fun DesktopMiniPlayer(
    title: String,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit,
    onFocusLost: () -> Unit,
    onKeyEvent: (KeyEvent) -> Boolean,
    content: @Composable () -> Unit,
) = Unit
