package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowDecoration
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import app.ailiaili.core.data.DesktopHost
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.appIconPainter
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

internal actual fun revealDesktopPlayer() {
    DesktopHost.setMiniPlayerActive?.invoke(false)
}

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
) {
    val workArea = remember {
        DesktopHost.windowWorkArea?.invoke() ?: GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    }
    val margin = 16
    val width = minOf(416, workArea.width - margin * 2, (workArea.height - margin * 2) * 16 / 9).coerceAtLeast(16)
    val height = width * 9 / 16
    val state = rememberWindowState(
        width = width.dp,
        height = height.dp,
        position = WindowPosition(
            (workArea.x + workArea.width - width - margin).dp,
            (workArea.y + workArea.height - height - margin).dp,
        ),
    )
    val restore = rememberUpdatedState(onRestore)
    val focusLost = rememberUpdatedState(onFocusLost)
    Window(
        onCloseRequest = onClose,
        state = state,
        title = "ailiaili 小窗播放",
        icon = appIconPainter(),
        decoration = WindowDecoration.Undecorated(),
        alwaysOnTop = true,
        resizable = true,
        onKeyEvent = onKeyEvent,
    ) {
        DisposableEffect(window) {
            window.minimumSize = Dimension(minOf(width, 240), minOf(height, 135))
            val listener = object : WindowAdapter() {
                override fun windowLostFocus(event: WindowEvent) = focusLost.value()
            }
            window.addWindowFocusListener(listener)
            DesktopHost.restoreMiniPlayer = { restore.value() }
            DesktopHost.setMiniPlayerActive?.invoke(true)
            onDispose {
                window.removeWindowFocusListener(listener)
                DesktopHost.restoreMiniPlayer = null
                DesktopHost.setMiniPlayerActive?.invoke(false)
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            content()
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WindowDraggableArea(Modifier.weight(1f).heightIn(min = 40.dp)) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
                        Text(
                            title,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val playing = playingState.value
                val ended = endedState.value
                AliStageIconButton(
                    when {
                        ended -> Icons.Rounded.Replay
                        playing -> Icons.Filled.Pause
                        else -> Icons.Filled.PlayArrow
                    },
                    if (ended) "从头重播" else if (playing) "暂停" else "播放",
                    onClick = onTogglePlay,
                    overVideo = true,
                )
                AliStageIconButton(Icons.Filled.OpenInFull, "还原播放器", onRestore, overVideo = true)
                AliStageIconButton(Icons.Filled.Close, "关闭小窗", onClose, overVideo = true)
            }
        }
    }
}
