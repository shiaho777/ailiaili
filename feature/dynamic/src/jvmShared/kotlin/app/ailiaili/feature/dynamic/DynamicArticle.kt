package app.ailiaili.feature.dynamic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
internal fun DynamicArticle(
    entry: DynamicEntry,
    vm: DynamicDetailViewModel,
    total: Long,
    onAuthor: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    openLink: (String, String?) -> Unit,
    showComments: () -> Unit,
) {
    val post = entry.post
    val colors = MaterialTheme.colorScheme
    AliStagePanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val interaction = remember { MutableInteractionSource() }
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .biliPressScale(interaction, .98f)
                    .aliControlFeedback(interaction)
                    .clickable(interaction, null, enabled = entry.authorMid > 0, role = Role.Button,
                        onClickLabel = "打开 UP 主主页") { onAuthor(entry.authorMid) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FeedAvatar(entry.authorName, entry.authorFace, Modifier.size(42.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.authorName, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val kind = when {
                        entry.forwarded -> "转发"
                        entry.isVideo -> "视频投稿"
                        post?.pics?.isNotEmpty() == true -> "图文"
                        else -> "动态"
                    }
                    val time = entry.pubTs.takeIf { it > 0 }?.let { formatRelativeTime(it) }
                    Text(listOfNotNull(time, kind).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
                if (entry.authorMid > 0) Icon(Icons.Filled.ChevronRight, null, tint = colors.onSurfaceVariant)
            }
            if (entry.desc.isNotBlank()) {
                SelectionContainer {
                    LinkifiedText(entry.desc, onOpenLink = openLink, fontSize = 15.sp, lineHeight = 25.sp)
                }
            }
            entry.original?.let { original ->
                val source = remember { MutableInteractionSource() }
                Row(
                    Modifier.fillMaxWidth().aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium)
                        .aliControlFeedback(source, leadingMark = true)
                        .clickable(source, null, role = Role.Button) { openLink("https://t.bilibili.com/${original.id}", null) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FeedAvatar(original.authorName, original.authorFace, Modifier.size(28.dp))
                    Text(original.authorName, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("查看原动态", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp), tint = colors.primary)
                }
            }
            if (post != null && (post.title.isNotBlank() || post.text.isNotBlank() && post.text != entry.desc)) {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (post.title.isNotBlank()) Text(post.title, style = MaterialTheme.typography.titleLarge)
                        if (post.text.isNotBlank() && post.text != entry.desc) {
                            LinkifiedText(post.text, onOpenLink = openLink, fontSize = 15.sp, lineHeight = 25.sp)
                        }
                    }
                }
            }
            if (post != null && post.pics.isNotEmpty()) {
                key(post.id, post.pics) { DynamicGallery(post.pics, entry.authorName) }
            }
            val video = entry.video
            if (video != null) {
                DynamicEntryCard(
                    entry = entry.copy(desc = "", post = null, forwarded = false, original = null),
                    onVideo = onVideo,
                    onAuthor = { onAuthor(it.ownerMid) },
                    onPost = {},
                    showAuthor = false,
                )
            }
            if (post != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiliActionPill(Icons.Filled.ThumbUp, "点赞 ${formatCount(post.likeCount)}".trim(),
                        Modifier.weight(1f), active = post.liked, accent = colors.primary, onClick = vm::togglePostLike)
                    if (post.canComment) {
                        BiliActionPill(Icons.AutoMirrored.Filled.Comment, "评论 ${formatCount(total)}".trim(),
                            Modifier.weight(1f), onClick = showComments)
                    }
                    if (video != null && video.aid > 0) {
                        val added = video.aid in LocalWatchLaterAids.current
                        AliStageIconButton(Icons.Filled.WatchLater, if (added) "已在稍后再看" else "稍后再看",
                            { QuickActions.addWatchLater(video) }, selected = added, enabled = !added)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DynamicGallery(pics: List<String>, author: String) {
    val pager = rememberPagerState { pics.size }
    val strip = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val multiple = pics.size > 1
    var preview by remember { mutableStateOf<Int?>(null) }
    var aspect by remember { mutableFloatStateOf(if (multiple) 1.45f else 16f / 9f) }
    val index = pager.currentPage
    fun select(page: Int) {
        scope.launch { pager.animateScrollToPage(page) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.surfaceContainer)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().aspectRatio(aspect)) { page ->
                val interaction = remember { MutableInteractionSource() }
                var failed by remember { mutableStateOf(false) }
                var attempt by remember { mutableIntStateOf(0) }
                key(attempt) {
                    AsyncImage(
                        model = cdnThumb(pics[page], 1280, 1600),
                        contentDescription = "查看图片 ${page + 1} / ${pics.size}",
                        modifier = Modifier.fillMaxSize().aliControlFeedback(interaction)
                            .clickable(interaction, null, role = Role.Button) { preview = page },
                        contentScale = ContentScale.Fit,
                        onError = { failed = true },
                        onSuccess = {
                            val size = it.painter.intrinsicSize
                            if (!multiple && size.isSpecified && size.height > 0 && size.width > 0) {
                                aspect = (size.width / size.height).coerceIn(.9f, 2.5f)
                            }
                        },
                    )
                }
                if (failed) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        BiliAssistChip("重试加载图片", { failed = false; attempt++ })
                    }
                }
            }
            AliStageIconButton(Icons.Filled.OpenInFull, "放大查看", { preview = index },
                Modifier.align(Alignment.TopEnd).padding(6.dp).aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.medium))
            if (multiple) {
                BiliBadge("${index + 1} / ${pics.size}", Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    tone = BiliBadgeTone.Dark, style = BiliBadgeStyle.Solid)
            }
        }
        if (multiple) {
            LaunchedEffect(pager.settledPage) {
                val target = pager.settledPage
                val bounds = strip.layoutInfo
                if (bounds.visibleItemsInfo.none { it.index == target && it.offset >= 0 && it.offset + it.size <= bounds.viewportEndOffset }) {
                    strip.animateScrollToItem((target - 1).coerceAtLeast(0))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AliStageIconButton(Icons.Filled.ChevronLeft, "上一张图片", { select(index - 1) }, enabled = index > 0)
                LazyRow(state = strip, modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    itemsIndexed(pics) { i, url ->
                        val interaction = remember { MutableInteractionSource() }
                        AsyncImage(
                            model = cdnThumb(url, 144),
                            contentDescription = "切换到第 ${i + 1} 张图片",
                            modifier = Modifier.size(50.dp)
                                .border(2.dp, if (index == i) colors.primary else Color.Transparent, MaterialTheme.shapes.medium)
                                .padding(4.dp).clip(MaterialTheme.shapes.small)
                                .background(colors.surfaceContainerHighest)
                                .aliControlFeedback(interaction)
                                .clickable(interaction, null, role = Role.Button) { select(i) },
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                AliStageIconButton(Icons.Filled.ChevronRight, "下一张图片", { select(index + 1) }, enabled = index < pics.lastIndex)
            }
        }
    }
    preview?.let { initial ->
        AvatarPreviewDialog(
            url = pics[initial], name = author, urls = pics,
            onDismiss = { preview = null }, onSaved = QuickActions::showToast,
            onPageChange = { page -> scope.launch { pager.scrollToPage(page) } },
        )
    }
}
