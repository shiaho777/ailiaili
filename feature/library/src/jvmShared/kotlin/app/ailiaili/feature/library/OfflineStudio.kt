package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OfflineStudio(
    account: String?, signedIn: Boolean, videos: List<OfflineVideo>, recent: List<ResumePlayback>,
    tasks: State<List<DownloadTask>>, visible: Boolean, onLibrary: () -> Unit,
    onAdd: () -> Unit, onPlay: (List<CacheEntry>) -> Unit, onQueued: (Int) -> Unit,
) {
    val library = remember(account) { AppGraph.library(account) }
    val plan by library.offlinePlan.collectAsState()
    val settings by AppGraph.repo.settings.collectAsState()
    val phases by remember(tasks) { derivedStateOf { tasks.value.associate { it.request.key to it.phase } } }
    val revision by AppGraph.playbackMemory.positionsRevision.collectAsState()
    val allowed = rememberVideoFilter()
    var later by remember { mutableStateOf<List<VideoItem>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var importCount by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val byKey = remember(videos) { videos.associateBy { it.entry.key } }
    val selected = remember(plan, byKey, phases, revision) {
        plan.items.map { item ->
            val file = byKey[item.partKey]
            PlanVideo(item, file?.entry, phases[item.partKey], file?.position ?: AppGraph.playbackMemory.read(item.bvid, item.cid, account))
        }
    }
    val sources = remember(videos, recent, later, phases, revision, allowed) {
        val cached = videos.map { it.asPlanItem() }
        val resumed = recent.map {
            it.video.copy(durationSec = (it.durationMs / 1000).toInt(),
                title = listOf(it.video.title, it.partLabel).filter(String::isNotBlank).distinct().joinToString(" · "))
        }
        fun choices(items: List<VideoItem>) = items.distinctBy { it.partKey }.map { item ->
            val file = byKey[item.partKey]
            PlanVideo(item, file?.entry, phases[item.partKey], file?.position ?: AppGraph.playbackMemory.read(item.bvid, item.cid, account))
        }
        listOf(choices(cached), choices(resumed), choices(later.orEmpty().filter {
            !it.isLive && it.bvid.isNotBlank() && allowed(it)
        }))
    }
    fun save(next: OfflinePlan) {
        if (saving) return
        saving = true
        scope.launch {
            if (!library.savePlan(next)) QuickActions.showToast("片单保存失败，请检查本机存储")
            saving = false
        }
    }
    fun readLater() {
        if (loading) return
        if (!signedIn) {
            message = "登录后可以从稍后再看选片"
            return
        }
        loading = true
        message = null
        scope.launch {
            AppGraph.repo.watchLater().onSuccess { later = it }
                .onFailure { message = it.message ?: "读取稍后再看失败" }
            loading = false
        }
    }
    if (importing) {
        val importScope = rememberCoroutineScope()
        var fetching by remember { mutableStateOf(false) }
        var feedback by remember { mutableStateOf<String?>(null) }
        AliStageDialog(
            onDismissRequest = { importing = false },
            title = { Text("批量加入片单") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(input, { input = it; feedback = null }, Modifier.fillMaxWidth(),
                        enabled = !fetching, placeholder = { Text("每行一个视频链接、BV 号或 av 号") }, minLines = 3, maxLines = 6)
                    Text(feedback ?: "支持带分 P 的链接。加入片单后再按需下载。", style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { TextButton({ importing = false }) { Text("取消") } },
            confirmButton = { TextButton({
                fetching = true
                val lines = input.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
                importScope.launch {
                    val valid = mutableListOf<VideoItem>()
                    val failed = mutableListOf<String>()
                    for ((index, line) in lines.withIndex()) {
                        ensureActive()
                        feedback = "正在读取 ${index + 1} / ${lines.size}"
                        runCatching { planLink(line, AppGraph.repo) }.onSuccess { valid.add(it) }.onFailure { failed.add(line) }
                    }
                    ensureActive()
                    val all = (plan.items + valid).distinctBy { it.partKey }
                    val added = all.size - plan.items.size
                    if (added == 0 || library.savePlan(plan.copy(items = all))) {
                        if (added > 0) importCount++
                        input = failed.joinToString("\n")
                        feedback = "已加入 $added 条，剩下 ${failed.size} 行无法识别或暂时不可用"
                        if (failed.isEmpty()) {
                            importing = false
                            QuickActions.showToast(if (added > 0) "已加入 $added 条" else "这些视频已在片单中")
                        }
                    } else feedback = "保存失败，请重试"
                    fetching = false
                }
            }, enabled = input.isNotBlank() && !fetching) { Text("加入片单") } },
        )
    }
    if (confirm) {
        PlanDownloadDialog(selected, settings, { confirm = false }) { requests ->
            confirm = false
            saving = true
            scope.launch {
                val result = withContext(ioDispatcher) {
                    runCatching {
                        check(AppGraph.repo.session.value.accountKey == account)
                        val existing = AppGraph.cache.list().mapTo(hashSetOf()) { it.key }
                        AppGraph.downloads.enqueue(requests.filterNot { it.key in existing })
                    }
                }
                saving = false
                result.onSuccess {
                    if (it > 0 && settings.backgroundDownloads) requestNotifications(firstUseOnly = true)
                    onQueued(it)
                }.onFailure { QuickActions.showToast("未能加入下载队列，请检查账号和存储空间") }
            }
        }
    }
    OfflinePlanner(
        plan, selected, sources, phases.size, visible, saving, settings.autoPlayNext,
        loading, message, later != null, ::readLater, ::save,
        onResolve = { item ->
            saving = true
            scope.launch {
                val result = runCatching { planLink(item.bvid, AppGraph.repo) }
                ensureActive()
                saving = false
                result.onSuccess { resolved ->
                    later = later?.map { if (it.partKey == item.partKey) resolved else it }
                    if (plan.items.none { it.partKey == resolved.partKey }) save(plan.copy(items = plan.items + resolved))
                }
                    .onFailure { QuickActions.showToast("未能读取分 P，请稍后重试") }
            }
        },
        onLibrary, onAdd, { importing = true }, { confirm = true }, onPlay, importCount, signedIn,
    )
}

@Composable
private fun PlanDownloadDialog(
    selected: List<PlanVideo>, settings: AppSettings, dismiss: () -> Unit, start: (List<DownloadRequest>) -> Unit,
) {
    var quality by remember { mutableIntStateOf(settings.downloadQuality.takeIf { it > 0 } ?: 80) }
    var danmaku by remember { mutableStateOf(settings.downloadDanmaku) }
    var subtitles by remember { mutableStateOf(settings.downloadSubtitles) }
    val requests = offlineRequests(selected, quality, settings.downloadDir, danmaku, subtitles)
    AliStageDialog(
        onDismissRequest = dismiss, title = { Text("下载片单 · ${requests.size} 项") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("跳过已缓存和队列中的视频。实际画质取决于视频和账号权限。", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(32, 64, 80, 116, 120) + quality).distinct().sorted().filterNot { it in unplayableQns }.forEach { qn ->
                        BiliFilterChip(quality == qn, { quality = qn }, { Text(qnLabel(qn)) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiliFilterChip(subtitles, { subtitles = !subtitles }, { Text("同时缓存字幕") })
                    BiliFilterChip(danmaku, { danmaku = !danmaku }, { Text("同时缓存弹幕") })
                }
            }
        },
        dismissButton = { TextButton(dismiss) { Text("取消") } },
        confirmButton = { TextButton({ start(requests) }, enabled = requests.isNotEmpty()) { Text("加入下载队列") } },
    )
}
