package app.ailiaili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import app.ailiaili.core.designsystem.AliStageSeekBar
import app.ailiaili.core.model.formatClock
import kotlinx.coroutines.delay

@Composable
internal fun PreviewTimeline(
    playback: FeedPlayback?,
    durationSec: Int,
    trackColor: Color = Color.Unspecified,
    content: @Composable (current: Long, duration: Long, seeking: Boolean, slider: @Composable (Modifier) -> Unit) -> Unit,
) {
    val fallback = durationSec * 1000L
    var duration by remember(playback, fallback) { mutableLongStateOf(fallback) }
    var position by remember(playback) { mutableLongStateOf(0L) }
    var draft by remember(playback) { mutableFloatStateOf(-1f) }
    LaunchedEffect(playback, playback?.ready, fallback) {
        if (playback == null || !playback.ready) return@LaunchedEffect
        while (true) {
            val reported = playback.engine.duration
            duration = if (reported > 0) reported else fallback
            if (!playback.engine.isSeekPending) position = playback.engine.currentPosition.coerceAtLeast(0L)
            delay(250)
        }
    }
    val current = if (draft >= 0f) (draft * duration).toLong() else position
    val fraction = if (duration > 0) (current.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val enabled = playback?.hasFrame == true && !playback.failed && duration > 0
    val slider: @Composable (Modifier) -> Unit = { modifier ->
        AliStageSeekBar(
            value = fraction,
            onValueChange = { draft = it },
            onValueChangeFinished = {
                if (draft >= 0 && playback != null) {
                    position = (draft * duration).toLong()
                    playback.engine.seekTo(position)
                }
                draft = -1f
            },
            modifier = modifier.semantics {
                contentDescription = "播放进度"
                stateDescription = "${formatClock(current)} / ${formatClock(duration)}"
            },
            enabled = enabled,
            activeColor = trackColor,
        )
    }
    content(current, duration, draft >= 0f, slider)
}
