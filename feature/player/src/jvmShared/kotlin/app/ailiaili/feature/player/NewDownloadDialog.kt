package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.BiliTaskProgress
import app.ailiaili.core.designsystem.StageAction
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal data class DownloadTarget(val detail: VideoDetail, val cid: Long, val info: PlayInfo?)

internal suspend fun downloadTarget(input: String, repo: BiliRepository, quality: Int, part: Long? = null): DownloadTarget {
    val parsed = UrlParser.parse(input)
    val hit = if (parsed is UrlHit.ShortLink) repo.resolveShortLink(parsed).getOrThrow() else parsed
    require(hit is UrlHit.Video) { "请输入视频链接、BV 号或 av 号" }
    val video = repo.video(hit.bvid).getOrThrow()
    val cid = if (part != null) {
        check(if (video.pages.isEmpty()) part == video.cid else video.pages.any { it.cid == part }) { "该分 P 已变更，请重新选择视频" }
        part
    } else if (hit.page != null) {
        video.pages.firstOrNull { it.page == hit.page }?.cid
            ?: if (hit.page == 1) video.cid else error("找不到第 ${hit.page} 个分 P")
    } else video.pages.firstOrNull { it.page == 1 }?.cid ?: video.cid.takeIf { it > 0 } ?: video.pages.firstOrNull()?.cid ?: 0
    check(cid > 0 && video.bvid.isNotBlank()) { "这个视频暂时无法下载" }
    currentCoroutineContext().ensureActive()
    val info = repo.playAt(video.bvid, cid, quality.takeIf { it > 0 } ?: 80).getOrNull()
    return DownloadTarget(video, cid, info)
}

@Composable
fun NewDownloadDialog(seed: VideoItem?, onDismiss: () -> Unit, onQueued: (Int) -> Unit) {
    var input by rememberSaveable(seed) { mutableStateOf(seed?.bvid.orEmpty()) }
    var target by remember { mutableStateOf<DownloadTarget?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val quality = AppGraph.repo.settings.value.downloadQuality
    val source = target
    if (source != null) {
        PlayerDownloadDialog(source.detail, source.info, emptyList(), source.cid, 0, quality, onDismiss,
            onQueue = { onQueued(0) }, onQueued = onQueued)
        return
    }
    fun resolve() {
        if (loading || input.isBlank()) return
        val text = input.trim()
        loading = true
        error = null
        scope.launch {
            val part = seed?.takeIf { it.bvid == text && it.cid > 0 }?.cid
            val result = runCatching { downloadTarget(text, AppGraph.repo, quality, part) }
            ensureActive()
            loading = false
            if (text != input.trim()) return@launch
            result.onSuccess { target = it }
                .onFailure { error = it.message ?: "获取视频失败，请检查链接和网络" }
        }
    }
    LaunchedEffect(seed) { if (seed != null) resolve() }
    AliStageDialog(
        onDismissRequest = onDismiss,
        heading = "新建下载",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BiliSearchField(input, { input = it; error = null }, { resolve() }, "视频链接、BV 号或 av 号",
                    Modifier.fillMaxWidth(), autoFocus = true, accessibilityLabel = "下载视频链接", submitLabel = "下一步")
                if (loading) BiliTaskProgress(Modifier.fillMaxWidth())
                Text(error ?: "支持哔哩哔哩分享链接。下一步选择画质、分 P 和字幕。",
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, maxLines = 3)
            }
        },
        primary = StageAction(if (loading) "读取中…" else "下一步", enabled = !loading && input.isNotBlank()) { resolve() },
        secondary = StageAction("取消", onClick = onDismiss),
    )
}
