package app.ailiaili.feature.mine

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*

@Composable
internal fun DownloadStatus(open: () -> Unit) {
    val queue = AppGraph.downloads
    val tasks by queue.tasks.collectAsState()
    val task = tasks.firstOrNull { it.phase.isWorking } ?: tasks.firstOrNull() ?: return
    val status = when (task.phase) {
        DownloadPhase.Queued -> "等待下载"
        DownloadPhase.Pausing -> "正在暂停"
        DownloadPhase.Paused -> "已暂停"
        DownloadPhase.Failed -> "下载失败"
        DownloadPhase.Removing -> "正在移除"
        DownloadPhase.Finalizing -> "正在保存"
        else -> "正在下载"
    }
    AliStagePanel(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
        BiliSectionHeader(status, "全部任务 · ${tasks.size}", onAction = open)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).mineButton("查看下载任务", open).padding(vertical = 6.dp)) {
                Text(task.request.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                if (task.total > 0) {
                    val ratio = (task.done.toFloat() / task.total).coerceIn(0f, 1f)
                    LinearProgressIndicator({ ratio }, Modifier.fillMaxWidth().padding(top = 8.dp), drawStopIndicator = {})
                }
            }
            val key = task.request.key
            if (task.phase.canPause) AliStageIconButton(Icons.Filled.Pause, "暂停下载", { queue.pause(key) })
            if (task.phase.canResume) AliStageIconButton(Icons.Filled.PlayArrow, "继续下载", { queue.resume(key) })
        }
    }
}
