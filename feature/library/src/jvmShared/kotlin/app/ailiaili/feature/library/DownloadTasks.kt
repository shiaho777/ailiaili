package app.ailiaili.feature.library

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.DownloadNetwork
import app.ailiaili.core.data.DownloadPhase
import app.ailiaili.core.data.DownloadTask
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.LocalAliReducedMotion
import app.ailiaili.core.designsystem.withItemMotion
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.qnLabel
import coil3.compose.AsyncImage

internal enum class DownloadTaskFilter(val label: String, val emptyMessage: String) {
    All("全部", "队列为空"),
    Active("进行中", "没有进行中的任务"),
    Paused("已暂停", "没有暂停的任务"),
    Failed("失败", "没有失败的任务");

    fun matches(phase: DownloadPhase): Boolean = when (this) {
        All -> true
        Active -> phase.isWorking || phase == DownloadPhase.Queued
        Paused -> phase == DownloadPhase.Paused
        Failed -> phase == DownloadPhase.Failed
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DownloadTaskList(
    tasks: List<DownloadTask>,
    network: DownloadNetwork,
    list: LazyListState,
    filter: DownloadTaskFilter,
    savedEntries: Map<String, CacheEntry>,
    onPlay: (CacheEntry) -> Unit,
    onFilter: (DownloadTaskFilter) -> Unit,
    onOpenCache: () -> Unit,
) {
    var discardKey by remember { mutableStateOf<String?>(null) }
    val discard = tasks.firstOrNull { it.request.key == discardKey && it.phase.canResume }
    LaunchedEffect(discardKey, discard?.request?.key) {
        if (discard == null) discardKey = null
    }
    if (tasks.isEmpty()) {
        AliStageNotice(
            "队列为空", "可从播放器添加视频或分 P。完成后会显示在「已缓存」。", Icons.Filled.Download,
            actionLabel = "查看已缓存", onAction = onOpenCache,
        )
        return
    }
    val visible = tasks.filter { filter.matches(it.phase) }
    LazyColumn(
        modifier = Modifier.smoothWheelScroll(list, LocalWheelSpeed.current),
        state = list,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "batch-actions") {
            AliStagePanel(Modifier.fillMaxWidth(), PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DownloadTaskFilter.entries.forEach { entry ->
                        val count = tasks.count { entry.matches(it.phase) }
                        BiliFilterChip(
                            selected = filter == entry,
                            onClick = { onFilter(entry) },
                            label = { Text("${entry.label} $count") },
                        )
                    }
                }
                if (network != DownloadNetwork.Available && visible.any { it.phase.canPause || it.phase == DownloadPhase.Pausing }) {
                    Text(
                        if (network == DownloadNetwork.Metered) "等待非计费网络，连接后自动继续" else "等待网络连接，恢复后自动继续",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (visible.any { it.phase.canPause }) {
                        TextButton(onClick = AppGraph.downloads::pauseAll) { Text("暂停全部") }
                    }
                    if (visible.any { it.phase == DownloadPhase.Paused }) {
                        TextButton(onClick = AppGraph.downloads::resumeAll) { Text("继续已暂停") }
                    }
                    if (visible.any { it.phase == DownloadPhase.Failed }) {
                        TextButton(onClick = AppGraph.downloads::retryFailed) { Text("重试失败任务") }
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty-filter") {
                AliStagePanel(Modifier.fillMaxWidth()) {
                    Text(filter.emptyMessage, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { onFilter(DownloadTaskFilter.All) }) { Text("查看全部任务") }
                }
            }
        }
        items(visible, key = { it.request.key }) { task ->
            val saved = if (task.savedVideoPath == null) null else savedEntries[task.request.key]
            DownloadTaskCard(
                task, network, modifier = Modifier.withItemMotion { animateItem() },
                onPlay = saved?.let { { onPlay(it) } }, onDiscard = { discardKey = task.request.key },
            )
        }
    }
    discard?.let { task ->
        AliStageDialog(
            onDismissRequest = { discardKey = null },
            title = { Text("移除下载任务？") },
            text = {
                val title = task.request.title.ifBlank { task.request.bvid }
                Text(if (task.savedVideoPath != null) "「$title」的视频会保留在已缓存中。" else "将清除「$title」的未完成文件。")
            },
            confirmButton = {
                TextButton(onClick = {
                    discardKey = null
                    AppGraph.downloads.discard(task.request.key)
                }) { Text("移除") }
            },
            dismissButton = { TextButton(onClick = { discardKey = null }) { Text("取消") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadTaskCard(
    task: DownloadTask, network: DownloadNetwork, modifier: Modifier, onPlay: (() -> Unit)?, onDiscard: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val transferring = task.phase == DownloadPhase.Video || task.phase == DownloadPhase.Audio
    val showBytes = transferring || task.phase.canResume && task.savedVideoPath == null
    val bytesKnown = showBytes && task.total > 0
    val reducedMotion = LocalAliReducedMotion.current
    val speed = task.bytesPerSecond.takeIf { transferring && it > 0 }
    val bytesLeft = task.total - task.done
    val remaining = if (speed != null && bytesLeft > 0) formatClock((bytesLeft * 1000.0 / speed).toLong()) else null
    AliStagePanel(modifier.fillMaxWidth(), PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(80.dp, 48.dp).clip(MaterialTheme.shapes.small).background(colors.surfaceContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                    if (task.request.cover.isNotBlank()) {
                        AsyncImage(cdnThumb(task.request.cover, 192), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(task.request.title.ifBlank { task.request.bvid }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        val status = when {
                            task.savedVideoPath != null && task.phase == DownloadPhase.Failed -> "附加内容未完成"
                            task.savedVideoPath != null && task.phase == DownloadPhase.Finalizing -> "正在保存附加内容"
                            else -> phaseLabel(task.phase, network)
                        }
                        Text(status, style = MaterialTheme.typography.labelMedium, color = when {
                            task.phase == DownloadPhase.Failed -> colors.error
                            transferring -> colors.primary
                            else -> colors.onSurfaceVariant
                        })
                        Text(qnLabel(task.request.qn), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    }
                }
                if (task.phase.canPause) {
                    AliStageIconButton(Icons.Filled.Pause, "暂停下载", { AppGraph.downloads.pause(task.request.key) })
                }
            }
            task.error?.let { Text(it.removePrefix("下载失败，"), color = colors.error, style = MaterialTheme.typography.bodySmall) }
            if (bytesKnown) {
                key(task.phase) {
                    val progress = animateFloatAsState(
                        (task.done.toDouble() / task.total).toFloat().coerceIn(0f, 1f),
                        animationSpec = if (reducedMotion) snap() else tween(125, easing = LinearEasing),
                        label = "download-progress",
                    )
                    LinearProgressIndicator(
                        progress = { progress.value }, modifier = Modifier.fillMaxWidth().height(3.dp),
                        trackColor = colors.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {},
                    )
                }
            } else if (!reducedMotion && (transferring || task.phase == DownloadPhase.Finalizing)) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), trackColor = colors.surfaceContainerHighest)
            }
            val details = listOfNotNull(
                when {
                    bytesKnown -> "${formatBytes(task.done)} / ${formatBytes(task.total)}"
                    showBytes && task.done > 0 -> "已下载 ${formatBytes(task.done)}"
                    else -> null
                },
                speed?.let { "${formatBytes(it)}/s" },
                remaining?.let { "当前轨道约 $it" },
            )
            if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.onSurfaceVariant)
            if (task.phase.canResume || onPlay != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onPlay != null) TextButton(onClick = onPlay) { Text("播放已缓存视频") }
                    if (task.phase.canResume) {
                        TextButton(onClick = { AppGraph.downloads.resume(task.request.key) }) {
                            Text(if (task.savedVideoPath != null) "补下附加内容" else if (task.phase == DownloadPhase.Failed) "重试" else "继续")
                        }
                        TextButton(onClick = onDiscard) { Text("移除任务") }
                    }
                }
            }
        }
    }
}

private fun phaseLabel(phase: DownloadPhase, network: DownloadNetwork): String = when (phase) {
    DownloadPhase.Queued -> when (network) {
        DownloadNetwork.Available -> "等待下载"
        DownloadNetwork.Offline -> "等待连接"
        DownloadNetwork.Metered -> "等待非计费网络"
    }
    DownloadPhase.Resolving -> "正在获取线路"
    DownloadPhase.Video -> "正在下载画面"
    DownloadPhase.Audio -> "正在下载音轨"
    DownloadPhase.Pausing -> "正在暂停"
    DownloadPhase.Paused -> "已暂停"
    DownloadPhase.Finalizing -> "正在保存文件"
    DownloadPhase.Failed -> "下载失败"
    DownloadPhase.Removing -> "正在清理"
}
