package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.formatDay
import java.util.Locale
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal fun VideoDetail.withVideoStats(updated: VideoDetail): VideoDetail {
    if (updated.bvid != bvid || !updated.hasFullStats) return this
    return copy(
        viewCount = updated.viewCount, danmakuCount = updated.danmakuCount, replyCount = updated.replyCount,
        likeCount = updated.likeCount, coinCount = updated.coinCount, favoriteCount = updated.favoriteCount,
        shareCount = updated.shareCount, hasFullStats = true,
    )
}

internal fun perThousand(count: Long?, views: Long?): String {
    if (count == null || views == null || count < 0 || views <= 0) return "—"
    val rate = count * 1000.0 / views
    return if (count > 0 && rate < .01) "<0.01" else String.format(Locale.US, "%,.2f", rate)
}

private fun Long?.grouped() = this?.let { String.format(Locale.US, "%,d", it) } ?: "—"

private data class StatLine(val name: String, val icon: ImageVector, val count: Long?)

private class VideoNumbers(detail: VideoDetail) {
    private val complete = detail.hasFullStats
    private fun available(value: Long) = value.takeIf { it > 0 || it == 0L && complete }
    val views = available(detail.viewCount)
    val rows = listOf(
        StatLine("点赞", Icons.Filled.ThumbUp, available(detail.likeCount)),
        StatLine("投币", Icons.Filled.MonetizationOn, available(detail.coinCount)),
        StatLine("收藏", Icons.Filled.Star, available(detail.favoriteCount)),
        StatLine("分享", Icons.Filled.Share, available(detail.shareCount)),
        StatLine("评论", Icons.AutoMirrored.Filled.Comment, available(detail.replyCount)),
        StatLine("弹幕", Icons.Filled.Subtitles, available(detail.danmakuCount)),
    )
    val maximum = rows.maxOf { it.count ?: 0L }
    val byline = listOfNotNull(
        detail.owner.takeIf { it.isNotBlank() },
        formatDay(detail.pubdate).takeIf { it.isNotBlank() }?.let { "$it 发布" },
        detail.durationSec.takeIf { it > 0 && complete }?.let { formatClock(it * 1000L) },
        detail.pages.size.takeIf { it > 1 }?.let { "全 $it P" },
    ).joinToString("  ·  ")

    fun summary(title: String, bvid: String) = buildString {
        appendLine(title)
        if (byline.isNotEmpty()) appendLine(byline)
        appendLine("https://www.bilibili.com/video/$bvid")
        appendLine("播放\t${views ?: "—"}")
        appendLine("互动\t总计\t每千次播放")
        rows.forEach { appendLine("${it.name}\t${it.count ?: "—"}\t${perThousand(it.count, views)}") }
    }.trimEnd()
}

@Composable
internal fun VideoStatsDialog(
    title: String,
    detail: VideoDetail,
    onCopy: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onStats: (VideoDetail) -> Unit,
    load: suspend () -> Result<VideoDetail>,
) {
    val colors = MaterialTheme.colorScheme
    val data = remember(detail) { VideoNumbers(detail) }
    var refreshing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun refresh() {
        if (refreshing) return
        refreshing = true
        failed = false
        notice = ""
        scope.launch {
            try {
                val fresh = load().getOrNull()
                ensureActive()
                if (fresh == null || fresh.bvid != detail.bvid || !fresh.hasFullStats) {
                    failed = true
                } else {
                    onStats(fresh)
                    notice = "已更新"
                }
            } finally {
                refreshing = false
            }
        }
    }
    fun copy(value: String, name: String) {
        onCopy(value, name)
        notice = "${name}已复制"
    }
    AliStageDialog(
        material = AliMaterial.Panel, keepActionsVisible = true, onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("视频数据", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(if (refreshing) "更新中…" else notice, Modifier.weight(1f), maxLines = 1,
                    color = colors.primary, style = MaterialTheme.typography.labelMedium, overflow = TextOverflow.Ellipsis)
                AliStageIconButton(Icons.Filled.Refresh, "刷新视频数据", ::refresh, enabled = !refreshing)
                AliStageIconButton(Icons.Filled.Close, "关闭视频数据", onDismiss)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SelectionContainer {
                    Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                if (data.byline.isNotBlank()) Text(data.byline, Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (failed || !detail.hasFullStats) {
                    Text(if (failed) "更新失败，已保留原数据。点刷新重试。" else "部分数据暂缺，点刷新重新获取。",
                        Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall,
                        color = if (failed) colors.error else colors.onSurfaceVariant)
                }
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .copyCount(data.views, "播放", ::copy).heightIn(min = 44.dp),
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(data.views.grouped(), style = MaterialTheme.typography.headlineMedium, color = colors.onSurface,
                        fontWeight = FontWeight.Bold)
                    Text("播放", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
                }
                HorizontalDivider(color = colors.outlineVariant)
                StatTable(data, ::copy)
                HorizontalDivider(color = colors.outlineVariant)
            }
        },
        confirmButton = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                if (detail.bvid.isNotBlank()) {
                    TextButton({ copy(detail.bvid, "BV 号") }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(detail.bvid)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.ContentCopy, "复制 BV 号", Modifier.size(16.dp))
                    }
                }
                FilledTonalButton({ copy(data.summary(title, detail.bvid), "数据") },
                    contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Filled.ContentPaste, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("复制数据")
                }
            }
        },
    )
}

@Composable
private fun Modifier.copyCount(count: Long?, label: String, copy: (String, String) -> Unit): Modifier {
    if (count == null) return this
    val source = remember { MutableInteractionSource() }
    return clip(MaterialTheme.shapes.small).aliControlFeedback(source, leadingMark = true)
        .clickable(source, null, role = Role.Button, onClickLabel = "复制${label}数") { copy(count.toString(), label + "数") }
}

@Composable
private fun StatTable(data: VideoNumbers, copy: (String, String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val number = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bars = maxWidth >= 332.dp * scale
        val icons = maxWidth >= 260.dp * scale
        val rateWidth = minOf(92.dp * scale, maxWidth * .4f)
        Column {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
                Text(if (bars) "互动  ·  点按复制总数" else "互动", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                Text("总计", style = MaterialTheme.typography.labelMedium)
                Text("每千次播放", Modifier.width(rateWidth), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelMedium)
            }
            data.rows.forEach { line ->
                Row(Modifier.fillMaxWidth().copyCount(line.count, line.name, copy).heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (icons) {
                        Icon(line.icon, null, Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(line.name, color = colors.onSurface)
                    if (bars) {
                        val fraction = if (data.maximum > 0) (line.count ?: 0L).toFloat() / data.maximum else 0f
                        Box(Modifier.weight(1f).padding(horizontal = 16.dp).height(6.dp).clip(CircleShape)
                            .background(colors.onSurface.copy(alpha = .07f))) {
                            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape)
                                .background(metricToneColor(MetricTone.Accent)))
                        }
                    }
                    Text(line.count.grouped(), if (bars) Modifier.width(96.dp * scale) else Modifier.weight(1f),
                        style = number, textAlign = TextAlign.End, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(perThousand(line.count, data.views), Modifier.width(rateWidth), textAlign = TextAlign.End, style = number)
                }
            }
        }
    }
}
