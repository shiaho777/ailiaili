package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import app.ailiaili.core.designsystem.stageIcon
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.QualityChange
import app.ailiaili.core.model.audioQnLabel
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.qnLabel
import app.ailiaili.core.player.PlaybackDiagnostics
import app.ailiaili.core.player.PlaybackRecovery
import app.ailiaili.core.player.PlaybackStall
import app.ailiaili.core.player.PlayerEngine
import kotlinx.coroutines.delay

internal data class PlaybackSnapshot(
    val status: String,
    val position: Long,
    val duration: Long,
    val buffered: Long?,
    val speed: Float,
    val diagnostics: List<Pair<String, String>> = emptyList(),
) {
    val elapsed = position.coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
    val ahead = buffered?.takeIf { duration > 0 && it >= elapsed }?.coerceAtMost(duration)?.minus(elapsed)
    val time = if (duration > 0) "${formatClock(elapsed)} / ${formatClock(duration)}" else formatClock(elapsed)
    val remaining = if (duration > 0) formatClock(remainingTime(elapsed, duration, speed)) else null
}

private val codecFormat = Regex("""(?:avc[13]|hvc1|hev1|av01|vp09|mp4a|ec-3)(?:[.][a-zA-Z0-9]{1,12}){0,10}""", RegexOption.IGNORE_CASE)

private fun codecLabel(code: String): String {
    if (!codecFormat.matches(code)) return "未知"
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

private fun selectionReason(info: PlayInfo): String? {
    val choice = info.selection ?: return null
    val reasons = buildList {
        when (choice.change) {
            QualityChange.Missing -> add("本次未返回 " + qnLabel(choice.requestedQn))
            QualityChange.Filtered -> add("设备兼容性筛选排除了请求档位的可用流")
            QualityChange.Unknown -> add("画质变化原因未知")
            null -> Unit
        }
        if (choice.restoredCandidates) add("全部候选被筛除，已保留原始列表尝试播放")
        choice.filteredCodec?.let {
            val skipped = codecLabel(it).substringBefore("  ·")
            val chosen = codecLabel(info.videoCodecs).substringBefore("  ·")
            add("设备筛掉了 $skipped，使用 $chosen")
        }
        if (choice.avoidedPcdn) add("已按屏蔽 PCDN 设置改选同档流")
        if (choice.singleFallback) add("回退到单文件流")
    }
    return reasons.takeIf { it.isNotEmpty() }?.joinToString("，")
}

internal fun playbackMetrics(metrics: PlaybackDiagnostics, local: Boolean) = buildList {
    if (!local) add("媒体首包" to (metrics.firstPacketMs?.let { "$it ms" } ?: "未采集"))
    add("播放首帧" to (metrics.firstFrameMs?.let { "$it ms" } ?: "未采集"))
    if (metrics.alternateStart) add("起播线路" to "备用连接")
    metrics.stall?.let {
        add("最近停顿" to when (it) {
            PlaybackStall.WaitingForData -> "缓冲耗尽，等待媒体数据"
            PlaybackStall.Buffering -> "播放器正在缓冲，原因未知"
            PlaybackStall.Video -> "画面未更新"
            PlaybackStall.Unknown -> "进度未推进，原因未知"
        })
    }
    metrics.recovery?.let {
        add("最近恢复操作" to when (it) {
            PlaybackRecovery.Backup -> "切换备用线路"
            PlaybackRecovery.Refetch -> "重新取流"
            PlaybackRecovery.SoftwareDecoder -> "切换软件解码"
            PlaybackRecovery.Reopen -> "重新打开媒体"
            PlaybackRecovery.AudioTrack -> "重新选择音轨"
        })
    }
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
        if (local == null) info?.selection?.requestedQn?.takeIf { it > 0 }?.let { add("请求画质" to qnLabel(it)) }
        (local?.qn ?: info?.actualQn)?.takeIf { it > 0 }?.let { add("实际画质" to qnLabel(it)) }
        if (local != null) {
            add("文件格式" to if (local.audioPath != null) "视频与音轨分开" else "单文件")
            if (local.storedBytes > 0) add("占用空间" to "%.1f MiB".format(java.util.Locale.ROOT, local.storedBytes / 1048576.0))
        } else if (info != null) {
            selectionReason(info)?.let { add("选流说明" to it) }
            info.requestMs?.let { add("取流耗时" to "$it ms") }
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
        diagnostics = if (live) emptyList() else playbackMetrics(engine.diagnostics, local != null),
    )
    val initial = remember(engine, info, local, live) { read() }
    val snapshot by produceState(initial, engine, info, local, live) {
        while (true) {
            value = read()
            delay(500)
        }
    }
    PlaybackReport(snapshot, facts + snapshot.diagnostics, live, onCopy, onDismiss)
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
                AliStageIconButton(stageIcon(if (copied) "check" else "copy"),
                    if (copied) "已复制播放信息" else "复制播放信息", {
                        onCopy(buildList {
                            add(snapshot.status)
                            if (!live) add(snapshot.time)
                            addAll(details)
                            facts.forEach { (label, value) -> add("$label  $value") }
                        }.joinToString("\n"))
                        copied = true
                    }, Modifier.size(48.dp))
                AliStageIconButton(stageIcon("x"), "关闭播放信息", onDismiss, Modifier.size(48.dp))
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
