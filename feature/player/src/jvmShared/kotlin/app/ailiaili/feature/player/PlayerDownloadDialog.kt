package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun toggleMissing(selected: Set<Long>, missing: Set<Long>): Set<Long> =
    if (selected.containsAll(missing)) selected - missing else selected + missing

internal fun downloadParts(detail: VideoDetail, currentCid: Long) =
    detail.pages.filter { it.cid > 0 }.distinctBy { it.cid }.ifEmpty {
        listOf(VideoPage(currentCid, 1, detail.title, detail.durationSec)).filter { it.cid > 0 }
    }

internal fun buildRequests(
    detail: VideoDetail, parts: List<VideoPage>, chosen: Set<Long>, currentCid: Long, episodeId: Long,
    quality: Int, destination: String?, danmaku: Boolean, subtitles: Boolean,
) = parts.filter { it.cid in chosen }.map { part ->
    DownloadRequest(
        bvid = detail.bvid, cid = part.cid,
        title = if (parts.size == 1) detail.title else "${detail.title} · P${part.page} ${part.part}",
        cover = detail.pic, qn = quality, epId = if (part.cid == currentCid) episodeId else 0,
        aid = detail.aid, destination = destination, includeDanmaku = danmaku, includeSubtitles = subtitles,
    )
}

private val DownloadPhase.label get() = when (this) {
    DownloadPhase.Queued -> "排队中"
    DownloadPhase.Resolving -> "获取视频中"
    DownloadPhase.Video -> "缓存视频中"
    DownloadPhase.Audio -> "缓存音频中"
    DownloadPhase.Pausing -> "正在暂停"
    DownloadPhase.Paused -> "已暂停"
    DownloadPhase.Finalizing -> "保存附加内容中"
    DownloadPhase.Failed -> "缓存失败"
    DownloadPhase.Removing -> "正在移除"
}

@Composable
internal fun PlayerDownloadDialog(
    detail: VideoDetail, info: PlayInfo?, catalog: List<Quality>, currentCid: Long, episodeId: Long,
    defaultQn: Int, onDismiss: () -> Unit, onQueue: () -> Unit, onQueued: (Int) -> Unit,
) {
    val parts = remember(detail.bvid, detail.pages, currentCid) { downloadParts(detail, currentCid) }
    val scope = rememberCoroutineScope()
    val settings by AppGraph.repo.settings.collectAsState()
    val queue = AppGraph.downloads
    val tasks = queue.tasks.collectAsState()
    val queued by remember(detail.bvid) {
        derivedStateOf { tasks.value.filter { it.request.bvid == detail.bvid }.associate { it.request.cid to it.phase } }
    }
    val network by queue.network.collectAsState()
    val revision by queue.completedRevision.collectAsState()
    var retry by remember { mutableIntStateOf(0) }
    var readError by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var loadedRevision by remember { mutableStateOf<Int?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var includeDanmaku by remember { mutableStateOf(settings.downloadDanmaku) }
    var includeSubtitles by remember { mutableStateOf(settings.downloadSubtitles) }
    val currentQn = info?.actualQn?.takeIf { it > 0 }
    val qualities = remember(catalog, info?.qualities, currentQn, defaultQn) {
        val actual = currentQn?.let { listOf(Quality(it, qnLabel(it))) }.orEmpty()
        mergeQualityCatalog(catalog, info?.qualities.orEmpty() + actual).map { it.qn }.filter { it > 0 }
            .ifEmpty { listOf(defaultQn.takeIf { it > 0 } ?: 80) }
    }
    var requested by remember { mutableIntStateOf(defaultQn) }
    val preferred = requested.takeIf { it > 0 } ?: currentQn ?: 80
    val quality = qualities.firstOrNull { it <= preferred } ?: qualities.last()
    var selected by remember { mutableStateOf(setOf(currentCid)) }
    var picking by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var onlySelected by remember { mutableStateOf(false) }
    val partsState = rememberLazyListState()
    val ready = loadedRevision == revision && !readError
    val chosen = parts.filter { it.cid in selected && it.cid !in queued }
    val replacing = chosen.count { it.cid in saved }
    val seconds = chosen.sumOf { it.durationSec.toLong().coerceAtLeast(0) }
    val cached = saved[currentCid]
    val phase = queued[currentCid]
    val available = parts.size > 1 || phase == null
    val summary = listOfNotNull(
        qnLabel(quality),
        if (includeDanmaku) "弹幕" else null,
        if (includeSubtitles) "字幕" else null,
        if (replacing > 0) "重下 $replacing 项" else null,
    ).joinToString(" · ")
    LaunchedEffect(detail.bvid, revision, retry) {
        readError = false
        withContext(ioDispatcher) { runCatching {
            AppGraph.cache.videoParts(detail.bvid).associate { it.cid to it.qn }
        } }.onSuccess {
            saved = it
            loadedRevision = revision
        }.onFailure { readError = true }
    }
    fun submit() {
        if (!ready || submitting || chosen.isEmpty()) return
        val ids = chosen.map { it.cid }.toSet()
        submitting = true
        error = null
        scope.launch {
            withContext(ioDispatcher) {
                runCatching {
                    val requests = buildRequests(detail, parts, ids, currentCid, episodeId, quality,
                        settings.downloadDir, includeDanmaku, includeSubtitles)
                    check(queue.completedRevision.value == loadedRevision)
                    queue.enqueue(requests)
                }
            }.onSuccess { count ->
                if (count > 0 && settings.backgroundDownloads) requestNotifications(firstUseOnly = true)
                onQueued(count)
            }.onFailure { error = "未能加入队列，请检查存储空间和缓存状态后重试" }
            submitting = false
        }
    }
    VideoActionDialog(Icons.Filled.Download, "缓存视频", detail.title,
        { if (picking) picking = false else onDismiss() }, submitting,
        if (readError) "无法读取已缓存的视频" else error, footer = {
            when {
                readError -> ActionConfirm("重试") { retry++ }
                !available -> ActionConfirm("查看队列", onClick = onQueue)
                else -> {
                    Column(Modifier.weight(1f)) {
                        Text("已选 ${chosen.size} 项" + if (seconds > 0) " · ${formatClock(seconds * 1000)}" else "",
                            style = MaterialTheme.typography.labelLarge)
                        Text(summary,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (picking) ActionConfirm("返回选项") { picking = false }
                    else ActionConfirm(when {
                        !ready -> "读取中…"
                        replacing > 0 -> "确认重新下载"
                        else -> "加入队列"
                    }, ready && chosen.isNotEmpty() && detail.bvid.isNotBlank(), submitting, ::submit)
                }
            }
        }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 500.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (parts.size > 1) AliStageTabs(listOf("缓存选项", "选择分 P · ${parts.size}"), if (picking) 1 else 0,
                { if (!submitting) picking = it == 1 }, Modifier.fillMaxWidth())
            AliTabContent(picking) { selecting ->
                if (selecting) {
                    DownloadPartPicker(parts, currentCid, queued, saved, selected, ready, query, { query = it },
                        onlySelected, { onlySelected = it }, partsState, { selected = it })
                } else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (phase != null) {
                        val task = tasks.value.firstOrNull { it.request.bvid == detail.bvid && it.request.cid == currentCid }
                        if (task != null) BiliSettingsRow(phase.label + " · " + qnLabel(task.request.qn),
                            supporting = task.error ?: if (network != DownloadNetwork.Available) "等待可用网络" else task.request.title,
                            icon = Icons.Filled.Downloading, trailing = {
                                if (phase.canResume || phase.canPause) TextButton({
                                    scope.launch {
                                        withContext(ioDispatcher) {
                                            runCatching {
                                                if (phase.canResume) queue.resume(task.request.key) else queue.pause(task.request.key)
                                            }
                                        }.onFailure { error = "更新任务失败，请重试" }
                                    }
                                }) { Text(if (phase == DownloadPhase.Failed) "重试" else if (phase.canResume) "继续" else "暂停") }
                            })
                    } else if (cached != null) BiliSettingsRow("已缓存 · ${qnLabel(cached)}", supporting = "打开离线列表",
                        icon = Icons.Filled.DownloadDone, onClick = onQueue)
                    if (queued.isNotEmpty() && parts.size > 1) TextButton(onQueue) { Text("查看队列中的 ${queued.size} 项") }
                    if (available) {
                        ActionSection("下载画质", currentQn?.let { "当前播放 ${qnLabel(it)}" }.orEmpty())
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            qualities.forEach { qn ->
                                BiliFilterChip(qn == quality, { if (!submitting) requested = qn }, { Text(qnLabel(qn)) })
                            }
                        }
                        Text("实际画质取决于账号权限和各分 P 的可用规格。", style = MaterialTheme.typography.bodySmall)
                        ActionSection("附加内容")
                        BiliSwitchRow("弹幕", includeDanmaku, { includeDanmaku = it }, icon = Icons.Filled.Forum, enabled = !submitting)
                        BiliSwitchRow("字幕", includeSubtitles, { includeSubtitles = it }, icon = Icons.Filled.Subtitles,
                            supporting = "视频有字幕时一并保存", enabled = !submitting)
                        if (parts.size > 1 && chosen.isEmpty()) TextButton({ picking = true }) { Text("选择要缓存的分 P") }
                        if (replacing > 0) Text("将重新下载已有的缓存，完成后替换原文件。", color = MaterialTheme.colorScheme.error)
                        if (network != DownloadNetwork.Available) Text("加入后将等待可用网络。")
                        if (settings.backgroundDownloads && !notificationsEnabled()) Text("允许通知后，可在通知栏查看下载进度和暂停任务。")
                    }
                }
            }
        }
    }
}

@Composable
internal fun DownloadPartPicker(
    parts: List<VideoPage>, currentCid: Long, queued: Map<Long, DownloadPhase>, saved: Map<Long, Int>,
    selected: Set<Long>, ready: Boolean, query: String, search: (String) -> Unit, onlySelected: Boolean,
    filter: (Boolean) -> Unit, list: LazyListState, change: (Set<Long>) -> Unit,
) {
    val matches = remember(parts, query, onlySelected, selected, queued) {
        parts.filter { (!onlySelected || it.cid in selected && it.cid !in queued) &&
            "P${it.page} ${it.part}".contains(query.trim(), ignoreCase = true) }
    }
    val missing = matches.map { it.cid }.toSet() - queued.keys - saved.keys
    val all = missing.isNotEmpty() && selected.containsAll(missing)
    LaunchedEffect(query, onlySelected) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxWidth().smoothWheelScroll(list, LocalWheelSpeed.current), state = list,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        item {
            BiliSearchField(query, search, null, "标题或分 P 序号", Modifier.fillMaxWidth(), accessibilityLabel = "搜索分 P")
        }
        item {
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                BiliFilterChip(onlySelected, { filter(!onlySelected) }, { Text("只看已选") })
                TextButton({ change(toggleMissing(selected, missing)) }, enabled = ready && missing.isNotEmpty()) {
                    Text(if (all) "取消这 ${missing.size} 项" else "选中未缓存 · ${missing.size}")
                }
                TextButton({ change(emptySet()) }, enabled = selected.isNotEmpty()) { Text("清空全部") }
            }
        }
        if (matches.isEmpty()) item { Text(if (onlySelected) "没有已选的匹配项" else "没有匹配的分 P") }
        items(matches, key = { it.cid }) { part ->
            val phase = queued[part.cid]
            val checked = phase == null && part.cid in selected
            val colors = MaterialTheme.colorScheme
            val source = remember { MutableInteractionSource() }
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                .background(if (checked) colors.primaryContainer else colors.surfaceContainer)
                .aliControlFeedback(source, leadingMark = true)
                .toggleable(checked, source, null, ready && phase == null, Role.Checkbox) {
                    change(if (checked) selected - part.cid else selected + part.cid)
                }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("P${part.page}  ${part.part}", maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = if (checked) colors.onPrimaryContainer else colors.onSurface)
                    Text(listOfNotNull(if (currentCid == part.cid) "当前" else null,
                        if (part.durationSec > 0) formatClock(part.durationSec * 1000L) else null,
                        phase?.label ?: saved[part.cid]?.let { "已缓存 ${qnLabel(it)}" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall)
                }
                Checkbox(checked, null, enabled = phase == null && ready)
            }
        }
    }
}
