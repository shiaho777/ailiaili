package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import app.ailiaili.core.designsystem.CommentActions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.designsystem.BiliActionItem
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.CommentDeletion
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.formatCount
import coil3.compose.AsyncImage

/**
 * 播放页评论区组件：单条评论（含楼中楼）、评论操作按钮、输入框。
 * 从 Player.kt 按职责拆出，逻辑零改动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommentBlock(
    comment: Comment,
    replies: List<Comment>,
    rootRpid: Long,
    onSpace: (Long) -> Unit,
    onLike: (Comment) -> Unit,
    onDislike: (Comment) -> Unit,
    onReply: (Long, Comment) -> Unit,
    onExpand: (() -> Unit)?,
    onPreviewImage: (List<String>, Int, String) -> Unit,
    nested: Boolean = false,
    onOpenLink: ((String, String?) -> Unit)? = null,
    /** 提供后，「查看 N 条回复」进入独立楼中楼详情页。 */
    onOpenDetail: ((Comment) -> Unit)? = null,
    deletion: CommentDeletion? = null,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.padding(vertical = if (nested) 4.dp else 8.dp)) {
        if (comment.face.isNotBlank()) {
            AsyncImage(
                model = app.ailiaili.core.model.cdnThumb(comment.face, 80),
                contentDescription = comment.name,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(if (nested) 28.dp else 36.dp)
                    .clip(CircleShape)
                    .clickable(enabled = comment.mid > 0) { onSpace(comment.mid) },
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .size(if (nested) 28.dp else 36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = comment.mid > 0) { onSpace(comment.mid) },
                contentAlignment = Alignment.Center,
            ) {
                Text(comment.name.take(1).ifBlank { "用" }, color = ink, fontSize = 12.sp)
            }
        }
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (comment.pinned) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = ink,
                            modifier = Modifier.size(10.dp),
                        )
                        Text("置顶", color = ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    comment.name.ifBlank { "用户" },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable(enabled = comment.mid > 0) { onSpace(comment.mid) },
                    color = if (comment.up) ink else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = if (nested) 13.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (comment.level > 0) {
                    BiliBadge(
                        text = "LV${comment.level}",
                        tone = BiliBadgeTone.Neutral,
                        style = BiliBadgeStyle.Soft,
                    )
                }
                if (comment.up) {
                    BiliBadge(
                        text = "UP",
                        style = BiliBadgeStyle.Solid,
                    )
                }
            }
            MetaRow(
                items = listOfNotNull(
                    comment.timeText.takeIf { it.isNotBlank() }?.let {
                        MetaSpec(Icons.Filled.Schedule, it, MetricTone.Neutral)
                    },
                    comment.location.takeIf { it.isNotBlank() }?.let {
                        MetaSpec(Icons.Filled.LocationOn, it, MetricTone.Neutral)
                    },
                ),
                maxItems = 2,
            )
            if (comment.message.isNotBlank()) {
                SelectionContainer {
                    CommentRichText(
                        comment = comment,
                        modifier = Modifier.padding(top = 6.dp),
                        color = ink,
                        accent = accent,
                        onOpenLink = onOpenLink,
                    )
                }
            }
            if (comment.pictures.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val allUrls = comment.pictures.map { it.url }
                    comment.pictures.forEachIndexed { picIndex, picture ->
                        val height = 140.dp
                        val width = if (picture.width > 0 && picture.height > 0) {
                            (height * (picture.width.toFloat() / picture.height))
                                .coerceIn(60.dp, 240.dp)
                        } else {
                            height
                        }
                        AsyncImage(
                            // 缩略图按显示尺寸 2x 取 CDN 缩图；点开预览仍加载原图。
                            model = app.ailiaili.core.model.cdnThumb(
                                picture.url,
                                (width.value * 2).toInt(),
                                (height.value * 2).toInt(),
                            ),
                            contentDescription = "评论图片",
                            modifier = Modifier
                                .size(width, height)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onPreviewImage(
                                        allUrls,
                                        picIndex,
                                        comment.name.ifBlank { "评论图片" },
                                    )
                                },
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
            CommentActions(
                comment,
                onLike = { onLike(comment) },
                onDislike = { onDislike(comment) },
                onReply = { onReply(rootRpid, comment) },
                trailing = { deletion?.Button(comment) },
            )
            if (!nested && (replies.isNotEmpty() || onExpand != null || (onOpenDetail != null && comment.replyCount > 0))) {
                Column(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    replies.forEachIndexed { index, reply ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                        }
                        key(reply.rpid) {
                            CommentBlock(
                                reply,
                                emptyList(),
                                rootRpid,
                                onSpace,
                                onLike,
                                onDislike,
                                onReply,
                                onExpand = null,
                                onPreviewImage = onPreviewImage,
                                nested = true,
                                onOpenLink = onOpenLink,
                                deletion = deletion,
                            )
                        }
                    }
                    if (onExpand != null || onOpenDetail != null) {
                        Row(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    if (onOpenDetail != null) onOpenDetail(comment) else onExpand?.invoke()
                                }
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "查看 ${comment.replyCount} 条回复",
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Act(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    active: Color = MaterialTheme.colorScheme.primary,
    count: Long? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val number = count?.let(::formatCount).orEmpty()
    BiliActionItem(
        icon = icon,
        label = number.ifBlank { label },
        modifier = if (count == null) modifier else modifier.semantics {
            contentDescription = if (number.isEmpty()) label else "$label，$number"
            stateDescription = if (on) "已$label" else "未$label"
        },
        active = on,
        accent = active,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}
