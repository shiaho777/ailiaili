package app.ailiaili.feature.dynamic

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DropdownMenuItem
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.LocalWatchLaterAids
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AvatarPreviewDialog
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import coil3.compose.AsyncImage

/**
 * 综合动态卡片：作者行 + 附言 + 内容体（视频封面 / 图文九宫格）。
 * 视频与图文共用同一容器语言，观感是一套产品而不是两种页面拼起来的。
 */
@Composable
internal fun DynamicEntryCard(
    entry: DynamicEntry,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onPost: (DynamicEntry) -> Unit,
    modifier: Modifier = Modifier,
    showAuthor: Boolean = true,
    opened: Boolean? = null,
    onToggleRead: () -> Unit = {},
    onFocus: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    var preview by remember { mutableStateOf<Triple<List<String>, Int, String>?>(null) }
    Column(
        modifier = modifier.fillMaxWidth()
            .biliPressScale(interaction, pressedScale = 0.98f)
            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)
            .aliControlFeedback(interaction, leadingMark = true)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    val video = entry.video
                    if (video != null) onVideo(video) else onPost(entry)
                },
                onLongClick = {
                    val video = entry.video
                    val pics = entry.post?.pics.orEmpty()
                    if (video != null && video.cover.isNotBlank()) {
                        preview = Triple(listOf(video.cover), 0, video.title)
                    } else if (pics.isNotEmpty()) {
                        preview = Triple(pics, 0, entry.authorName)
                    }
                },
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showAuthor) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val avatarInteraction = remember { MutableInteractionSource() }
                FeedAvatar(
                    entry.authorName, entry.authorFace,
                    Modifier.biliPressScale(avatarInteraction, .92f)
                        .aliControlFeedback(avatarInteraction)
                        .clickable(avatarInteraction, null, enabled = entry.authorMid > 0, role = Role.Button) {
                            onAuthor(VideoItem(ownerMid = entry.authorMid, author = entry.authorName))
                        },
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        entry.authorName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.pubTs > 0) {
                        Text(
                            formatRelativeTime(entry.pubTs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                if (opened != null) {
                    val video = entry.video
                    if (video != null && video.aid > 0) {
                        val added = video.aid in LocalWatchLaterAids.current
                        AliStageIconButton(Icons.Filled.WatchLater, if (added) "已在稍后再看" else "稍后再看",
                            { QuickActions.addWatchLater(video) }, selected = added, enabled = !added)
                    }
                    AliStageIconButton(if (opened) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        if (opened) "标为未读" else "标为已读", onToggleRead, selected = opened)
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        AliStageIconButton(Icons.Filled.MoreHoriz, "动态选项", { menu = true })
                        AliStageMenu(menu, { menu = false }) {
                            if (onFocus != null) DropdownMenuItem(text = { Text("只看这位 UP 主") }, onClick = {
                                menu = false
                                onFocus()
                            })
                            DropdownMenuItem(text = { Text("查看动态详情") }, onClick = {
                                menu = false
                                onPost(entry)
                            })
                            DropdownMenuItem(text = { Text("打开 UP 主主页") }, onClick = {
                                menu = false
                                onAuthor(VideoItem(ownerMid = entry.authorMid, author = entry.authorName))
                            })
                        }
                    }
                }
            }
        }
        val original = entry.original
        if (entry.forwarded && original != null) {
            Row(
                Modifier.fillMaxWidth()
                    .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "转发自 ${original.authorName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (entry.desc.isNotBlank()) {
            Text(
                entry.desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val video = entry.video
        if (video != null) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val horizontal = opened != null && maxWidth >= 410.dp
                val cover: @Composable () -> Unit = {
                    Box(
                        Modifier
                            .fillMaxWidth(if (horizontal) .35f else 1f)
                            .aspectRatio(16f / 9f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        AsyncImage(
                            model = app.ailiaili.core.model.cdnThumb(video.cover, 640),
                            contentDescription = video.title,
                            modifier = Modifier.matchParentSize(),
                            contentScale = if (entry.forwarded) ContentScale.Fit else ContentScale.Crop,
                        )
                        if (video.durationText.isNotBlank()) {
                            BiliBadge(
                                text = video.durationText,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                tone = BiliBadgeTone.Dark,
                                style = BiliBadgeStyle.Solid,
                            )
                        }
                    }
                }
                val info: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            video.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        MetaRow(
                            items = listOfNotNull(
                                formatCount(video.viewCount).takeIf { it.isNotBlank() }?.let {
                                    MetaSpec(Icons.Filled.PlayArrow, it, MetricTone.Play)
                                },
                                formatCount(video.danmakuCount).takeIf { it.isNotBlank() }?.let {
                                    MetaSpec(Icons.AutoMirrored.Filled.Comment, it, MetricTone.Danmaku)
                                },
                            ),
                            maxItems = 2,
                        )
                    }
                }
                if (horizontal) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        cover()
                        info()
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cover()
                        info()
                    }
                }
            }
        }
        val post = entry.post
        if (post != null && video == null) {
            if (post.title.isNotBlank()) {
                Text(
                    post.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (post.text.isNotBlank() && post.text != entry.desc) {
                Text(
                    post.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (post.pics.isNotEmpty()) {
                PostPicGrid(
                    pics = post.pics.take(3),
                    modifier = Modifier.widthIn(max = if (post.pics.size == 1) 360.dp else 490.dp),
                    total = post.pics.size,
                    onPreview = { index -> preview = Triple(post.pics, index, entry.authorName) },
                )
            }
            MetaRow(
                listOf(
                    MetaSpec(Icons.Filled.ThumbUp, formatCount(post.likeCount).ifBlank { "点赞" }, if (post.liked) MetricTone.Like else MetricTone.Neutral),
                    MetaSpec(Icons.AutoMirrored.Filled.Comment, formatCount(post.commentCount).ifBlank { "评论" }),
                    MetaSpec(Icons.Filled.Share, formatCount(post.forwardCount).ifBlank { "转发" }),
                ),
                maxItems = 3,
            )
        }
    }
    preview?.let { (urls, index, name) ->
        AvatarPreviewDialog(
            url = urls.getOrElse(index) { urls.first() },
            name = name,
            onDismiss = { preview = null },
            onSaved = { QuickActions.dismissToast(it) },
            urls = urls,
        )
    }
}

@Composable
internal fun PostPicGrid(
    pics: List<String>,
    onPreview: (Int) -> Unit,
    modifier: Modifier = Modifier,
    total: Int = pics.size,
) {
    val columns = when (pics.size) {
        1 -> 1
        2, 4 -> 2
        else -> 3
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        pics.chunked(columns).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                chunk.forEachIndexed { col, url ->
                    val index = row * columns + col
                    val interaction = remember { MutableInteractionSource() }
                    Box(Modifier.weight(1f)) {
                        AsyncImage(
                            // 格子缩略图 ≤400px 足够；点开的预览对话框仍加载原图。
                            model = app.ailiaili.core.model.cdnThumb(url, if (pics.size == 1) 800 else 400),
                            contentDescription = "查看图片 ${index + 1} / $total",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (pics.size == 1) 16f / 10f else 1f)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .biliPressScale(interaction, .97f)
                                .aliControlFeedback(interaction)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Button,
                                ) { onPreview(index) },
                            contentScale = ContentScale.Crop,
                        )
                        if (total > pics.size && index == pics.lastIndex) {
                            BiliBadge("+${total - pics.size}", Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                tone = BiliBadgeTone.Dark, style = BiliBadgeStyle.Solid)
                        }
                    }
                }
                // 最后一行不满时补占位，保持格子大小一致。
                repeat(columns - chunk.size) {
                    Box(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 动态流的屏蔽过滤：视频按既有规则；图文按作者名与正文关键词。 */
internal fun entryAllowed(entry: DynamicEntry): Boolean {
    if (!ContentFilter.allowsCreator(entry.authorMid, entry.authorName)) return false
    if (entry.original?.let { !entryAllowed(it) } == true) return false
    val text = listOfNotNull(entry.desc, entry.post?.title, entry.post?.text).joinToString(" ").trim()
    val video = entry.video ?: return ContentFilter.allowsTitle(text)
    return ContentFilter.allows(video) && (text.isBlank() || ContentFilter.allowsTitle(video.title + " " + text))
}
