package app.ailiaili.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.VideoItem
import coil3.compose.AsyncImage

/**
 * 列表页（历史、稍后再看、收藏夹、缓存）共用的一行：左边 16:10 封面 + 时长角标，
 * 右边两行标题 + 元信息。编辑态把 [leading] 换成勾选框，选中时整行淡强调色。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoListRow(
    title: String,
    cover: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String = "",
    selected: Boolean = false,
    coverWidth: Dp = 136.dp,
    /** 没有封面时是否保留占位。纯文字列表（如番剧选集）可以关掉。 */
    coverPlaceholder: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    author: String = "",
    ownerMid: Long = 0,
    /** 提供稿件号后，右键菜单出现「稍后再看」。 */
    aid: Long = 0,
    /** 页面专属菜单项（如「移出收藏」「移出稍后再看」），排在通用项之前。 */
    extraMenuItems: (@Composable (closeMenu: () -> Unit) -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    meta: (@Composable () -> Unit)? = null,
    panel: Boolean = false,
    coverProgress: Float? = null,
    checked: Boolean? = null,
    videoActions: Boolean = true,
    menuButtonLabel: String? = null,
    stackActions: Boolean = false,
    compact: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    var menuOpen by remember(title, author) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val hasVideoActions = videoActions && (aid > 0 || author.isNotBlank() || ownerMid > 0 || title.isNotBlank())
    val hasMenu = extraMenuItems != null || hasVideoActions
    val input = if (checked != null) {
        Modifier.toggleable(checked, interaction, indication = null, role = Role.Checkbox) { onClick() }
    } else {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick ?: if (hasMenu) ({ menuOpen = true }) else null,
        )
    }
    val background by animateColorAsState(
        if (checked ?: selected) colors.primaryContainer else Color.Transparent,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "videoListRowBg",
    )
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = if (compact) 1.dp else 3.dp)
            .biliPressScale(interaction, pressedScale = 0.985f)
            .then(if (panel) Modifier.aliMaterial(AliMaterial.Panel, shape) else Modifier.clip(shape))
            .background(background)
            .aliControlFeedback(interaction, leadingMark = true)
            .then(input)
            .then(if (hasMenu) Modifier.secondaryClick { menuOpen = true } else Modifier)
            .padding(start = 8.dp, end = if (compact) 0.dp else 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
    ) {
        if (checked != null) Checkbox(checked = checked, onCheckedChange = null) else leading?.invoke()
        if (cover.isNotBlank() || coverPlaceholder) {
            var coverLoading by remember(cover) { mutableStateOf(cover.isNotBlank()) }
            Box(
                Modifier
                    .width(coverWidth)
                    .aspectRatio(16f / 10f)
                    .clip(shape)
                    .background(colors.surfaceContainerHighest)
                    .coverShimmer(coverLoading),
            ) {
                if (cover.isNotBlank()) {
                    AsyncImage(
                        // 行封面 ≤136dp，2x=280px 足够；按 10px 取整提高 CDN 缓存命中。
                        model = app.ailiaili.core.model.cdnThumb(
                            cover,
                            (coverWidth.value * 2).toInt(),
                            (coverWidth.value * 2 * 10 / 16).toInt(),
                        ),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop,
                        onState = { state ->
                            coverLoading = state is coil3.compose.AsyncImagePainter.State.Loading
                        },
                    )
                }
                if (badge.isNotBlank()) {
                    BiliBadge(
                        text = badge,
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = if (coverProgress == null) 6.dp else 10.dp),
                        tone = BiliBadgeTone.Dark,
                        style = BiliBadgeStyle.Solid,
                    )
                }
                if (coverProgress != null) {
                    val progress by animateFloatAsState(
                        targetValue = coverProgress.coerceIn(0f, 1f),
                        animationSpec = aliSpring(AliSpring.Snappy),
                        label = "rowCoverProgress",
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp, vertical = 5.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .progressSemantics(coverProgress),
                    ) {
                        if (progress > 0f) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progress)
                                    .clip(CircleShape)
                                    .background(colors.primary),
                            )
                        }
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title.ifBlank { "未命名" },
                color = colors.onSurface,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            meta?.invoke()
        }
        val menu: @Composable () -> Unit = {
            AliStageMenu(expanded = hasMenu && menuOpen, onDismissRequest = { menuOpen = false }) {
                extraMenuItems?.invoke { menuOpen = false }
                if (videoActions && aid > 0) {
                    val inLater = aid in LocalWatchLaterAids.current
                    DropdownMenuItem(
                        text = { Text(if (inLater) "已在稍后再看" else "稍后再看") },
                        onClick = {
                            menuOpen = false
                            QuickActions.addWatchLater(VideoItem(aid = aid, title = title))
                        },
                    )
                }
                if (videoActions && (author.isNotBlank() || ownerMid > 0)) {
                    DropdownMenuItem(
                        text = { Text("屏蔽此 UP 主") },
                        onClick = {
                            menuOpen = false
                            ContentFilter.blockUp(ownerMid, author)
                        },
                    )
                }
                if (videoActions && title.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("屏蔽此标题") },
                        onClick = {
                            menuOpen = false
                            ContentFilter.blockTitle(title)
                        },
                    )
                }
            }
        }
        val overflow: @Composable () -> Unit = {
            if (hasMenu && menuButtonLabel != null) {
                Box {
                    AliStageIconButton(Icons.Filled.MoreVert, menuButtonLabel, { menuOpen = true },
                        modifier = if (compact) Modifier.size(34.dp, 44.dp) else Modifier)
                    menu()
                }
            } else menu()
        }
        if (stackActions && trailing != null && hasMenu && menuButtonLabel != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(content = trailing)
                overflow()
            }
        } else {
            trailing?.invoke(this)
            overflow()
        }
    }
}
