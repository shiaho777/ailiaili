package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.input.key.KeyEvent

internal expect fun revealDesktopPlayer()

@Composable
internal expect fun DesktopMiniPlayer(
    title: String,
    playingState: State<Boolean>,
    endedState: State<Boolean>,
    onTogglePlay: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit,
    onFocusLost: () -> Unit,
    onKeyEvent: (KeyEvent) -> Boolean,
    content: @Composable () -> Unit,
)
