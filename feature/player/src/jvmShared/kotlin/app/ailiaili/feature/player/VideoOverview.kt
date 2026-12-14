package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.withContext

@Composable
internal fun VideoHeader(
    title: String, detail: VideoDetail?, onlineText: String?, onStats: (VideoDetail) -> Unit,
    onMark: (() -> Unit)?, onCopy: (String, String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var stats by remember(detail?.bvid) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer(Modifier.weight(1f)) {
                Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            if (onMark != null) PlayerControlHint("记下此刻") {
                AliStageIconButton(Icons.Filled.BookmarkAdd, "记下此刻", onMark)
            }
            PlayerControlHint("复制标题") {
                AliStageIconButton(Icons.Filled.ContentCopy, "复制标题", { onCopy(title, "标题") }, iconSize = 18.dp)
            }
        }
        if (detail == null) return@Column
        val watching = onlineText?.trim()?.removeSuffix("人在看")?.removeSuffix("人")?.trim()
        val day = formatDay(detail.pubdate)
        fun total(value: Long) = formatCount(value).ifBlank { if (detail.hasFullStats) "0" else "—" }
        val interaction = remember { MutableInteractionSource() }
        FlowRow(Modifier.clip(MaterialTheme.shapes.small).aliControlFeedback(interaction)
            .clickable(interaction, null, role = Role.Button, onClickLabel = "查看视频数据") { stats = true }
            .padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically) {
            MetaRow(listOf(MetaSpec(Icons.Filled.PlayArrow, "${total(detail.viewCount)} 播放", MetricTone.Play)))
            MetaRow(listOf(MetaSpec(Icons.AutoMirrored.Filled.Comment, "${total(detail.danmakuCount)} 弹幕", MetricTone.Danmaku)))
            if (!watching.isNullOrBlank()) MetaRow(listOf(MetaSpec(Icons.Filled.Visibility, "$watching 人在看", MetricTone.Online)))
            if (day.isNotBlank()) MetaRow(listOf(MetaSpec(Icons.Filled.CalendarMonth, "$day 发布", MetricTone.Date)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("数据", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(15.dp), tint = colors.primary)
            }
        }
        if (stats) VideoStatsDialog(
            title = title, detail = detail, onCopy = onCopy,
            onDismiss = { stats = false }, onStats = onStats,
            load = { AppGraph.repo.video(detail.bvid, refresh = true) },
        )
    }
}

@Composable
internal fun VideoCreator(
    name: String, face: String, mid: Long, fans: Long?, self: Boolean, followed: Boolean, busy: Boolean,
    onSpace: (Long) -> Unit, onAvatar: (String) -> Unit, onFollow: () -> Unit,
) {
    var confirm by remember(mid) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f, fill = false).clip(MaterialTheme.shapes.medium).aliControlFeedback(interaction, leadingMark = true)
            .combinedClickable(interactionSource = interaction, indication = null, enabled = mid > 0 || face.isNotBlank(),
                role = Role.Button, onClickLabel = "打开 UP 主主页",
                onLongClick = if (face.isBlank()) null else ({ onAvatar(face) }),
                onClick = { if (mid > 0) onSpace(mid) else onAvatar(face) })
            .padding(top = 3.dp, bottom = 3.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (face.isNotBlank()) AsyncImage(cdnThumb(face, 96), null,
                Modifier.size(38.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            Column {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (fans != null) "${formatCount(fans).ifBlank { "0" }} 粉丝" else "UP 主",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (mid > 0 && !self) {
            FilledTonalButton(onClick = { if (followed) confirm = true else onFollow() },
                enabled = !busy, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                if (busy) BiliBusyIndicator(Modifier.size(15.dp))
                else Icon(if (followed) Icons.Filled.Check else Icons.Filled.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text(if (followed) "已关注" else "关注", maxLines = 1)
            }
        }
    }
    if (confirm && followed) AliStageDialog(onDismissRequest = { confirm = false },
        title = { Text("取消关注？") }, text = { Text(name) },
        confirmButton = { TextButton({ confirm = false; onFollow() }) { Text("取消关注") } },
        dismissButton = { TextButton({ confirm = false }) { Text("保持关注") } })
}

@Composable
internal fun OverviewBar(
    creator: @Composable () -> Unit, reactions: @Composable RowScope.() -> Unit,
    tools: @Composable RowScope.(Boolean) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val wide = maxWidth >= 640.dp * scale
        val tiny = maxWidth < 420.dp * scale
        @Composable
        fun Reactions(modifier: Modifier) {
            Row(modifier.aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium),
                verticalAlignment = Alignment.CenterVertically, content = reactions)
        }
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(end = 10.dp)) { creator() }
                Reactions(Modifier.width(274.dp * scale))
                Spacer(Modifier.width(6.dp))
                tools(false)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                creator()
                if (tiny) {
                    Reactions(Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { tools(true) }
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    Reactions(Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    tools(false)
                }
            }
        }
    }
}

@Composable
internal fun RowScope.VideoReaction(
    icon: ImageVector, label: String, count: Long, active: Boolean, busy: Boolean,
    hold: (() -> Unit)? = null, click: () -> Unit,
) {
    val hint = (if (active) "已" else "") + label + " · " + count + if (hold != null) " · 长按三连" else ""
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        if (busy) Box(Modifier.size(44.dp).semantics { contentDescription = "$label 处理中" }, contentAlignment = Alignment.Center) {
            BiliBusyIndicator(Modifier.size(16.dp))
        } else PlayerControlHint(hint) {
            val colors = MaterialTheme.colorScheme
            val highlight = if (active) Modifier.background(colors.primaryContainer, MaterialTheme.shapes.medium) else Modifier
            BiliActionItem(icon, formatCount(count).ifBlank { label }, Modifier.fillMaxWidth().then(highlight).semantics {
                contentDescription = "$label，$count"
                stateDescription = if (active) "已$label" else "未$label"
            }, active, colors.onPrimaryContainer, click, hold, horizontal = true)
        }
    }
}

@Composable
internal fun RowScope.VideoTool(
    icon: ImageVector, label: String, hint: String, labeled: Boolean,
    active: Boolean = false, busy: Boolean = false, click: () -> Unit,
) {
    if (busy) Box(if (labeled) Modifier.weight(1f).height(44.dp) else Modifier.size(44.dp),
        contentAlignment = Alignment.Center) { BiliBusyIndicator(Modifier.size(17.dp)) }
    else if (labeled) BiliActionPill(icon, label, Modifier.weight(1f).semantics { contentDescription = hint }, active, onClick = click)
    else PlayerControlHint(hint) { AliStageIconButton(icon, hint, click, selected = if (active) true else null) }
}

@Composable
internal fun RowScope.VideoDownloadAction(bvid: String, cid: Long, labeled: Boolean, download: () -> Unit) {
    val tasks = AppGraph.downloads.tasks.collectAsState()
    val phase by remember(bvid, cid) {
        derivedStateOf { tasks.value.find { it.request.bvid == bvid && it.request.cid == cid }?.phase }
    }
    val revision by AppGraph.downloads.completedRevision.collectAsState()
    val cached by key(bvid, cid) {
        produceState<CacheEntry?>(null, revision) {
            value = withContext(ioDispatcher) { runCatching { AppGraph.cache.cachedPart(bvid, cid) }.getOrNull() }
        }
    }
    val label = when (phase) {
        null -> if (cached != null) "已缓存" else "缓存"
        DownloadPhase.Paused -> "已暂停"
        DownloadPhase.Failed -> "失败"
        DownloadPhase.Queued -> "排队中"
        else -> "缓存中"
    }
    val icon = when (phase) {
        null -> if (cached == null) Icons.Filled.Download else Icons.Filled.DownloadDone
        DownloadPhase.Failed -> Icons.Filled.ErrorOutline
        DownloadPhase.Paused -> Icons.Filled.PauseCircle
        else -> Icons.Filled.Downloading
    }
    val active = phase != null || cached != null
    VideoTool(icon, label, if (active) "$label · 管理缓存" else label, labeled, active, click = download)
}
