package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.input.key.KeyEvent

internal actual fun revealDesktopPlayer() = Unit

@Composable
internal actual fun DesktopMiniPlayer(
    title: String,
    playingState: State<Boolean>,
    endedState: State<Boolean>,
    onTogglePlay: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit,
    onFocusLost: () -> Unit,
    onKeyEvent: (KeyEvent) -> Boolean,
    content: @Composable () -> Unit,
) = Unit
