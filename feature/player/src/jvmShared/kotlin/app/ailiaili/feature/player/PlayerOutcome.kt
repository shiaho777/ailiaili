package app.ailiaili.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliVideoAction
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.model.QUEUE_COUNTDOWN_SECONDS

@Composable
internal fun PlayerOutcome(
    error: String?,
    nextTitle: String?,
    seconds: Int,
    onReplay: () -> Unit,
    onAdvance: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    mini: Boolean = false,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (error == null && nextTitle == null) .28f else .48f)),
        contentAlignment = Alignment.Center,
    ) {
        val compact = maxHeight < 300.dp || maxWidth < 360.dp
        val short = maxHeight < 240.dp
        Column(
            Modifier.widthIn(max = 480.dp)
                .padding(horizontal = 12.dp)
                .padding(top = if (mini) 44.dp else 0.dp, bottom = if (mini) 0.dp else if (compact) 38.dp else 12.dp)
                .feedbackEntrance(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 10.dp),
        ) {
            when {
                error != null -> {
                    AliVideoText(error, style = MaterialTheme.typography.bodyMedium, maxLines = if (short) 1 else 3)
                    AliVideoAction("重试", Icons.Rounded.Refresh, onRetry, compact = compact, primary = true)
                }
                nextTitle != null -> {
                    val remaining = remember(nextTitle) { Animatable(seconds.toFloat()) }
                    LaunchedEffect(seconds) {
                        remaining.snapTo(seconds.toFloat())
                        remaining.animateTo(seconds - 1f, tween(1000, easing = LinearEasing))
                    }
                    if (!short) AliVideoText("$seconds 秒后播放", style = MaterialTheme.typography.labelMedium)
                    AliVideoText(
                        if (short) "${seconds}秒后 · $nextTitle" else nextTitle,
                        style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                        maxLines = if (compact) 1 else 2,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 16.dp),
                    ) {
                        AliVideoAction("重播", Icons.Rounded.Replay, onReplay, compact = compact)
                        AliVideoAction("立即播放", Icons.Rounded.PlayArrow, onAdvance, compact = compact, primary = true) {
                            remaining.value / QUEUE_COUNTDOWN_SECONDS
                        }
                        AliVideoAction("取消", Icons.Rounded.Close, onCancel, compact = compact)
                    }
                }
                else -> AliVideoAction("重播", Icons.Rounded.Replay, onReplay, primary = true, compact = short)
            }
        }
    }
}
