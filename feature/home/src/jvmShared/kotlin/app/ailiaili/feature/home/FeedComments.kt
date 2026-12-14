package app.ailiaili.feature.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.toggleReaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class CommentOrder(val label: String, val mode: Int) {
    Popular("热门", 3),
    Latest("最新", 2),
}

private fun List<Comment>.replaceComment(target: Comment): List<Comment> = map { root ->
    when {
        root.rpid == target.rpid -> target
        root.replies.any { it.rpid == target.rpid } ->
            root.copy(replies = root.replies.map { if (it.rpid == target.rpid) target else it })
        else -> root
    }
}

internal data class FeedCommentFilter(val query: String = "", val authorOnly: Boolean = false, val pictures: Boolean = false) {
    val active get() = query.isNotBlank() || authorOnly || pictures
    private val terms = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)

    fun matches(comment: Comment, owner: Long): Boolean =
        (!authorOnly || comment.up || owner > 0 && comment.mid == owner) &&
            (!pictures || comment.pictures.isNotEmpty()) &&
            terms.all { comment.message.contains(it, true) || comment.name.contains(it, true) }
}

internal class FeedDrafts {
    private val values = mutableStateMapOf<Pair<String, Long>, String>()

    operator fun get(key: Pair<String, Long>) = values[key].orEmpty()

    operator fun set(key: Pair<String, Long>, text: String) {
        if (text.isEmpty()) values.remove(key) else values[key] = text
    }
}

@Composable
internal fun FeedComments(
    item: VideoItem,
    onClose: () -> Unit,
    onCommentDetail: (Long, Long) -> Unit,
    onSpace: (Long) -> Unit,
    onVideo: (VideoItem, Long) -> Unit,
    modifier: Modifier = Modifier,
    drafts: FeedDrafts,
    onTotal: (Long) -> Unit,
) {
    var order by remember(item.stableKey) { mutableStateOf(CommentOrder.Popular) }
    var total by remember(item.stableKey) { mutableStateOf<Int?>(null) }
    var comments by remember(item.stableKey) { mutableStateOf<List<Comment>>(emptyList()) }
    var aid by remember(item.stableKey) { mutableLongStateOf(item.aid) }
    var requestedCursor by remember(item.stableKey) { mutableIntStateOf(0) }
    var retry by remember(item.stableKey) { mutableIntStateOf(0) }
    var loading by remember(item.stableKey) { mutableStateOf(true) }
    var nextCursor by remember(item.stableKey) { mutableStateOf<Int?>(null) }
    var error by remember(item.stableKey) { mutableStateOf<String?>(null) }
    var reacting by remember(item.stableKey) { mutableStateOf(emptySet<Long>()) }
    var replyExtra by remember(item.stableKey) { mutableStateOf<Map<Long, List<Comment>>>(emptyMap()) }
    var nextReplyPages by remember(item.stableKey) { mutableStateOf<Map<Long, Int?>>(emptyMap()) }
    var preview by remember { mutableStateOf<Triple<List<String>, Int, String>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(FeedCommentFilter()) }
    var expanding by remember { mutableStateOf(emptySet<Long>()) }
    var generation by remember { mutableIntStateOf(0) }
    val normal = rememberLazyListState()
    val filtered = rememberLazyListState()
    val scroll = if (filter.active) filtered else normal
    LaunchedEffect(filter) { if (filter.active) filtered.scrollToItem(0) }
    var replyRoot by remember(item.stableKey) { mutableLongStateOf(0L) }
    var replyTarget by remember(item.stableKey) { mutableStateOf<Comment?>(null) }
    val draftKey = item.stableKey to (replyTarget?.rpid ?: 0L)
    val draft = drafts[draftKey]
    var sending by remember { mutableStateOf(false) }
    val commentFocus = rememberCommentComposerFocus()
    val openExternal = rememberExternalLinkOpener("片流评论", item.stableKey)
    val session by AppGraph.repo.session.collectAsState()
    val scope = rememberCoroutineScope()
    val deletion = rememberCommentDeletion(aid)
    val visibleComments = deletion.visibleComments(comments)
    val visibleTotal = total?.let { (it - (comments.size - visibleComments.size)).coerceAtLeast(0) }
    LaunchedEffect(visibleTotal) { visibleTotal?.let { onTotal(it.toLong()) } }
    val visible = remember(visibleComments, filter, replyExtra, deletion?.deletedIds, item.ownerMid) {
        if (!filter.active) visibleComments else visibleComments.filter { root ->
            filter.matches(root, item.ownerMid) || deletion.visibleComments(replyExtra[root.rpid] ?: root.replies)
                .any { filter.matches(it, item.ownerMid) }
        }
    }
    fun reload() {
        requestedCursor = 0
        retry++
        scroll.requestScrollToItem(0)
    }
    fun more(cursor: Int) {
        if (loading || error != null || nextCursor != cursor || cursor == requestedCursor) return
        loading = true
        requestedCursor = cursor
    }
    LaunchedEffect(item.stableKey, order, requestedCursor, retry) {
        loading = true
        error = null
        if (requestedCursor == 0) {
            generation++
            expanding = emptySet()
        }
        try {
            val repository = AppGraph.repo
            if (aid <= 0) aid = repository.video(item.bvid).getOrThrow().aid
            check(aid > 0)
            val page = repository.comments(aid, requestedCursor, order.mode).getOrThrow()
            ensureActive()
            val loaded = if (requestedCursor == 0) page else page.appendTo(comments)
            comments = loaded.items
            nextCursor = loaded.next?.takeUnless { it == requestedCursor }
            if (requestedCursor == 0) {
                replyExtra = emptyMap()
                nextReplyPages = emptyMap()
            }
            if (loaded.total > 0 || requestedCursor == 0 && loaded.items.isEmpty()) total = loaded.total
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure.message?.takeIf { it.isNotBlank() } ?: "请稍后再试"
        } finally {
            if (isActive) loading = false
        }
    }
    fun replaceEverywhere(target: Comment) {
        comments = comments.replaceComment(target)
        replyExtra = replyExtra.mapValues { (_, list) -> list.map { if (it.rpid == target.rpid) target else it } }
    }
    fun expand(root: Long) {
        val requestedPage = nextReplyPages.getOrDefault(root, 1) ?: return
        val current = aid
        if (current <= 0 || root in expanding || loading && requestedCursor == 0) return
        val request = generation
        expanding = expanding + root
        scope.launch {
            AppGraph.repo.replies(current, root, requestedPage).onSuccess { got ->
                if (request != generation || nextReplyPages.getOrDefault(root, 1) != requestedPage) return@onSuccess
                val base = replyExtra[root] ?: comments.firstOrNull { it.rpid == root }?.replies.orEmpty()
                val loaded = got.appendTo(base)
                replyExtra = replyExtra + (root to loaded.items)
                nextReplyPages = nextReplyPages + (root to if (requestedPage == 1) got.next else loaded.next)
            }.onFailure {
                if (request == generation) QuickActions.showToast(it.message ?: "回复加载失败")
            }
            if (request == generation) expanding = expanding - root
        }
    }
    fun react(target: Comment, like: Boolean) {
        if (!AppGraph.repo.session.value.loggedIn) {
            QuickActions.showToast(if (like) "请先登录后再点赞" else "请先登录后再点踩")
            return
        }
        if (aid <= 0 || target.rpid <= 0 || target.rpid in reacting) return
        val updated = target.toggleReaction(like)
        val turningOn = if (like) updated.liked else updated.disliked
        val current = aid
        reacting = reacting + target.rpid
        replaceEverywhere(updated)
        scope.launch {
            val result = if (like) {
                AppGraph.repo.commentLike(current, target.rpid, turningOn)
            } else {
                AppGraph.repo.commentDislike(current, target.rpid, turningOn)
            }
            reacting = reacting - target.rpid
            result.onFailure {
                if (aid == current) replaceEverywhere(target)
                QuickActions.showToast(it.message ?: "操作失败")
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    Box(modifier) {
        Column(Modifier.fillMaxSize().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large).padding(6.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (visibleTotal != null && visibleTotal > 0) "评论 ${formatCount(visibleTotal.toLong())}" else "评论",
                    Modifier.weight(1f), color = colors.onSurface, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                AliStageIconButton(Icons.Filled.Search, "查找片流评论", {
                    searching = !searching
                    if (!searching) filter = FeedCommentFilter()
                }, selected = searching)
                AliStageIconButton(Icons.Filled.Refresh, "刷新评论", ::reload, enabled = !loading)
                AliStageIconButton(Icons.Filled.Close, "关闭评论", onClose, Modifier.size(48.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AliStageTabs(CommentOrder.entries.map { it.label }, order.ordinal, { index ->
                    val next = CommentOrder.entries[index]
                    if (next != order) {
                        comments = emptyList()
                        nextCursor = null
                        error = null
                        loading = true
                        order = next
                        normal.requestScrollToItem(0)
                        reload()
                    } else scroll.requestScrollToItem(0)
                })
                BiliFilterChip(filter.authorOnly, { filter = filter.copy(authorOnly = !filter.authorOnly) }, { Text("只看 UP") })
                if (searching) BiliFilterChip(filter.pictures, { filter = filter.copy(pictures = !filter.pictures) }, { Text("有图") })
            }
            if (searching) BiliSearchField(filter.query, { filter = filter.copy(query = it) }, null,
                "查找已加载的评论、回复或用户", Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                autoFocus = true, accessibilityLabel = "查找评论或回复")
            if (filter.active) Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("匹配 ${visible.size} 个讨论", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                TextButton({ filter = FeedCommentFilter() }) { Text("清除筛选") }
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))
            val viewport = remember { LayoutBoundsHolder() }
            if (visibleComments.isEmpty() && (loading || error != null || nextCursor == null)) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        loading -> CircularProgressIndicator(Modifier.size(28.dp), color = colors.primary)
                        error != null -> BiliErrorState(error.orEmpty(), { retry++ })
                        else -> Text("还没有评论", color = colors.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().layoutBounds(viewport).smoothWheelScroll(scroll, LocalWheelSpeed.current),
                    state = scroll,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    items(visible, key = { it.rpid }) { comment ->
                        val replies = replyExtra[comment.rpid] ?: comment.replies
                        val shown = deletion.visibleComments(replies)
                        val replyCount = (comment.replyCount - (replies.size - shown.size)).coerceAtLeast(0)
                        val canExpand = if (comment.rpid in nextReplyPages) {
                            nextReplyPages[comment.rpid] != null
                        } else {
                            replyCount > shown.size
                        }
                        key(comment.rpid) {
                            if (comment.rpid != visible.firstOrNull()?.rpid) HorizontalDivider(Modifier.padding(vertical = 8.dp),
                                color = colors.outlineVariant.copy(alpha = .38f))
                            CommentBlock(
                                comment = comment.copy(replyCount = replyCount),
                                replies = shown,
                                rootRpid = comment.rpid,
                                onSpace = onSpace,
                                onLike = { react(it, true) },
                                onDislike = { react(it, false) },
                                onReply = { root, target ->
                                    if (!session.loggedIn) {
                                        QuickActions.showToast("请先登录后再回复")
                                    } else {
                                        replyRoot = root
                                        replyTarget = target
                                        commentFocus.request()
                                    }
                                },
                                onExpand = if (canExpand) ({ expand(comment.rpid) }) else null,
                                onPreviewImage = { urls, index, name -> preview = Triple(urls, index, name) },
                                onOpenDetail = { onCommentDetail(aid, it.rpid) },
                                onOpenLink = { url, id ->
                                    if (id != null) onVideo(VideoItem(bvid = id), 0L) else openExternal(url)
                                },
                                deletion = deletion, compact = true,
                            )
                            if (comment.rpid in expanding) BiliLoadingState(Modifier.fillMaxWidth(), "加载回复中…")
                        }
                    }
                    if (loading || error != null || nextCursor != null) {
                        item(key = "more") {
                            val next = nextCursor
                            if (filter.active && next != null && !loading && error == null) {
                                BiliPaginationFooter(false, null, { more(next) })
                            } else {
                                BiliAutoPaginationFooter(viewport, next, loading, error, ::more, { retry++ })
                            }
                        }
                    }
                }
            }
            if (session.loggedIn) {
                CommentComposer(
                    draft = draft,
                    onDraft = { drafts[draftKey] = it },
                    replyingTo = replyTarget?.name?.ifBlank { "用户" },
                    quote = replyTarget?.message?.ifBlank { "图片" },
                    sending = sending,
                    focus = commentFocus,
                    onCancelReply = {
                        replyTarget = null
                        replyRoot = 0L
                    },
                    onSend = send@{
                        val current = aid
                        val sentDraft = draft
                        if (current <= 0 || sentDraft.isBlank() || sending) return@send
                        val root = replyRoot
                        val parent = replyTarget?.rpid ?: 0L
                        sending = true
                        scope.launch {
                            AppGraph.repo.postComment(current, sentDraft.trim(), root, parent)
                                .onSuccess {
                                    if (drafts[draftKey] == sentDraft) {
                                        drafts[draftKey] = ""
                                        if ((replyTarget?.rpid ?: 0L) == parent) {
                                            replyTarget = null
                                            replyRoot = 0L
                                        }
                                    }
                                    QuickActions.showToast(if (root > 0) "已回复" else "已发送")
                                    requestedCursor = 0
                                    retry++
                                }
                                .onFailure { QuickActions.showToast(it.message ?: "发送失败") }
                            sending = false
                        }
                    },
                )
            }
        }
        preview?.let { (urls, index, name) ->
            urls.getOrNull(index)?.let { url ->
                AvatarPreviewDialog(url, name, { preview = null }, { QuickActions.showToast("图片已保存") }, urls)
            }
        }
    }
}
