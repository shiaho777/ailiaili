package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliHorizontalDivider
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.audioQnLabel
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.qnLabel
import app.ailiaili.core.player.PlayerEngine
import kotlinx.coroutines.delay

internal data class PlaybackSnapshot(
    val status: String,
    val position: Long,
    val duration: Long,
    val buffered: Long?,
    val speed: Float,
) {
    val elapsed = position.coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
    val ahead = buffered?.takeIf { duration > 0 && it >= elapsed }?.coerceAtMost(duration)?.minus(elapsed)
    val time = if (duration > 0) "${formatClock(elapsed)} / ${formatClock(duration)}" else formatClock(elapsed)
    val remaining = if (duration > 0) formatClock(remainingTime(elapsed, duration, speed)) else null
}

private fun codecLabel(code: String): String {
    val name = when (code.substringBefore('.').lowercase()) {
        "avc1", "avc3" -> "H.264"
        "hev1", "hvc1" -> "H.265 / HEVC"
        "av01" -> "AV1"
        "vp09" -> "VP9"
        "mp4a" -> if (code.startsWith("mp4a.40.")) "AAC" else null
        "ec-3" -> "Dolby Digital Plus"
        else -> null
    }
    return if (name == null) code else "$name  ·  $code"
}

internal fun playbackFacts(info: PlayInfo?, local: CacheEntry?, live: Boolean, desktop: Boolean, liveQuality: String?) =
    buildList {
        add("来源" to when {
            local != null -> "离线缓存"
            live -> "在线直播"
            else -> "在线视频"
        })
        add("播放引擎" to if (desktop) "VLC" else "Media3")
        if (live) {
            liveQuality?.takeIf { it.isNotBlank() }?.let { add("直播画质" to it) }
            return@buildList
        }
        (local?.qn ?: info?.actualQn)?.takeIf { it > 0 }?.let { add("实际画质" to qnLabel(it)) }
        if (local != null) {
            add("文件格式" to if (local.audioPath != null) "视频与音轨分开" else "单文件")
            if (local.storedBytes > 0) add("占用空间" to "%.1f MiB".format(java.util.Locale.ROOT, local.storedBytes / 1048576.0))
        } else if (info != null) {
            if (info.width > 0 && info.height > 0) add("分辨率" to "${info.width} × ${info.height}")
            if (info.videoCodecs.isNotBlank()) add("视频编码" to codecLabel(info.videoCodecs))
            if (info.audioCodecs.isNotBlank()) add("音频编码" to codecLabel(info.audioCodecs))
            if (info.audioQn > 0) add("音质" to audioQnLabel(info.audioQn))
        }
    }

@Composable
internal fun PlaybackInfoDialog(
    info: PlayInfo?,
    local: CacheEntry?,
    live: Boolean,
    desktop: Boolean,
    engine: PlayerEngine,
    liveQuality: String?,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val facts = remember(info, local, live, desktop, liveQuality) {
        playbackFacts(info, local, live, desktop, liveQuality)
    }
    fun read() = PlaybackSnapshot(
        status = when {
            engine.isSeekPending -> "跳转中"
            engine.isBuffering -> "缓冲中"
            engine.isPlaying -> if (live) "直播中" else "播放中"
            engine.duration > 0 && engine.currentPosition >= engine.duration -> "已播完"
            else -> "已暂停"
        },
        position = engine.currentPosition,
        duration = engine.duration.takeIf { it > 0 } ?: local?.durationMs ?: info?.durationMs ?: 0L,
        buffered = if (local == null) engine.bufferedPositionMs else null,
        speed = engine.playbackSpeed,
    )
    val initial = remember(engine, info, local, live) { read() }
    val snapshot by produceState(initial, engine, info, local, live) {
        while (true) {
            value = read()
            delay(500)
        }
    }
    PlaybackReport(snapshot, facts, live, onCopy, onDismiss)
}

@Composable
internal fun PlaybackReport(
    snapshot: PlaybackSnapshot,
    facts: List<Pair<String, String>>,
    live: Boolean,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    val details = buildList {
        if (!live) {
            add("倍速 ${speedLabel(snapshot.speed)}")
            snapshot.remaining?.let { add("还需 $it") }
            snapshot.ahead?.let { add("已缓冲 ${formatClock(it)}") }
        }
    }
    AliStageDialog(
        spacious = true,
        material = AliMaterial.Panel, onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("播放信息", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                AliStageIconButton(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    if (copied) "已复制播放信息" else "复制播放信息", {
                        onCopy(buildList {
                            add(snapshot.status)
                            if (!live) add(snapshot.time)
                            addAll(details)
                            facts.forEach { (label, value) -> add("$label  $value") }
                        }.joinToString("\n"))
                        copied = true
                    }, Modifier.size(48.dp))
                AliStageIconButton(Icons.Filled.Close, "关闭播放信息", onDismiss, Modifier.size(48.dp))
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Column(Modifier.fillMaxWidth().background(colors.surfaceContainerHigh, MaterialTheme.shapes.medium)
                    .padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(Modifier.size(8.dp).background(colors.primary, CircleShape))
                            Text(snapshot.status, color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
                        }
                        if (!live) Text(snapshot.time, color = colors.onSurface,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                    }
                    if (!live && snapshot.duration > 0) {
                        val progress = snapshot.elapsed.toFloat() / snapshot.duration
                        Box(Modifier.fillMaxWidth().height(5.dp).background(colors.outlineVariant, CircleShape)) {
                            snapshot.ahead?.let {
                                Box(Modifier.fillMaxHeight().fillMaxWidth((snapshot.elapsed + it).toFloat() / snapshot.duration)
                                    .background(colors.primary.copy(alpha = .35f), CircleShape))
                            }
                            Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(colors.primary, CircleShape))
                        }
                    }
                    if (details.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        details.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SelectionContainer {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth >= 288.dp * LocalDensity.current.fontScale) 2 else 1
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            facts.chunked(columns).forEachIndexed { index, row ->
                                if (index > 0) BiliHorizontalDivider(color = colors.outlineVariant)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    row.forEach { (label, value) ->
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(label, style = MaterialTheme.typography.labelMedium)
                                            Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                                                fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
    )
}
