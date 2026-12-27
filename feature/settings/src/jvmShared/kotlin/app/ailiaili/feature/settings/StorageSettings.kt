package app.ailiaili.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.qnLabel
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Usage(val count: Int, val video: Long, val covers: Long, val memory: Long)

internal fun storageSize(bytes: Long): String {
    val unit = when {
        bytes >= 1L.shl(30) -> 3
        bytes >= 1L.shl(20) -> 2
        bytes >= 1024 -> 1
        else -> return "$bytes B"
    }
    val value = (bytes * 10.0 / (1L shl (10 * unit))).roundToLong() / 10.0
    return "${value.toString().removeSuffix(".0")} ${listOf("B", "KB", "MB", "GB")[unit]}"
}

@Composable
internal fun SettingsPane.StorageSettings(openCache: () -> Unit, notifyChanged: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val revision by AppGraph.downloads.completedRevision.collectAsState()
    val context = coil3.compose.LocalPlatformContext.current
    val loader = remember(context) { coil3.SingletonImageLoader.get(context) }
    var usage by remember { mutableStateOf<Usage?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var clearing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<String, AppSettings>?>(null) }
    fun preview(local: Boolean) {
        scope.launch {
            val json = try {
                if (local) withContext(ioDispatcher) {
                    readSettingsBackup(java.io.File(appStorageDir().absolutePath, SETTINGS_BACKUP_NAME))
                } else readTextFile() ?: return@launch
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ImportTooLarge) {
                QuickActions.showToast(e.message.orEmpty())
                return@launch
            } catch (_: Exception) {
                QuickActions.showToast(if (local) "无法读取本机备份，请先导出设置" else "无法读取备份文件")
                return@launch
            }
            val backup = withContext(ioDispatcher) { runCatching { previewSettingsBackup(json) }.getOrNull() }
            if (backup == null) QuickActions.showToast("无法识别备份格式，当前设置未更改")
            else pending = json to backup
        }
    }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(revision, prefs.downloadDir, refresh) {
        failed = false
        usage = withContext(ioDispatcher) {
            runCatching {
                val entries = AppGraph.cache.list()
                val covers = loader.diskCache?.size ?: 0L
                Usage(entries.size, entries.sumOf { it.storedBytes }, covers, loader.memoryCache?.size ?: 0L)
            }.getOrNull()
        }
        failed = usage == null
    }
    fun setLocation(path: String) {
        AppGraph.cache.setExtraRoot(path)
        update { it.copy(downloadDir = path) }
    }
    SettingsCard("存储用量", Icons.Filled.Storage, anchor(SettingTarget.Cache), action = {
        AliStageIconButton(Icons.Filled.Refresh, "重新计算用量", { refresh++ })
    }) {
        val data = usage
        val colors = MaterialTheme.colorScheme
        if (data == null) BiliSettingsNote(if (failed) "暂时无法统计，点刷新重试" else "正在统计文件…")
        else {
            val total = data.video + data.covers
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StageValue("磁盘占用  ${storageSize(total)}", MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                val share by animateFloatAsState(
                    if (total == 0L) 0f else data.video.toFloat() / total,
                    animationSpec = if (reduceAppearanceMotion()) snap() else aliSpring(),
                    label = "video-cache-share",
                )
                BiliMeter(
                    share,
                    Modifier.fillMaxWidth().height(9.dp).semantics { contentDescription = "已下载视频占磁盘缓存的比例" },
                    trackColor = if (total == 0L) colors.surfaceContainer else colors.primary.copy(alpha = .32f),
                )
            }
            BiliSettingsRow("已下载的视频", supporting = "${data.count} 个视频 · ${storageSize(data.video)}",
                icon = Icons.Filled.Download, onClick = openCache)
            BiliSettingsRow("封面缓存", supporting = "磁盘 ${storageSize(data.covers)} · 内存 ${storageSize(data.memory)}", icon = Icons.Filled.Photo) {
                BiliTextButton(onClick = { confirm = true }, enabled = !clearing && (data.covers > 0L || data.memory > 0L)) {
                    Text(if (clearing) "清除中…" else "清除")
                }
            }
        }
    }
    StageOverlayWhen(confirm) {
        ConfirmSetting("清除封面缓存？", "仅清除本地图片，已下载的视频、字幕和弹幕都会保留。", "清除", { confirm = false }) {
            scope.launch {
                clearing = true
                try {
                    val ok = withContext(ioDispatcher) {
                        runCatching {
                            loader.memoryCache?.clear()
                            loader.diskCache?.clear()
                            imageCacheDirs().drop(1).forEach { if (it.exists()) it.deleteRecursively() }
                        }.isSuccess
                    }
                    QuickActions.showToast(if (ok) "已清除封面缓存" else "清除失败，请重试")
                    refresh++
                } finally { clearing = false }
            }
        }
    }
    SettingsCard("下载偏好", Icons.Filled.FileDownload) {
        ChoicePicker("默认下载画质", prefs.downloadQuality, listOf(0) + qualities,
            { if (it == 0) "跟随播放" else qnLabel(it) }, anchor(SettingTarget.Download), "添加任务时可以改选") { qn ->
            update { it.copy(downloadQuality = qn) }
        }
        BiliSettingsRow("下载保存位置", anchor(SettingTarget.Location), supporting = when {
            prefs.downloadDir.startsWith("content://") -> "完成后复制到所选目录，应用内保留缓存"
            prefs.downloadDir.isNotBlank() -> prefs.downloadDir
            desktop -> "应用缓存"
            else -> "应用缓存，可另选目录导出副本"
        }, onClick = { scope.launch { chooseDirectory()?.let(::setLocation) } }) {
            if (prefs.downloadDir.isNotBlank()) BiliTextButton(onClick = { setLocation("") }) { Text("重置") }
            Icon(Icons.Filled.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
        }
        if (!desktop) {
            BiliSwitchRow("在后台继续下载", prefs.backgroundDownloads, { on ->
                update { it.copy(backgroundDownloads = on) }
                if (on) scope.launch {
                    val allowed = requestNotifications()
                    notifyChanged(allowed)
                    if (!allowed) QuickActions.showToast("下载会继续，可在系统设置中允许进度通知")
                }
            }, anchor(SettingTarget.Background), "在通知栏查看进度或暂停下载")
            BiliSwitchRow("仅在非计费网络下载", prefs.unmeteredDownloads, { on -> update { it.copy(unmeteredDownloads = on) } },
                anchor(SettingTarget.Metered), "切到计费网络时暂停，恢复后继续")
        }
        BiliSwitchRow("同时缓存字幕", prefs.downloadSubtitles, { on -> update { it.copy(downloadSubtitles = on) } },
            anchor(SettingTarget.Extras))
        BiliSwitchRow("同时缓存弹幕", prefs.downloadDanmaku, { on -> update { it.copy(downloadDanmaku = on) } })
    }
    SettingsCard("设置备份", Icons.Filled.Backup, anchor(SettingTarget.Backup)) {
        BiliSettingsRow("导出设置", supporting = "保存为 JSON 文件，不含登录凭据", icon = Icons.Filled.Upload,
            onClick = { scope.launch {
                val limit = ImportKind.Backup.limit
                val json = withContext(ioDispatcher) {
                    AppGraph.repo.exportSettingsJson().takeIf {
                        it.length <= limit / 3 || (it.length <= limit && it.encodeToByteArray().size <= limit)
                    }
                }
                if (json == null) {
                    QuickActions.showToast("设置备份超过 ${limit / 1024 / 1024} MB，未导出")
                    return@launch
                }
                val path = saveTextFile(SETTINGS_BACKUP_NAME, json)
                QuickActions.showToast(if (path != null) "设置已导出" else "未导出设置")
            } })
        BiliSettingsRow("导入设置", supporting = "选择 JSON 备份文件，预览后再导入",
            icon = Icons.Filled.Download, onClick = { preview(false) })
        if (!desktop) BiliSettingsRow("恢复本机备份", supporting = "使用上次在本机导出的设置",
            icon = Icons.Filled.Restore, onClick = { preview(true) })
    }
    StageOverlay(pending) { (json, backup) ->
        val summary = listOf(SettingTarget.Start, SettingTarget.Quality, SettingTarget.Download, SettingTarget.Proxy)
            .joinToString("\n") { "${it.label}    ${it.summary(backup)}" }
        ConfirmSetting("使用备份覆盖设置？", "$summary\n\n将替换全部偏好设置，保留登录状态和已下载的视频。",
            "导入", { pending = null }) {
            scope.launch {
                val result = withContext(ioDispatcher) {
                    AppGraph.repo.importSettingsJson(json).onSuccess {
                        AppGraph.cache.setExtraRoot(AppGraph.repo.settings.value.downloadDir)
                        AppGraph.repo.invalidateCdn()
                    }
                }
                QuickActions.showToast(if (result.isSuccess) "设置已导入" else "导入失败，当前设置未更改，请检查存储空间")
            }
        }
    }
}
