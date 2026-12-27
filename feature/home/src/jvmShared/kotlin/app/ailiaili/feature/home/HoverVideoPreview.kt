package app.ailiaili.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.aliVideoScrim
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.player.VideoSurface

@Composable
fun HoverVideoPreview(item: VideoItem, modifier: Modifier = Modifier) {
    val settings by AppGraph.repo.settings.collectAsState()
    if (item.cid > 0 && !item.isLive && item.bvid.isNotBlank()) {
        LaunchedEffect(item.bvid) {
            kotlinx.coroutines.delay(250)
            AppGraph.repo.video(item.bvid)
        }
    }
    val muted = settings.previewMuted
    var retry by remember { mutableIntStateOf(0) }
    val playback = rememberFeedPlayback(item, allowed = true, volume = settings.previewVolume, retry = retry)
    Box(modifier) {
        if (playback.hasFrame && !playback.failed) VideoSurface(playback.engine, Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().aliVideoScrim(top = false).padding(top = 8.dp)) {
            if (playback.failed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AliStageIconButton(Icons.Filled.Replay, "重试预览", { retry++ }, Modifier.size(36.dp), overVideo = true)
                    Text("预览未能播放", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            } else PreviewTimeline(playback, item.durationSec, trackColor = Color.White) { current, duration, _, slider ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (playback.hasFrame) {
                        val (icon, label) = when {
                            playback.ended -> Icons.Filled.Replay to "重播预览"
                            playback.paused -> Icons.Filled.PlayArrow to "继续预览"
                            else -> Icons.Filled.Pause to "暂停预览"
                        }
                        AliStageIconButton(icon, label, playback::toggle, Modifier.size(32.dp), overVideo = true)
                    } else {
                        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            BiliBusyIndicator(Modifier.size(15.dp), color = Color.White)
                        }
                    }
                    val total = if (duration > 0) formatClock(duration) else item.durationText.ifBlank { "--:--" }
                    Text("${formatClock(current)} / $total", Modifier.weight(1f), color = Color.White,
                        style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    AliStageIconButton(
                        if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        if (muted) "开启预览声音" else "静音预览", ::togglePreviewMute,
                        Modifier.size(32.dp), overVideo = true,
                    )
                }
                slider(Modifier.fillMaxWidth().height(16.dp))
            }
        }
    }
}
