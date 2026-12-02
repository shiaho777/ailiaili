package app.ailiaili.feature.dynamic

import app.ailiaili.core.designsystem.CommentActions
import app.ailiaili.core.designsystem.CommentComposer
import app.ailiaili.core.designsystem.rememberCommentComposerFocus
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.rememberCoroutineScope
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.BiliAutoPaginationFooter
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.LocalAliReducedMotion
import app.ailiaili.core.designsystem.QuickActions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.openUrl
import app.ailiaili.core.designsystem.AvatarPreviewDialog
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.BiliSectionTitle
import app.ailiaili.core.designsystem.CommentDeletion
import app.ailiaili.core.designsystem.LinkifiedText
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.accountViewModel
import app.ailiaili.core.designsystem.rememberCommentDeletion
import app.ailiaili.core.designsystem.visibleComments
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.toggleReaction
import app.ailiaili.core.model.updateReaction
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import coil3.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal data class ReplyPagination(
    val nextPage: Int? = 1,
    val loading: Boolean = false,
    val error: String? = null,
)

class DynamicDetailViewModel(
    private val id: String,
    seed: DynamicEntry?,
) : ViewModel() {
    var entry by mutableStateOf(seed)
    var loading by mutableStateOf(seed == null)
    var error by mutableStateOf<String?>(null)

    var comments by mutableStateOf<List<Comment>>(emptyList())
    var commentTotal by mutableIntStateOf(0)
    var commentMode by mutableIntStateOf(3)
    var commentLoading by mutableStateOf(false)
    var commentError by mutableStateOf<String?>(null)
    var nextCommentCursor by mutableStateOf<Int?>(null)
        private set
    private var commentRequest: Job? = null
    private var retryCommentReset = false
    var replyExtra by mutableStateOf<Map<Long, List<Comment>>>(emptyMap())
    internal var replyPagination by mutableStateOf<Map<Long, ReplyPagination>>(emptyMap())
        private set

    var draft by mutableStateOf("")
    var sending by mutableStateOf(false)
    var replyRoot by mutableStateOf(0L)
    var replyTarget by mutableStateOf<Comment?>(null)
    var toast by mutableStateOf<String?>(null)

    init {
        if (seed == null) reload() else loadComments(reset = true)
    }

    fun reload() {
        loading = true
        error = null
        viewModelScope.launch {
            AppGraph.repo.dynamicDetail(id)
                .onSuccess { entry = it; loadComments(reset = true) }
                .onFailure { error = it.message }
            loading = false
        }
    }

    fun switchSort(mode: Int) {
        if (commentMode == mode) return
        commentMode = mode
        loadComments(reset = true)
    }

    fun loadComments(reset: Boolean) {
        val post = entry?.post ?: return
        if (post.oid <= 0) return
        if (commentLoading && !reset) return
        val cursor = if (reset) 0 else nextCommentCursor ?: return
        commentRequest?.cancel()
        commentLoading = true
        commentError = null
        val mode = commentMode
        commentRequest = viewModelScope.launch {
            val result = AppGraph.repo.comments(post.oid, cursor, mode, post.commentType)
            ensureActive()
            result
                .onSuccess { got ->
                    val loaded = if (reset) got else got.appendTo(comments)
                    comments = loaded.items
                    nextCommentCursor = loaded.next
                    commentTotal = loaded.total
                    if (reset) {
                        replyExtra = emptyMap()
                        replyPagination = emptyMap()
                    }
                }
                .onFailure {
                    retryCommentReset = reset
                    commentError = it.message ?: "评论加载失败"
                }
            commentLoading = false
        }
    }

    fun loadNextCommentPage(cursor: Int) {
        if (commentError == null && nextCommentCursor == cursor) loadComments(reset = false)
    }

    fun retryComments() = loadComments(reset = retryCommentReset)

    fun expandReplies(root: Comment) {
        if (root.rpid !in replyPagination) loadReplies(root, ReplyPagination())
    }

    fun loadNextReplyPage(root: Comment, page: Int) {
        val pagination = replyPagination[root.rpid] ?: return
        if (pagination.error == null && pagination.nextPage == page) loadReplies(root, pagination)
    }

    fun retryReplies(root: Comment) {
        val pagination = replyPagination[root.rpid] ?: return
        if (pagination.error != null) loadReplies(root, pagination)
    }

    private fun loadReplies(root: Comment, pagination: ReplyPagination) {
        if (pagination.loading) return
        val post = entry?.post ?: return
        val requestedPage = pagination.nextPage ?: return
        val request = pagination.copy(loading = true, error = null)
        replyPagination = replyPagination + (root.rpid to request)
        viewModelScope.launch {
            val result = AppGraph.repo.replies(post.oid, root.rpid, requestedPage, post.commentType)
            if (replyPagination[root.rpid] !== request) return@launch
            result.onSuccess { got ->
                val base = replyExtra[root.rpid] ?: root.replies
                val loaded = got.appendTo(base)
                replyExtra = replyExtra + (root.rpid to loaded.items)
                val followingPage = if (requestedPage == 1) got.next else loaded.next
                replyPagination = replyPagination + (root.rpid to ReplyPagination(nextPage = followingPage))
            }.onFailure {
                replyPagination = replyPagination + (root.rpid to pagination.copy(error = it.message ?: "回复加载失败"))
            }
        }
    }

    private val reacting = mutableSetOf<Long>()

    private fun applyReaction(source: Comment) {
        comments = comments.updateReaction(source)
        replyExtra = replyExtra.mapValues { (_, items) -> items.updateReaction(source) }
    }

    fun react(target: Comment, like: Boolean) {
        val post = entry?.post ?: return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "请先登录"
            return
        }
        if (!reacting.add(target.rpid)) return
        val updated = target.toggleReaction(like)
        val turningOn = if (like) updated.liked else updated.disliked
        applyReaction(updated)
        viewModelScope.launch {
            val result = if (like) {
                AppGraph.repo.commentLike(post.oid, target.rpid, turningOn, post.commentType)
            } else {
                AppGraph.repo.commentDislike(post.oid, target.rpid, turningOn, post.commentType)
            }
            result.onFailure {
                applyReaction(target)
                toast = it.message ?: "操作失败"
            }
            reacting.remove(target.rpid)
        }
    }

    fun togglePostLike() {
        val current = entry ?: return
        val post = current.post ?: return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "点赞需要先登录"
            return
        }
        val next = !post.liked
        entry = current.copy(
            post = post.copy(
                liked = next,
                likeCount = (post.likeCount + if (next) 1 else -1).coerceAtLeast(0),
            ),
        )
        viewModelScope.launch {
            AppGraph.repo.dynamicLike(post.id, next).onFailure {
                entry = entry?.let { e ->
                    e.copy(post = e.post?.copy(liked = post.liked, likeCount = post.likeCount))
                }
                toast = it.message ?: "点赞失败"
            }
        }
    }

    fun send() {
        val post = entry?.post ?: return
        val sentDraft = draft
        val root = replyRoot
        val parent = replyTarget?.rpid ?: 0L
        if (sentDraft.isBlank() || sending) return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "请先登录后再评论"
            return
        }
        sending = true
        viewModelScope.launch {
            AppGraph.repo.postComment(
                post.oid, sentDraft.trim(), root = root, parent = parent, type = post.commentType,
            ).onSuccess {
                if (draft == sentDraft && replyRoot == root && (replyTarget?.rpid ?: 0L) == parent) {
                    draft = ""
                    replyRoot = 0
                    replyTarget = null
                }
                toast = "已发送"
                loadComments(reset = true)
            }.onFailure { toast = it.message ?: "发送失败" }
            sending = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicDetailRoute(
    id: String,
    seed: DynamicEntry?,
    onBack: () -> Unit,
    onAuthor: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    vm: DynamicDetailViewModel = accountViewModel(key = "dyn-$id") { DynamicDetailViewModel(id, seed) },
) {
    val haptic = LocalHapticFeedback.current
    RegisterPageRefresh(vm::reload)
    val currentPost = vm.entry?.post
    val deletion = rememberCommentDeletion(currentPost?.oid ?: 0L, currentPost?.commentType ?: 0)
    val deletedIds = deletion?.deletedIds.orEmpty()
    LaunchedEffect(deletedIds) {
        if (vm.replyRoot in deletedIds || vm.replyTarget?.rpid in deletedIds) {
            vm.replyRoot = 0L
            vm.replyTarget = null
        }
    }
    val visibleComments = deletion.visibleComments(vm.comments)
    val visibleTotal = (vm.commentTotal - (vm.comments.size - visibleComments.size)).coerceAtLeast(0)
    var preview by remember { mutableStateOf<Triple<List<String>, Int, String>?>(null) }
    LaunchedEffect(vm.toast) {
        val message = vm.toast ?: return@LaunchedEffect
        QuickActions.showToast(message)
        if (vm.toast == message) vm.toast = null
    }
    preview?.let { (urls, index, name) ->
        AvatarPreviewDialog(
            url = urls.getOrElse(index) { urls.first() },
            name = name,
            onDismiss = { preview = null },
            onSaved = { vm.toast = it },
            urls = urls,
        )
    }
    Scaffold(topBar = {
        AliStagePageHeader("动态详情", onBack = onBack) {
            AliStageIconButton(Icons.Filled.Refresh, "刷新动态", vm::reload, enabled = !vm.loading)
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding).imePadding(), maxWidth = 820.dp) {
            val commentFocus = rememberCommentComposerFocus()
            LoadBox(
                modifier = Modifier.weight(1f),
                loading = vm.loading,
                error = vm.error,
                empty = vm.entry == null,
                emptyText = "动态不存在",
                onRetry = vm::reload,
            ) {
                val entry = vm.entry ?: return@LoadBox
                val post = entry.post
                val canComment = post != null && post.oid > 0
                val showPost = entry.video == null || post != null || entry.desc.isNotBlank()
                val listState = rememberLazyListState()
                val viewport = remember { LayoutBoundsHolder() }
                val uiScope = rememberCoroutineScope()
                val reducedMotion = LocalAliReducedMotion.current
                val commentsIndex = if (entry.video == null) 1 else 2
                fun showComments() {
                    uiScope.launch {
                        if (reducedMotion) listState.scrollToItem(commentsIndex)
                        else listState.animateScrollToItem(commentsIndex)
                    }
                }
                val openLink: (String, String?) -> Unit = { url, bvid ->
                    if (bvid != null) onVideo(VideoItem(bvid = bvid)) else openUrl(url)
                }
                LazyColumn(
                    Modifier.fillMaxSize().layoutBounds(viewport)
                        .smoothWheelScroll(listState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showPost) {
                        item(key = "post") {
                            AliStagePanel(Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.clip(MaterialTheme.shapes.medium)
                                            .clickable(enabled = entry.authorMid > 0) { onAuthor(entry.authorMid) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (entry.authorFace.isBlank()) {
                                                Icon(Icons.Filled.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            } else {
                                                AsyncImage(
                                                    model = app.ailiaili.core.model.cdnThumb(entry.authorFace, 96),
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            }
                                        }
                                        Column {
                                            Text(entry.authorName, style = MaterialTheme.typography.titleMedium)
                                            if (entry.pubTs > 0) {
                                                Text(
                                                    formatRelativeTime(entry.pubTs),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    if (post != null && post.title.isNotBlank()) {
                                        Text(post.title, style = MaterialTheme.typography.titleLarge)
                                    }
                                    if (entry.desc.isNotBlank()) {
                                        LinkifiedText(entry.desc, onOpenLink = openLink, fontSize = 15.sp, lineHeight = 23.sp)
                                    }
                                    if (post != null) {
                                        if (post.text.isNotBlank() && post.text != entry.desc) {
                                            LinkifiedText(post.text, onOpenLink = openLink, fontSize = 15.sp, lineHeight = 23.sp)
                                        }
                                        if (post.pics.isNotEmpty()) {
                                            PostPicGrid(post.pics, onPreview = { index ->
                                                preview = Triple(post.pics, index, entry.authorName)
                                            })
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            BiliFilterChip(
                                                selected = post.liked,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    vm.togglePostLike()
                                                },
                                                leadingIcon = { Icon(Icons.Filled.ThumbUp, null, Modifier.size(15.dp)) },
                                                label = { Text("点赞 ${formatCount(post.likeCount)}".trim()) },
                                            )
                                            if (canComment) {
                                                BiliFilterChip(
                                                    selected = false,
                                                    onClick = ::showComments,
                                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Comment, null, Modifier.size(15.dp)) },
                                                    label = { Text("评论 ${formatCount(post.commentCount)}".trim()) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    entry.video?.let {
                        item(key = "video") {
                            DynamicEntryCard(
                                entry = entry.copy(desc = "", post = null),
                                onVideo = onVideo,
                                onAuthor = { onAuthor(it.ownerMid) },
                                onPost = {},
                                showAuthor = !showPost,
                            )
                        }
                    }
                    if (canComment) {
                        stickyHeader(key = "comment-head") {
                            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
                                BiliSectionTitle(if (visibleTotal > 0) "评论 ${formatCount(visibleTotal.toLong())}" else "评论")
                                AliStageTabs(
                                    labels = listOf("热门", "最新"),
                                    selected = if (vm.commentMode == 3) 0 else 1,
                                    onSelect = { vm.switchSort(if (it == 0) 3 else 2) },
                                    modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth(),
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                        items(visibleComments, key = { it.rpid }) { c ->
                            val replies = vm.replyExtra[c.rpid] ?: c.replies
                            val visibleReplies = deletion.visibleComments(replies)
                            val replyPagination = vm.replyPagination[c.rpid]
                            AliStagePanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                                PostCommentBlock(
                                    comment = c,
                                    replies = visibleReplies,
                                    canExpand = replyPagination == null && c.replyCount > replies.size,
                                    onExpand = { vm.expandReplies(c) },
                                    replyFooter = replyPagination?.takeIf { it.nextPage != null }?.let { pagination ->
                                        {
                                            BiliAutoPaginationFooter(
                                                viewport = viewport,
                                                nextPage = pagination.nextPage,
                                                loading = pagination.loading,
                                                error = pagination.error,
                                                onLoadMore = { page -> vm.loadNextReplyPage(c, page) },
                                                onRetry = { vm.retryReplies(c) },
                                            )
                                        }
                                    },
                                    onLike = { vm.react(it, like = true) },
                                    onDislike = { vm.react(it, like = false) },
                                    onReply = { target ->
                                        vm.replyRoot = c.rpid
                                        vm.replyTarget = target
                                        commentFocus.request()
                                    },
                                    onAuthor = onAuthor,
                                    onVideo = onVideo,
                                    onPreview = { urls, index -> preview = Triple(urls, index, c.name) },
                                    deletion = deletion,
                                )
                            }
                        }
                        when {
                            vm.commentLoading || vm.nextCommentCursor != null || vm.commentError != null -> item(key = "more") {
                                BiliAutoPaginationFooter(
                                    viewport = viewport,
                                    nextPage = vm.nextCommentCursor,
                                    loading = vm.commentLoading,
                                    error = vm.commentError,
                                    onLoadMore = vm::loadNextCommentPage,
                                    onRetry = vm::retryComments,
                                )
                            }
                            visibleComments.isEmpty() -> item(key = "empty") {
                                BiliEmptyState("暂无评论", icon = Icons.AutoMirrored.Filled.Comment)
                            }
                        }
                    }
                    item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
                }
            }
            if ((currentPost?.oid ?: 0L) > 0) CommentComposer(
                draft = vm.draft,
                onDraft = { vm.draft = it },
                replyingTo = vm.replyTarget?.name?.ifBlank { "用户" },
                sending = vm.sending,
                focus = commentFocus,
                onCancelReply = {
                    vm.replyTarget = null
                    vm.replyRoot = 0L
                },
                onSend = vm::send,
            )
        }
    }
}

@Composable
private fun PostCommentBlock(
    comment: Comment,
    replies: List<Comment>,
    canExpand: Boolean,
    onExpand: () -> Unit,
    replyFooter: (@Composable () -> Unit)?,
    onLike: (Comment) -> Unit,
    onDislike: (Comment) -> Unit,
    onReply: (Comment) -> Unit,
    onAuthor: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    onPreview: (List<String>, Int) -> Unit,
    deletion: CommentDeletion?,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CommentLine(comment, onAuthor, onVideo, onPreview, compact = false, deletion = deletion)
        CommentActions(comment, { onLike(comment) }, { onDislike(comment) }, { onReply(comment) })
        if (replies.isNotEmpty() || canExpand || replyFooter != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                replies.forEachIndexed { index, reply ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    CommentLine(reply, onAuthor, onVideo, onPreview, compact = true, deletion = deletion)
                    CommentActions(reply, { onLike(reply) }, { onDislike(reply) }, { onReply(reply) })
                }
                if (canExpand) {
                    TextButton(onClick = onExpand) { Text("展开回复", fontSize = 12.sp) }
                }
                replyFooter?.invoke()
            }
        }
    }
}

@Composable
private fun CommentLine(
    comment: Comment,
    onAuthor: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    onPreview: (List<String>, Int) -> Unit,
    compact: Boolean,
    deletion: CommentDeletion?,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (comment.face.isNotBlank()) {
            AsyncImage(
                model = app.ailiaili.core.model.cdnThumb(comment.face, 72),
                contentDescription = comment.name,
                modifier = Modifier
                    .size(if (compact) 22.dp else 30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = comment.mid > 0) { onAuthor(comment.mid) },
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    comment.name,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(enabled = comment.mid > 0) { onAuthor(comment.mid) },
                )
                if (comment.timeText.isNotBlank()) {
                    Text(comment.timeText, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (comment.message.isNotBlank()) {
                LinkifiedText(
                    text = comment.message,
                    onOpenLink = { url, bvid ->
                        if (bvid != null) onVideo(VideoItem(bvid = bvid)) else openUrl(url)
                    },
                    fontSize = if (compact) 13.sp else 14.sp,
                    lineHeight = if (compact) 19.sp else 21.sp,
                )
            }
            if (comment.pictures.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val urls = comment.pictures.map { it.url }
                    urls.forEachIndexed { index, url ->
                        AsyncImage(
                            model = app.ailiaili.core.model.cdnThumb(url, 180),
                            contentDescription = "查看评论图片 ${index + 1}，共 ${urls.size} 张",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onPreview(urls, index) },
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }
        deletion?.Button(comment)
    }
}
