package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    noinline create: () -> VM,
): VM {
    return viewModel(key = key) { create() }
}

/**
 * 账号相关数据（历史/收藏/稍后再看/私信）的视图模型：键里带账号标识。
 * 视图模型是 Activity 级缓存，换号后旧实例还活着——不带账号标识就会
 * 继续显示上一个账号的数据。账号变化 → 键变化 → 旧实例销毁、新实例重建。
 */
@Composable
inline fun <reified VM : ViewModel> accountViewModel(
    key: String,
    noinline create: () -> VM,
): VM {
    val uid = app.ailiaili.core.data.AppGraph.repo.session.collectAsState().value.accountKey.orEmpty()
    return viewModel(key = "$key@$uid") { create() }
}

@Composable
fun LoadBox(
    loading: Boolean,
    error: String?,
    empty: Boolean,
    emptyText: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String? = null,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        when {
            loading && empty -> BiliLoadingState(
                modifier = Modifier.align(Alignment.Center),
                label = "加载中…",
            )
            error != null && empty -> BiliErrorState(
                message = error,
                onRetry = onRetry,
                modifier = Modifier.align(Alignment.Center),
            )
            empty && !loading -> BiliEmptyState(
                title = emptyText,
                message = emptyMessage,
                modifier = Modifier.align(Alignment.Center),
            )
            else -> content()
        }
        if (loading && !empty) {
            var showProgress by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(180)
                showProgress = true
            }
            if (showProgress) {
                if (LocalAliReducedMotion.current) {
                    BiliBusyIndicator(Modifier.align(Alignment.TopEnd).padding(8.dp).size(16.dp))
                } else {
                    LinearProgressIndicator(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp))
                }
            }
        }
    }
}

@Composable
fun VideoGrid(
    items: List<VideoItem>,
    onClick: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: (() -> Unit)? = null,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(12.dp),
    /** 提供后卡片菜单出现「不感兴趣」（推荐流负反馈）；其他列表不传。 */
    onDislike: ((VideoItem) -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val textScale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    val loadLatest by rememberUpdatedState(onLoadMore)
    if (onLoadMore != null) {
        LaunchedEffect(state, items.size, header != null) {
            snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .collect { last ->
                    val videoIndex = last - if (header == null) 0 else 1
                    if (items.isNotEmpty() && videoIndex >= items.size - 4) loadLatest?.invoke()
                }
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(LocalWindowForm.current.gridMin * textScale),
        state = state,
        modifier = modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (header != null) {
            item(key = "video-grid-header", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.withItemMotion { animateItem() }) { header() }
            }
        }
        items(items, key = { it.stableKey + it.title }) { item ->
            VideoCard(item, onClick, onAuthor, Modifier.withItemMotion { animateItem() }, onDislike)
        }
        if (footer != null) {
            item(span = { GridItemSpan(maxLineSpan) }) { footer() }
        }
    }
}

@Composable
fun VideoCard(
    item: VideoItem,
    onClick: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
    onDislike: ((VideoItem) -> Unit)? = null,
) {
    var previewCover by remember(item.cover) { mutableStateOf(false) }
    var menuOpen by remember(item.stableKey) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val authorStyle = MaterialTheme.typography.labelMedium
    val authorHeight = with(LocalDensity.current) { maxOf(18.dp, authorStyle.lineHeight.toDp()) }
    Column(
        modifier.fillMaxWidth()
            .biliPressScale(interaction, pressedScale = .98f)
            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
            .aliControlFeedback(interaction, leadingMark = true)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onClick(item) },
                onLongClick = {
                    // 安卓没有右键/悬停：长按必须能打开菜单（稍后再看/屏蔽），
                    // 否则这些操作在安卓完全不可达。桌面长按仍是封面预览。
                    if (app.ailiaili.core.data.isDesktopHost()) {
                        if (item.cover.isNotBlank()) previewCover = true
                    } else {
                        menuOpen = true
                    }
                },
            )
            .secondaryClick {
                menuOpen = true
            },
    ) {
        VideoCover(item, previewEnabled = !menuOpen && !previewCover)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val authorLink = if (item.author.isNotBlank() && item.ownerMid > 0) {
                Modifier.clip(RoundedCornerShape(50)).clickable(onClickLabel = "查看作者主页") { onAuthor(item) }
            } else Modifier
            Row(
                modifier = Modifier.height(authorHeight).then(authorLink),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.author.isNotBlank()) {
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        if (item.ownerFace.isNotBlank()) {
                            AsyncImage(
                                model = app.ailiaili.core.model.cdnThumb(item.ownerFace, 48),
                                contentDescription = null,
                                modifier = Modifier.matchParentSize().clip(CircleShape)
                                    .background(colors.surfaceContainerHighest),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        item.author,
                        modifier = Modifier.weight(1f, fill = false),
                        style = authorStyle,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.authorFollowed) {
                        Text("已关注", color = colors.primary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
        AliStageMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (onDislike != null && !item.isLive && item.feedbackId.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("不感兴趣") },
                    onClick = {
                        menuOpen = false
                        onDislike(item)
                    },
                )
            }
            if (!item.isLive && item.aid > 0) {
                DropdownMenuItem(
                    text = { Text(if (item.aid in LocalWatchLaterAids.current) "已在稍后再看" else "稍后再看") },
                    onClick = {
                        menuOpen = false
                        QuickActions.addWatchLater(item)
                    },
                )
            }
            if (item.cover.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("预览封面") },
                    onClick = {
                        menuOpen = false
                        previewCover = true
                    },
                )
            }
            if (item.author.isNotBlank() || item.ownerMid > 0) {
                DropdownMenuItem(
                    text = { Text("屏蔽此 UP 主") },
                    onClick = {
                        menuOpen = false
                        ContentFilter.blockUp(item.ownerMid, item.author)
                    },
                )
            }
            if (item.title.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("屏蔽此标题") },
                    onClick = {
                        menuOpen = false
                        ContentFilter.blockTitle(item.title)
                    },
                )
            }
        }
    }
    if (previewCover) {
        AvatarPreviewDialog(
            url = item.cover,
            name = item.title,
            onDismiss = { previewCover = false },
            onSaved = {},
        )
    }
}

private val CoverScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.72f),
)

val LocalVideoCardPreview = staticCompositionLocalOf<(@Composable (VideoItem, Modifier) -> Unit)?> { null }

@Composable
private fun VideoCover(item: VideoItem, previewEnabled: Boolean) {
    val later = item.aid in LocalWatchLaterAids.current
    var hovered by remember(item.stableKey) { mutableStateOf(false) }
    val preview = LocalVideoCardPreview.current
    val eligible = hovered && previewEnabled && preview != null && !item.isLive && item.bvid.isNotBlank() &&
        LocalWindowInfo.current.isWindowFocused
    var showPreview by remember(eligible, item.bvid, item.cid) { mutableStateOf(false) }
    if (eligible) LaunchedEffect(item.bvid, item.cid) {
        delay(350)
        showPreview = true
    }
    var coverLoading by remember(item.cover) { mutableStateOf(true) }
    val context = LocalPlatformContext.current
    val reducedMotion = LocalAliReducedMotion.current
    val image = remember(context, item.cover, reducedMotion) {
        ImageRequest.Builder(context)
            .data(app.ailiaili.core.model.cdnThumb(item.cover, 800, 500))
            .crossfade(if (reducedMotion) 0 else 140)
            .build()
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .coverShimmer(coverLoading)
            .hoverAware { hovered = it },
    ) {
        AsyncImage(
            model = image,
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            onState = { state ->
                coverLoading = state is coil3.compose.AsyncImagePainter.State.Loading
            },
        )
        if (showPreview && preview != null) preview(item, Modifier.matchParentSize())
        else VideoCoverDetails(item)
        if (!item.isLive && item.aid > 0 && (hovered || later)) {
            Surface(
                onClick = { QuickActions.addWatchLater(item) },
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(30.dp),
                shape = RoundedCornerShape(8.dp),
                color = if (later) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f),
                contentColor = Color.White,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (later) Icons.Filled.Check else Icons.Filled.Schedule,
                        contentDescription = if (later) "已在稍后再看" else "稍后再看",
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.VideoCoverDetails(item: VideoItem) {
    val compactStats = LocalWindowForm.current.widthClass == WidthClass.Compact ||
        LocalDensity.current.fontScale > 1.15f
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(44.dp)
            .background(CoverScrim),
    )
    if (item.isLive || item.reason.isNotBlank()) {
        Column(
            Modifier.align(Alignment.TopStart)
                .padding(start = 6.dp, top = 6.dp, end = if (!item.isLive && item.aid > 0) 42.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (item.isLive) {
                BiliBadge("直播中", tone = BiliBadgeTone.Dark, style = BiliBadgeStyle.Solid)
            }
            BiliBadge(item.reason, tone = BiliBadgeTone.Dark, style = BiliBadgeStyle.Solid)
        }
    }
    Row(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (item.isLive) {
                formatCount(item.viewCount).takeIf { it.isNotBlank() }?.let {
                    CoverStat(Icons.Filled.Person, "$it 人气")
                }
            } else if (item.statsReady) {
                formatCount(item.viewCount).takeIf { it.isNotBlank() }?.let {
                    CoverStat(Icons.Filled.PlayArrow, it)
                }
                if (!compactStats) {
                    formatCount(item.danmakuCount).takeIf { it.isNotBlank() }?.let {
                        CoverStat(Icons.AutoMirrored.Filled.Comment, it)
                    }
                }
            }
        }
        val duration = item.durationText
        if (!item.isLive && duration.isNotBlank() && duration != "--:--") {
            Text(
                duration,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CoverStat(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = Color.White,
        )
        Text(
            text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


