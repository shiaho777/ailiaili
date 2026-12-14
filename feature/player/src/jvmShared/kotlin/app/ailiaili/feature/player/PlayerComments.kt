package app.ailiaili.feature.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.formatClock

internal fun playerPanelWidth(window: Dp): Dp =
    minOf(window, (window * .42f).coerceIn(332.dp, 460.dp))

@Composable
internal fun PlayerPanelHeader(name: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        AliStageIconButton(Icons.Filled.Close, "关闭$name", onClose, Modifier.size(52.dp),
            emphasized = true, iconSize = 22.dp)
    }
}

@Composable
internal fun PlayerComments(
    state: PlayerDiscussion,
    owner: Long,
    duration: Long,
    deletion: CommentDeletion?,
    onSpace: (Long) -> Unit,
    onReaction: (Comment, Boolean) -> Unit,
    onReply: (Long, Comment) -> Unit,
    onPreview: (List<String>, Int, String) -> Unit,
    onLink: (String, String?) -> Unit,
    onDetail: (Comment) -> Unit,
    onSeek: (Long) -> Unit,
    onSearchFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val deleted = deletion?.deletedIds.orEmpty()
    val stream = state.stream
    val thread = state.root
    val filter = state.filter
    val filtered = thread == null && filter.active
    val scroll = if (filtered) stream.filteredPosition else stream.position
    val colors = MaterialTheme.colorScheme
    val rows by remember(state, deleted, owner, duration) {
        derivedStateOf { state.rows(deleted, owner, duration) }
    }
    LaunchedEffect(stream) { stream.start() }
    val scrolled by remember(scroll) { derivedStateOf { scroll.firstVisibleItemIndex > 0 } }
    Column(modifier) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp)) {
            if (thread != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AliStageIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回评论列表", { state.back() })
                    Column(Modifier.weight(1f)) {
                        Text("${maxOf(thread.replyCount, stream.total, stream.items.size)} 条回复",
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(thread.name + " · " + thread.message.ifBlank { "图片" },
                            maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    AliStageIconButton(Icons.Filled.OpenInFull, "全屏查看回复", { onDetail(thread) })
                    CommentPosition(stream, scrolled, { scroll.requestScrollToItem(0) })
                }
            } else if (state.searching) {
                SideSearch("评论", "搜评论、回复或用户", filter.query, {
                    state.changeFilter(filter.copy(query = it))
                }, onSearchFocus, { state.back() })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BiliFilterChip(filter.up, { state.changeFilter(filter.copy(up = !filter.up)) }, { Text("只看 UP") })
                    BiliFilterChip(filter.images, { state.changeFilter(filter.copy(images = !filter.images)) }, { Text("有图") })
                    BiliFilterChip(filter.moments, { state.changeFilter(filter.copy(moments = !filter.moments)) }, { Text("时间点") })
                    if (filtered) Text("${rows.size} 条", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            } else {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AliStageTabs(listOf("热门", "最新"), state.sort, {
                        if (state.sort == it) scroll.requestScrollToItem(0) else state.sort = it
                    })
                    BiliFilterChip(filter.up, { state.changeFilter(filter.copy(up = !filter.up)) }, { Text("只看 UP") })
                    AliStageIconButton(Icons.Filled.Search, "搜索和筛选评论", { state.searching = true })
                    CommentPosition(stream, scrolled, { scroll.requestScrollToItem(0) })
                }
            }
        }
        stream.refreshFailure?.let { BiliPaginationFooter(false, it, stream::retry, retryLabel = "重新加载") }
        key(stream, filtered) {
            val viewport = remember { LayoutBoundsHolder() }
            LazyColumn(
                Modifier.fillMaxSize().layoutBounds(viewport).smoothWheelScroll(scroll, LocalWheelSpeed.current),
                state = scroll, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp),
            ) {
                itemsIndexed(rows, key = { _, row -> row.comment.rpid }) { index, row ->
                    val comment = row.comment
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp),
                        color = colors.outlineVariant.copy(alpha = .42f))
                    CommentBlock(
                        comment, emptyList(), row.root.rpid, onSpace,
                        onLike = { onReaction(it, true) },
                        onDislike = { onReaction(it, false) },
                        onReply = onReply, onExpand = null, onPreviewImage = onPreview,
                        onOpenLink = onLink, deletion = deletion, compact = true,
                        messageActions = {
                            val marks = remember(comment.message, duration) { commentMoments(comment.message, duration) }
                            if (marks.isNotEmpty()) FlowRow(Modifier.padding(top = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                marks.forEach { time ->
                                    BiliAssistChip(formatClock(time), { onSeek(time) },
                                        leadingIcon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp)) })
                                }
                            }
                        },
                    )
                    if (thread == null && (row.root.replyCount > 0 || row.root.rpid != comment.rpid)) {
                        ThreadPreview(row) { state.open(row.root) }
                    }
                }
                if (rows.isEmpty() && stream.failure == null && !stream.busy && !stream.initializing) item {
                    BiliEmptyState(
                        if (filtered) "已加载的讨论中没有匹配项" else "还没有评论",
                        modifier = Modifier.fillMaxWidth(),
                        action = if (filtered) ({ TextButton({ state.changeFilter(CommentFilter()) }) { Text("清除筛选") } }) else null,
                    )
                }
                if (stream.refreshFailure == null) item {
                    when {
                        stream.initializing -> BiliLoadingState(Modifier.fillMaxWidth().padding(16.dp), "加载评论中…")
                        filtered && !stream.busy && stream.failure == null -> stream.next?.let { page ->
                            BiliPaginationFooter(false, null, { stream.more(page) })
                        }
                        else -> BiliAutoPaginationFooter(viewport, stream.next, stream.busy, stream.failure, stream::more, stream::retry)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentPosition(stream: CommentStream, scrolled: Boolean, toTop: () -> Unit) {
    if (scrolled) AliStageIconButton(Icons.Filled.KeyboardArrowUp, "回到顶部", toTop)
    else if (stream.busy) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        BiliBusyIndicator(Modifier.size(18.dp))
    } else AliStageIconButton(Icons.Filled.Refresh, "刷新讨论", {
        toTop()
        stream.refresh()
    })
}

@Composable
private fun ThreadPreview(row: DiscussionRow, open: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val replyHit = row.root.rpid != row.comment.rpid
    val sample = if (replyHit) row.root else row.preview
    Row(Modifier.fillMaxWidth().padding(start = 42.dp, bottom = 5.dp)
        .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small)
        .clip(MaterialTheme.shapes.small).aliControlFeedback(interaction)
        .clickable(interaction, null, role = Role.Button, onClick = open)
        .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (sample != null) {
                val author = if (sample.up) "UP 主" else sample.name
                Text("${author}：${sample.message.ifBlank { "图片" }}", style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(if (replyHit) "查看上下文" else "查看 ${row.root.replyCount} 条回复",
                style = MaterialTheme.typography.labelLarge, color = colors.primary, fontWeight = FontWeight.SemiBold)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
    }
}
