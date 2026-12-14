package app.ailiaili.core.designsystem

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.formatCount
import coil3.compose.AsyncImage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommentBlock(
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
    messageActions: (@Composable () -> Unit)? = null,
    compact: Boolean = false,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val avatarSize = if (nested) 28.dp else if (compact) 32.dp else 36.dp
    val avatarInteraction = remember { MutableInteractionSource() }
    Row(Modifier.padding(vertical = if (nested) 3.dp else 6.dp)) {
        val avatarModifier = Modifier
            .padding(top = 2.dp)
            .size(avatarSize)
            .clip(CircleShape)
            .biliPressScale(avatarInteraction, .93f)
            .aliControlFeedback(avatarInteraction)
            .clickable(
                interactionSource = avatarInteraction,
                indication = null,
                enabled = comment.mid > 0,
                role = Role.Button,
            ) { onSpace(comment.mid) }
        if (comment.face.isNotBlank()) {
            AsyncImage(
                model = app.ailiaili.core.model.cdnThumb(comment.face, 80),
                contentDescription = comment.name,
                modifier = avatarModifier,
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(avatarModifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                Text(
                    comment.name.take(1).ifBlank { "用" },
                    color = ink,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (comment.pinned) {
                    Row(
                        modifier = Modifier
                            .aliMaterial(AliMaterial.Inset, CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = muted,
                            modifier = Modifier.size(10.dp),
                        )
                        Text(
                            "置顶",
                            color = muted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                val nameInteraction = remember { MutableInteractionSource() }
                Text(
                    comment.name.ifBlank { "用户" },
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .aliControlFeedback(nameInteraction, leadingMark = true)
                        .clickable(
                            interactionSource = nameInteraction,
                            indication = null,
                            enabled = comment.mid > 0,
                            role = Role.Button,
                        ) { onSpace(comment.mid) },
                    color = if (comment.up) ink else muted,
                    style = if (nested) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (comment.level > 0 && !compact) {
                    BiliBadge(
                        text = "LV${comment.level}",
                        tone = BiliBadgeTone.Neutral,
                        style = BiliBadgeStyle.Soft,
                    )
                }
                if (comment.up) {
                    BiliBadge(
                        text = "UP",
                        tone = BiliBadgeTone.Neutral,
                        style = BiliBadgeStyle.Solid,
                    )
                }
            }
            if (compact) {
                val info = listOfNotNull(
                    comment.timeText.removeSuffix("发布").takeIf { it.isNotBlank() },
                    comment.location.takeIf { it.isNotBlank() },
                    if (comment.level > 0) "LV${comment.level}" else null,
                )
                if (info.isNotEmpty()) Text(info.joinToString(" · "), color = muted,
                    style = MaterialTheme.typography.bodySmall)
            } else MetaRow(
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
                    Column {
                        CommentRichText(
                            comment = comment,
                            modifier = Modifier.padding(top = 6.dp),
                            color = ink,
                            accent = accent,
                            onOpenLink = onOpenLink,
                            collapseLines = if (compact) 6 else null,
                        )
                    }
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
                        val height = if (compact && comment.pictures.size > 1) 76.dp else 140.dp
                        val width = if (picture.width > 0 && picture.height > 0) {
                            (height * (picture.width.toFloat() / picture.height))
                                .coerceIn(60.dp, if (compact && comment.pictures.size > 1) 112.dp else 240.dp)
                        } else {
                            height
                        }
                        val pictureInteraction = remember { MutableInteractionSource() }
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
                                .clip(MaterialTheme.shapes.extraSmall)
                                .biliPressScale(pictureInteraction, .97f)
                                .aliControlFeedback(pictureInteraction)
                                .clickable(
                                    interactionSource = pictureInteraction,
                                    indication = null,
                                    role = Role.Button,
                                ) {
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
            messageActions?.invoke()
            CommentReactionRow(
                comment = comment,
                onLike = { onLike(comment) },
                onDislike = { onDislike(comment) },
                onReply = { onReply(rootRpid, comment) },
                trailing = { deletion?.Button(comment) },
            )
            if (!nested && (replies.isNotEmpty() || onExpand != null || (onOpenDetail != null && comment.replyCount > 0))) {
                Column(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    replies.forEach { reply ->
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
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val expandInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.small)
                                    .aliControlFeedback(expandInteraction, leadingMark = true)
                                    .clickable(
                                        interactionSource = expandInteraction,
                                        indication = null,
                                        role = Role.Button,
                                    ) {
                                        if (onExpand != null) onExpand.invoke() else onOpenDetail?.invoke(comment)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    "查看 ${comment.replyCount} 条回复",
                                    color = ink,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (onOpenDetail != null) {
                                val detailInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .aliControlFeedback(detailInteraction)
                                        .clickable(
                                            interactionSource = detailInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClickLabel = "全屏查看回复",
                                        ) { onOpenDetail(comment) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.OpenInFull,
                                        contentDescription = "全屏查看回复",
                                        tint = muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentReactionRow(
    comment: Comment,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onReply: () -> Unit,
    trailing: (@Composable () -> Unit)?,
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CommentReaction(
            icon = Icons.Filled.ThumbUp,
            text = formatCount(comment.like.toLong()),
            label = "点赞",
            active = comment.liked,
            onClick = onLike,
        )
        CommentReaction(
            icon = Icons.Filled.ThumbDown,
            text = "",
            label = "点踩",
            active = comment.disliked,
            onClick = onDislike,
        )
        CommentReaction(
            icon = Icons.AutoMirrored.Filled.Reply,
            text = "回复",
            label = "回复",
            active = null,
            onClick = onReply,
        )
        trailing?.invoke()
    }
}

@Composable
private fun CommentReaction(
    icon: ImageVector,
    text: String,
    label: String,
    active: Boolean?,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        targetValue = if (active == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "comment-reaction-tint",
    )
    val pop = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
        val lighting = active == true && seen != true
        seen = active
        if (lighting) {
            pop.snapTo(.78f)
            pop.aliSpringTo(1f, kind = AliSpring.Bouncy)
        } else {
            pop.snapTo(1f)
        }
    }
    Row(
        Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (text.isNotEmpty() && text != label) "$label，$text" else label
                if (active != null) stateDescription = if (active) "已$label" else "未$label"
            }
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
            tint = tint,
        )
        if (text.isNotEmpty()) {
            Text(text, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
