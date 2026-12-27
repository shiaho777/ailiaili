package app.ailiaili.core.designsystem

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiBadge
import ui.feice.mochi.basic.MochiAvatar
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.mochi.M3Checkbox
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import kotlinx.coroutines.delay
import ui.feice.mochi.theme.defaultShapes

@Composable
fun LoadBox(
    loading: Boolean,
    error: String?,
    empty: Boolean,
    emptyText: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String? = null,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = loading && !empty,
    refreshEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (onRefresh == null) {
        LoadBody(loading, error, empty, emptyText, onRetry, modifier, emptyMessage, content)
    } else {
        BiliRefreshBox(refreshing, onRefresh, modifier.fillMaxSize(), refreshEnabled && !loading) {
            LoadBody(loading && !refreshing, error, empty, emptyText, onRetry, Modifier, emptyMessage, content)
        }
    }
}

@Composable
private fun LoadBody(
    loading: Boolean,
    error: String?,
    empty: Boolean,
    emptyText: String,
    onRetry: () -> Unit,
    modifier: Modifier,
    emptyMessage: String?,
    content: @Composable () -> Unit,
) {
    if (empty) {
        BrowsePlaceholder(modifier.fillMaxSize()) {
            when {
                loading -> BiliLoadingState(
                    modifier = Modifier.align(Alignment.Center),
                    label = "加载中…",
                )
                error != null -> BiliErrorState(
                    message = error,
                    onRetry = onRetry,
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> BiliEmptyState(
                    title = emptyText,
                    message = emptyMessage,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        return
    }
    Box(modifier.fillMaxSize()) {
        content()
        if (loading) {
            var showProgress by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(180)
                showProgress = true
            }
            val progress by animateFloatAsState(
                targetValue = if (showProgress) 1f else 0f,
                animationSpec = aliSpring(AliSpring.Gentle),
                label = "loadBoxBusy",
            )
            if (progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .graphicsLayer {
                            alpha = progress.coerceIn(0f, 1f)
                            val scale = 0.86f + 0.14f * progress
                            scaleX = scale
                            scaleY = scale
                        }
                        .aliMaterial(AliMaterial.Floating, CircleShape)
                        .padding(9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BiliBusyIndicator(Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun videoGridCells(compact: Boolean): GridCells {
    val min = LocalWindowForm.current.gridMin
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    return GridCells.Adaptive((if (compact) minOf(min, 192.dp) else min) * scale)
}

@Composable
private fun videoGridGap(compact: Boolean) = if (LocalWindowForm.current.useRail && !compact) 18.dp else 12.dp

internal class VideoColumns(private val adaptive: GridCells) : GridCells {
    private var widths by mutableStateOf(emptyList<Int>())

    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val sizes = with(adaptive) { calculateCrossAxisCellSizes(availableSize, spacing) }
        widths = sizes
        return sizes
    }

    val count: Int get() = widths.size

    fun widthAt(index: Int): Int? = widths.takeIf { it.isNotEmpty() }?.let { it[index % it.size] }
}

@Composable
fun videoGridColumns(widthPx: Int, padding: PaddingValues, compact: Boolean): Int {
    val cells = videoGridCells(compact)
    val density = LocalDensity.current
    val gap = videoGridGap(compact)
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    return with(density) {
        val available = widthPx - padding.calculateLeftPadding(direction).roundToPx() -
            padding.calculateRightPadding(direction).roundToPx()
        with(cells) { calculateCrossAxisCellSizes(available.coerceAtLeast(0), gap.roundToPx()).size }
    }
}

@Composable
fun LoadMoreOnScroll(
    itemCount: Int,
    onLoadMore: (() -> Unit)?,
    headerCount: Int = 0,
    ahead: () -> Int = { 4 },
    lastVisibleIndex: () -> Int?,
) {
    if (onLoadMore == null || itemCount == 0) return
    val load by rememberUpdatedState(onLoadMore)
    val distance by rememberUpdatedState(ahead)
    val last by rememberUpdatedState(lastVisibleIndex)
    LaunchedEffect(itemCount, headerCount) {
        snapshotFlow { (last() ?: -1) >= headerCount + (itemCount - distance()).coerceAtLeast(0) }
            .collect { if (it) load() }
    }
}

internal fun videoGridKeys(items: List<VideoItem>): List<String> {
    val counts = HashMap<String, Int>()
    return items.map { item ->
        val id = "${item.stableKey}:${item.cid}"
        val occurrence = counts[id] ?: 0
        counts[id] = occurrence + 1
        if (occurrence == 0) id else "$id:$occurrence"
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
    compact: Boolean = false,
    prefetchEnabled: Boolean = true,
    selection: Set<String>? = null,
    selectionOrder: Map<String, Int>? = null,
    extraMenuItems: (@Composable (VideoItem, () -> Unit) -> Unit)? = null,
) {
    val keys by remember(items) { derivedStateOf { videoGridKeys(items) } }
    val form = LocalWindowForm.current
    val adaptive = videoGridCells(compact)
    val columns = remember(adaptive) { VideoColumns(adaptive) }
    val headerCount = if (header == null) 0 else 1
    LoadMoreOnScroll(items.size, onLoadMore, headerCount, ahead = { (columns.count * 3).coerceIn(4, 16) }) {
        state.layoutInfo.visibleItemsInfo.lastOrNull()?.index
    }
    if (prefetchEnabled) PrefetchGridCovers(items, state, headerCount, columns, selection == null)
    StageLazyGrid(
        columns = columns,
        state = state,
        modifier = modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(videoGridGap(compact)),
        verticalArrangement = Arrangement.spacedBy(if (form.useRail && !compact) 22.dp else 16.dp),
    ) {
        if (header != null) {
            item(key = "video-grid-header", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                Box(stageGridItem()) { header() }
            }
        }
        items(items.size, key = { keys[it] }) { index ->
            val item = items[index]
            VideoCard(item, onClick, onAuthor, stageGridItem(), onDislike,
                selection?.contains(item.stableKey), extraMenuItems, selectionOrder?.get(item.stableKey),
                cellWidthPx = columns.widthAt(index), grid = state)
        }
        if (footer != null) {
            item(key = "video-grid-footer", contentType = "footer", span = { GridItemSpan(maxLineSpan) }) { footer() }
        }
    }
}

@Composable
private fun CardDetails(cellWidthPx: Int?, content: @Composable (Dp) -> Unit) {
    val start = 10.dp
    val end = 6.dp
    val modifier = Modifier.fillMaxWidth().padding(start = start, top = 10.dp, end = end, bottom = 12.dp)
    if (cellWidthPx == null) {
        BoxWithConstraints(modifier) { content(maxWidth) }
    } else {
        val available = with(LocalDensity.current) {
            (cellWidthPx - start.roundToPx() - end.roundToPx()).coerceAtLeast(0).toDp()
        }
        Box(modifier) { content(available) }
    }
}

@Composable
fun VideoCard(
    item: VideoItem,
    onClick: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
    onDislike: ((VideoItem) -> Unit)? = null,
    checked: Boolean? = null,
    extraMenuItems: (@Composable (VideoItem, () -> Unit) -> Unit)? = null,
    selectionNumber: Int? = null,
    cellWidthPx: Int? = null,
    grid: LazyGridState? = null,
) {
    var previewCover by remember(item.cover) { mutableStateOf(false) }
    var menuOpen by remember(item.stableKey) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val authorInteraction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val input = if (checked != null) {
        Modifier.toggleable(checked, interaction, indication = null, role = Role.Checkbox) { onClick(item) }
    } else {
        Modifier
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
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
            .prepareVideoOnPress(item)
            .secondaryClick {
                menuOpen = true
            }
    }
    val hovered by interaction.collectIsHoveredAsState()
    val surface by animateColorAsState(
        when {
            checked == true -> colors.secondaryContainer
            hovered -> colors.surfaceContainerHigh
            else -> colors.surface
        },
        aliSpring(AliSpring.Snappy),
    )
    val shape = biliControlShape(interaction, selected = checked == true, resting = 20.dp)
    StageSurface(
        modifier.fillMaxWidth().browsePress(interaction, shape).then(input),
        shape = shape,
        color = surface,
    ) {
        Column {
            VideoCover(item, cellWidthPx, grid, previewEnabled = checked == null && !menuOpen && !previewCover)
            CardDetails(cellWidthPx) { maxWidth ->
                val wide = maxWidth >= 244.dp
                val authorLink = if (checked == null && item.author.isNotBlank() && item.ownerMid > 0) {
                    Modifier.clip(MaterialTheme.shapes.extraSmall)
                        .stagePress(authorInteraction, MaterialTheme.shapes.extraSmall)
                        .clickable(authorInteraction, indication = null, role = Role.Button, onClickLabel = "查看作者主页") {
                            onAuthor(item)
                        }
                } else Modifier
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 0.dp)) {
                    if (wide && item.author.isNotBlank()) {
                        MochiAvatar(Modifier.padding(top = 2.dp).then(authorLink), size = 32.dp) {
                            Box(Modifier.fillMaxSize().background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                                Text(
                                    item.author.substring(0, item.author.offsetByCodePoints(0, 1)), color = colors.onPrimaryContainer,
                                    style = MaterialTheme.typography.titleSmall, maxLines = 1,
                                )
                                if (item.ownerFace.isNotBlank()) AsyncImage(
                                    model = app.ailiaili.core.model.cdnThumb(item.ownerFace, 80),
                                    contentDescription = item.author,
                                    modifier = Modifier.matchParentSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            item.title,
                            style = if (wide) MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold, lineHeight = MaterialTheme.typography.titleMedium.lineHeight,
                            ) else MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        if (item.author.isNotBlank()) Row(
                            modifier = authorLink,
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                item.author, modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (item.authorFollowed) BiliBadge("已关注")
                        }
                        val detailed = maxWidth >= 316.dp
                        val meta = remember(item, detailed) { videoCardMetadata(item, detailed) }
                        if (meta.isNotEmpty()) Text(
                            meta, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (checked == true && selectionNumber != null) {
                        MochiBadge(selectionNumber.toString(), color = colors.primary, contentColor = colors.onPrimary)
                    } else if (checked != null) {
                        M3Checkbox(checked, null, Modifier.size(if (wide) 28.dp else 24.dp))
                    } else Box {
                        AliStageIconButton(
                            Icons.Filled.MoreVert, "更多视频操作", { menuOpen = true },
                            modifier = Modifier.size(if (wide) 40.dp else 34.dp), iconSize = 20.dp,
                        )
                        VideoCardMenu(item, menuOpen, { menuOpen = false }, { previewCover = true }, onDislike, extraMenuItems)
                    }
                }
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

internal fun videoCardMetadata(item: VideoItem, wide: Boolean): String {
    val plays = formatCount(item.viewCount)
    val comments = formatCount(item.danmakuCount)
    return buildList {
        if (plays.isNotEmpty() && (item.statsReady || item.isLive)) add(if (item.isLive) "$plays 人气" else "$plays 播放")
        if (wide && item.statsReady && !item.isLive && comments.isNotEmpty()) add("$comments 弹幕")
        if (!item.isLive && item.pubdate > 0) {
            val time = formatRelativeTime(item.pubdate)
            add(if (':' in time) time.substringBefore(' ') else time)
        }
    }.joinToString(" · ")
}

@Composable
private fun BoxScope.VideoCardMenu(
    item: VideoItem,
    menuOpen: Boolean,
    close: () -> Unit,
    preview: () -> Unit,
    onDislike: ((VideoItem) -> Unit)?,
    extraMenuItems: (@Composable (VideoItem, () -> Unit) -> Unit)?,
) {
    AliStageMenu(expanded = menuOpen, onDismissRequest = close) {
        extraMenuItems?.invoke(item, close)
        if (onDislike != null && !item.isLive && item.feedbackId.isNotBlank()) {
            BiliMenuItem(
                text = "不感兴趣",
                onClick = {
                    close()
                    onDislike(item)
                },
            )
        }
        if (!item.isLive && item.aid > 0) {
            BiliMenuItem(
                text = if (item.aid in LocalWatchLaterAids.current) "已在稍后再看" else "稍后再看",
                onClick = {
                    close()
                    QuickActions.addWatchLater(item)
                },
            )
        }
        if (item.cover.isNotBlank()) {
            BiliMenuItem(
                text = "预览封面",
                onClick = {
                    close()
                    preview()
                },
            )
        }
        if (item.author.isNotBlank() || item.ownerMid > 0) {
            BiliMenuItem(
                text = "屏蔽此 UP 主",
                onClick = {
                    close()
                    ContentFilter.blockUp(item.ownerMid, item.author)
                },
            )
        }
        if (item.title.isNotBlank()) {
            BiliMenuItem(
                text = "屏蔽此标题",
                onClick = {
                    close()
                    ContentFilter.blockTitle(item.title)
                },
            )
        }
    }
}

val LocalVisibleVideos = compositionLocalOf<(suspend (List<VideoItem>) -> Unit)?> { null }
val LocalVideoIntent = compositionLocalOf<(suspend (VideoItem) -> Unit)?> { null }
val LocalVideoPress = compositionLocalOf<((VideoItem) -> Unit)?> { null }

@Composable
internal fun Modifier.prepareVideoOnPress(item: VideoItem?): Modifier {
    val prepare = LocalVideoPress.current ?: return this
    if (item == null || item.isLive || item.bvid.isBlank()) return this
    return pointerInput(prepare, item.bvid, item.cid) {
        awaitEachGesture {
            val down = awaitFirstDown()
            if (down.type == PointerType.Mouse && currentEvent.buttons.isPrimaryPressed) prepare(item)
        }
    }
}

val LocalVideoCardPreview = compositionLocalOf<(@Composable (VideoItem, Modifier) -> Unit)?> { null }

@Composable
private fun VideoCover(item: VideoItem, cellWidthPx: Int?, grid: LazyGridState?, previewEnabled: Boolean) {
    val later = item.aid in LocalWatchLaterAids.current
    var hovered by remember(item.stableKey) { mutableStateOf(false) }
    val preview = LocalVideoCardPreview.current
    var intent by remember(item.bvid, item.cid) { mutableStateOf(false) }
    val eligible = intent && hovered && previewEnabled && preview != null && !item.isLive && item.bvid.isNotBlank() &&
        grid?.isScrollInProgress != true && LocalWindowInfo.current.isWindowFocused
    val anticipate = LocalVideoIntent.current
    if (eligible && anticipate != null && item.cid > 0) {
        LaunchedEffect(anticipate, item.bvid, item.cid) {
            delay(140)
            anticipate(item)
        }
    }
    var showPreview by remember(eligible, item.bvid, item.cid) { mutableStateOf(false) }
    if (intent) LaunchedEffect(eligible, item.bvid, item.cid) {
        if (eligible) {
            delay(350)
            showPreview = true
        } else intent = false
    }
    var coverLoading by remember(item.cover) { mutableStateOf(true) }
    val context = LocalPlatformContext.current
    val image = remember(context, item.cover, cellWidthPx) {
        gridThumbnail(item.cover, cellWidthPx).request(context)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(defaultShapes().medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .hoverAware({ intent = it && grid?.isScrollInProgress != true }) { hovered = it },
    ) {
        BiliCoverSkeleton(coverLoading, Modifier.matchParentSize()) {
            AsyncImage(
                model = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onState = { state ->
                    coverLoading = state is coil3.compose.AsyncImagePainter.State.Loading
                },
            )
        }
        if (showPreview && preview != null) preview(item, Modifier.matchParentSize())
        else VideoCoverDetails(item)
        if (!item.isLive && item.aid > 0) {
            StageReveal(hovered || later, modifier = Modifier.align(Alignment.TopEnd)) {
                StageButton(
                    { QuickActions.addWatchLater(item) },
                    Modifier.padding(6.dp).size(38.dp).semantics {
                        contentDescription = if (later) "已在稍后再看" else "稍后再看"
                    },
                    fill = if (later) MaterialTheme.colorScheme.primaryContainer else Color.Black.copy(alpha = .55f),
                    ink = if (later) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                    padding = PaddingValues(0.dp),
                    minHeight = 38.dp,
                ) {
                    StageGlyph(if (later) Icons.Filled.Check else Icons.Filled.Schedule, 19.dp)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.VideoCoverDetails(item: VideoItem) {
    if (item.isLive || item.reason.isNotBlank()) {
        Column(
            Modifier.align(Alignment.TopStart)
                .padding(start = 8.dp, top = 8.dp, end = if (!item.isLive && item.aid > 0) 42.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (item.isLive) {
                BiliBadge("直播中", tone = BiliBadgeTone.Accent, style = BiliBadgeStyle.Solid)
            }
            BiliBadge(item.reason, tone = BiliBadgeTone.Dark, style = BiliBadgeStyle.Solid)
        }
    }
    if (!item.isLive && item.durationText.isNotBlank() && item.durationText != "--:--") {
        Text(
            item.durationText,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(Color.Black.copy(alpha = .78f), MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 5.dp, vertical = 2.dp),
            color = Color.White, style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}
