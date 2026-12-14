package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
internal fun WatchLaterAdd(
    items: List<VideoItem>, resolve: suspend (String) -> VideoItem, add: suspend (VideoItem) -> Result<Unit>,
    close: () -> Unit, added: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<VideoItem?>(null) }
    var reading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val item = preview
    val exists = item != null && items.any { it.bvid == item.bvid || it.aid == item.aid }
    AliStageDialog(
        onDismissRequest = { if (!saving) close() }, title = { Text("添加到稍后再看") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(input, { input = it; preview = null; error = null }, Modifier.fillMaxWidth(),
                    enabled = !reading && !saving, placeholder = { Text("视频链接、BV 号或 av 号") }, maxLines = 3)
                if (item != null) {
                    VideoListRow(item.title, item.cover, {}, badge = if (item.durationSec > 0) formatClock(item.durationSec * 1000L) else "",
                        coverWidth = 88.dp, panel = true, videoActions = false)
                    Text(if (exists) "这个视频已在列表里。" else "将整条视频加入当前账号的稍后再看。", style = MaterialTheme.typography.bodyMedium)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(close, enabled = !saving) { Text("取消") } },
        confirmButton = {
            TextButton({
                error = null
                if (item == null) {
                    reading = true
                    scope.launch {
                        val result = runCatching { resolve(input.trim()) }
                        ensureActive()
                        reading = false
                        preview = result.getOrNull()?.takeIf { it.aid > 0 }
                        if (preview == null) error = "未能读取视频，请检查链接和网络后重试。"
                    }
                } else {
                    saving = true
                    scope.launch {
                        val result = add(item)
                        ensureActive()
                        saving = false
                        result.onSuccess { added() }.onFailure { error = it.message ?: "添加失败，请重试" }
                    }
                }
            }, enabled = input.isNotBlank() && !reading && !saving && !exists) {
                Text(when {
                    reading -> "正在读取…"
                    saving -> "正在添加…"
                    item == null -> "预览视频"
                    else -> "确认添加"
                })
            }
        },
    )
}
