package app.ailiaili.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import java.net.URI

internal data class VideoResource(val label: String, val host: String, val url: String)
internal data class DescriptionParts(val body: String, val links: List<VideoResource>)

private fun address(url: String) = runCatching { URI(url) }.getOrNull()

internal fun linkedVideo(url: String): String? {
    val uri = address(url) ?: return null
    val host = uri.host?.lowercase() ?: return null
    if (host != "bilibili.com" && !host.endsWith(".bilibili.com")) return null
    if (!uri.path.startsWith("/video/") || uri.rawQuery?.split('&')?.any { it.startsWith("t=") || it.startsWith("p=") } == true) return null
    return (UrlParser.parse(uri.path.removePrefix("/video/").substringBefore('/')) as? UrlHit.Video)?.bvid
}

internal fun descriptionParts(raw: String): DescriptionParts {
    val links = mutableListOf<VideoResource>()
    val body = mutableListOf<String>()
    for (line in raw.lines()) {
        val text = line.trim()
        val link = scanTextLinks(text).singleOrNull()
        val host = link?.let { address(it.url)?.host?.removePrefix("www.") }
        if (link == null || host.isNullOrBlank() || link.start > 32 || link.end != text.length) {
            body += line
            continue
        }
        val label = text.take(link.start).trimEnd(' ', '：', ':', '-', '　')
            .ifEmpty { linkedVideo(link.url) ?: link.url.substringAfter("://").removePrefix("www.") }
        links += VideoResource(label, host, link.url)
    }
    return DescriptionParts(body.joinToString("\n").trim(), links.distinct())
}

internal fun videoTags(tags: List<String>) = tags.map(String::trim).filter(String::isNotBlank).distinctBy { it.lowercase() }

internal fun overviewMoments(body: String, chapters: List<ViewChapter>, duration: Long): List<Pair<Long, String>> {
    val times = chapters.filter { it.fromSec >= 0 && it.fromSec * 1000L < duration }
        .map { it.fromSec * 1000L to it.title }
    return (times + commentMoments(body, duration).map { it to "" }).distinctBy { it.first }.sortedBy { it.first }
}

@Composable
internal fun VideoDescription(
    raw: String, ready: Boolean, failed: Boolean, tags: List<String>,
    chapters: List<ViewChapter>, duration: Long,
    expanded: Boolean, onExpand: (Boolean) -> Unit, onRetry: () -> Unit,
    onCopy: (String, String) -> Unit, onVideo: (String) -> Unit, onExternal: (String) -> Unit,
    onTag: (String) -> Unit, onSeek: (Long) -> Unit,
) {
    val parts = remember(raw) { descriptionParts(raw) }
    val topics = remember(tags) { videoTags(tags) }
    val moments = remember(raw, chapters, duration) { overviewMoments(raw, chapters, duration) }
    var pending by remember(raw) { mutableStateOf<String?>(null) }
    var original by rememberSaveable(raw) { mutableStateOf(false) }
    var clipped by remember(raw, original) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val body = if (original) raw else parts.body
    fun open(url: String) {
        val id = linkedVideo(url)
        if (id != null) onVideo(id) else pending = url
    }
    if (raw.isNotBlank() || !ready || failed || moments.isNotEmpty()) {
        AliStagePanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
            val canExpand = clipped || expanded || moments.size > 4 || !original && parts.links.size > 4
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("简介", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (parts.links.isNotEmpty()) {
                    TextButton(onClick = { original = !original; onExpand(false) }) {
                        Text(if (original) "整理链接" else "看原文")
                    }
                }
                if (canExpand) TextButton(onClick = { onExpand(!expanded) }) { Text(if (expanded) "收起" else "展开") }
                if (raw.isNotBlank()) PlayerControlHint("复制完整简介") {
                    AliStageIconButton(Icons.Filled.ContentCopy, "复制完整简介", { onCopy(raw, "简介") }, iconSize = 17.dp)
                }
            }
            if (failed) TextButton(onRetry) { Text("简介加载失败，点击重试") }
            else if (!ready && raw.isBlank()) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (body.isNotBlank()) {
                SelectionContainer {
                    LinkifiedText(body, { url, _ -> open(url) }, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        color = colors.onSurfaceVariant, maxLines = if (expanded) Int.MAX_VALUE else 4,
                        onTextLayout = { if (!expanded) clipped = it.hasVisualOverflow })
                }
            }
            if (!original && parts.links.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                val columns = if (maxWidth >= 500.dp) 2 else 1
                val visible = if (expanded) parts.links else parts.links.take(4)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visible.chunked(columns).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { link ->
                                ResourceRow(link, { open(link.url) }, { onCopy(link.url, "链接") }, Modifier.weight(1f))
                            }
                            if (group.size < columns) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (moments.isNotEmpty()) {
                FlowRow(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (if (expanded) moments else moments.take(4)).forEach { (time, label) ->
                        BiliAssistChip((formatClock(time) + "  " + label).trimEnd(), { onSeek(time) },
                            leadingIcon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp)) })
                    }
                }
            }
        }
    }
    if (topics.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            topics.forEach { topic -> BiliAssistChip("#$topic", { onTag(topic) }) }
        }
    }
    pending?.let { url ->
        ExternalLinkDialog("视频简介", url, { pending = null }, onExternal)
    }
}

@Composable
private fun ResourceRow(link: VideoResource, open: () -> Unit, copy: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(modifier.aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(MaterialTheme.shapes.small).aliControlFeedback(interaction, leadingMark = true)
            .clickable(interaction, null, role = Role.Button, onClick = open)
            .padding(start = 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val video = linkedVideo(link.url) != null
            Icon(if (video) Icons.Filled.PlayCircle else Icons.Filled.OpenInNew, null, Modifier.size(18.dp), tint = colors.primary)
            Column(Modifier.weight(1f)) {
                Text(link.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(link.host, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        PlayerControlHint("复制链接") {
            AliStageIconButton(Icons.Filled.ContentCopy, "复制链接 · ${link.label}", copy, iconSize = 16.dp)
        }
    }
}
