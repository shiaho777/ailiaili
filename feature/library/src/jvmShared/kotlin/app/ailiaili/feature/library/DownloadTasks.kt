package app.ailiaili.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.DownloadNetwork
import app.ailiaili.core.data.DownloadPhase
import app.ailiaili.core.data.DownloadTask
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.qnLabel
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val scope = rememberCoroutineScope()
    val firstQueued = tasks.firstOrNull { it.phase == DownloadPhase.Queued }?.request?.key
    LazyRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(DownloadTaskFilter.entries) { entry ->
            val count = tasks.count { entry.matches(it.phase) }
            BiliFilterChip(filter == entry, { onFilter(entry) }, { Text("${entry.label} $count") })
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("download-tasks").smoothWheelScroll(list, LocalWheelSpeed.current),
        state = list,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (visible.any { it.phase.canPause || it.phase.canResume || it.phase == DownloadPhase.Pausing }) {
            item(key = "batch-actions") {
                Column(Modifier.fillMaxWidth()) {
                    if (network != DownloadNetwork.Available && visible.any { it.phase.canPause || it.phase == DownloadPhase.Pausing }) {
                        Text(
                            if (network == DownloadNetwork.Metered) "等待非计费网络，连接后自动继续" else "等待网络连接，恢复后自动继续",
                            modifier = Modifier.padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    FlowRow(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (visible.any { it.phase.canPause }) {
                            TaskActionPill("暂停全部", { AppGraph.downloads.pauseAll() })
                        }
                        if (visible.any { it.phase == DownloadPhase.Paused }) {
                            TaskActionPill("继续已暂停", { AppGraph.downloads.resumeAll() })
                        }
                        if (visible.any { it.phase == DownloadPhase.Failed }) {
                            TaskActionPill("重试失败任务", { AppGraph.downloads.retryFailed() })
                        }
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty-filter") {
                AliStagePanel(Modifier.fillMaxWidth()) {
                    Text(filter.emptyMessage, style = MaterialTheme.typography.bodyMedium)
                    TaskActionPill("查看全部任务", { onFilter(DownloadTaskFilter.All) }, Modifier.padding(top = 10.dp))
                }
            }
        }
        items(visible, key = { it.request.key }) { task ->
            val saved = savedEntries[task.request.key]?.takeIf { it.videoPath == task.savedVideoPath }
            val canPrioritize = task.phase == DownloadPhase.Queued && task.request.key != firstQueued
            DownloadTaskCard(
                task, network, modifier = Modifier.animateItem(),
                onPrioritize = if (!canPrioritize) null else ({
                    scope.launch {
                        val moved = withContext(ioDispatcher) {
                            runCatching { AppGraph.downloads.prioritize(task.request.key) }
                        }
                        moved.onSuccess {
                            if (it) {
                                list.requestScrollToItem(0)
                                QuickActions.showToast("将优先下载该任务")
                            }
                        }.onFailure { QuickActions.showToast("无法保存队列顺序") }
                    }
                }),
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
                TaskActionPill("移除", {
                    discardKey = null
                    AppGraph.downloads.discard(task.request.key)
                })
            },
            dismissButton = { TaskActionPill("取消", { discardKey = null }) },
        )
    }
}

@Composable
private fun TaskActionPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = 38.dp)
            .clip(MaterialTheme.shapes.small)
            .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadTaskCard(
    task: DownloadTask, network: DownloadNetwork, modifier: Modifier, onPrioritize: (() -> Unit)?,
    onPlay: (() -> Unit)?, onDiscard: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val transferring = task.phase == DownloadPhase.Video || task.phase == DownloadPhase.Audio
    val showBytes = transferring || task.phase.canResume && task.savedVideoPath == null
    val bytesKnown = showBytes && task.total > 0
    val speed = task.bytesPerSecond.takeIf { transferring && it > 0 }
    val bytesLeft = task.total - task.done
    val remaining = if (speed != null && bytesLeft > 0) formatClock((bytesLeft * 1000.0 / speed).toLong()) else null
    val working = task.phase.isWorking
    val failed = task.phase == DownloadPhase.Failed
    val progressInk = when {
        failed -> colors.error
        working -> colors.primary
        else -> colors.outline
    }
    AliStagePanel(modifier.fillMaxWidth(), PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(68.dp, 44.dp).clip(MaterialTheme.shapes.small).background(colors.surfaceContainer),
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
                            task.exportPending && task.phase == DownloadPhase.Failed -> "已缓存，导出未完成"
                            task.exportPending && task.phase == DownloadPhase.Finalizing -> "正在导出"
                            task.savedVideoPath != null && task.phase == DownloadPhase.Failed -> "附加内容未完成"
                            task.savedVideoPath != null && task.phase == DownloadPhase.Finalizing -> "正在保存附加内容"
                            else -> phaseLabel(task.phase, network)
                        }
                        Text(status, style = MaterialTheme.typography.labelMedium, color = when {
                            failed -> colors.error
                            working -> colors.primary
                            else -> colors.onSurfaceVariant
                        })
                        Text(qnLabel(task.request.qn), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    }
                }
                if (onPrioritize != null) {
                    AliStageIconButton(Icons.Filled.VerticalAlignTop, "优先下载", onPrioritize)
                }
                if (task.phase.canPause) {
                    AliStageIconButton(Icons.Filled.Pause, "暂停下载", { AppGraph.downloads.pause(task.request.key) })
                }
            }
            task.error?.let { Text(it.removePrefix("下载失败，"), color = colors.error, style = MaterialTheme.typography.bodySmall) }
            if (bytesKnown) {
                val progress by animateFloatAsState(
                    targetValue = (task.done.toDouble() / task.total).toFloat().coerceIn(0f, 1f),
                    animationSpec = aliSpring(AliSpring.Snappy),
                    label = "download-progress",
                )
                LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = progressInk, trackColor = colors.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {},
                )
            } else if (transferring || task.phase == DownloadPhase.Finalizing) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().height(3.dp),
                    color = colors.primary, trackColor = colors.surfaceContainerHighest,
                )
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (onPlay != null) TaskActionPill("播放已缓存视频", onPlay)
                    if (task.phase.canResume) {
                        TaskActionPill(
                            when {
                                task.exportPending -> "重试导出"
                                task.savedVideoPath != null -> "补下附加内容"
                                task.phase == DownloadPhase.Failed -> "重试"
                                else -> "继续"
                            },
                            { AppGraph.downloads.resume(task.request.key) },
                        )
                        if (task.exportPending) {
                            TaskActionPill("另选目录", {
                                scope.launch {
                                    val destination = app.ailiaili.core.data.chooseDirectory() ?: return@launch
                                    withContext(ioDispatcher) {
                                        runCatching { AppGraph.downloads.retryExport(task.request.key, destination) }
                                    }.onFailure { QuickActions.showToast("无法保存导出目录，请重试") }
                                }
                            })
                        }
                        TaskActionPill("移除任务", onDiscard)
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
