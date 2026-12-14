package app.ailiaili.feature.dynamic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.COMMENT_MAX_LENGTH
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.toggleReaction
import app.ailiaili.core.model.updateReaction
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal data class ReplyPagination(
    val nextPage: Int? = 1,
    val loading: Boolean = false,
    val error: String? = null,
)

private data class DiscussionState(
    val mode: Int,
    val comments: List<Comment>,
    val total: Int,
    val next: Int?,
    val replies: Map<Long, List<Comment>>,
    val pagination: Map<Long, ReplyPagination>,
    val collapsed: Set<Long>,
)

class DynamicDetailViewModel(
    private val id: String,
    seed: DynamicEntry?,
    private val repo: BiliRepository = AppGraph.repo,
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
    private var detailRequest: Job? = null
    private var commentRequest: Job? = null
    var refreshingComments by mutableStateOf(false)
        private set
    var hasCommentTotal by mutableStateOf(false)
        private set
    var likingPost by mutableStateOf(false)
        private set
    private var retryCommentReset = false
    val refreshFailed get() = commentError != null && retryCommentReset
    var replyExtra by mutableStateOf<Map<Long, List<Comment>>>(emptyMap())
    internal var replyPagination by mutableStateOf<Map<Long, ReplyPagination>>(emptyMap())
        private set

    internal var searching by mutableStateOf(false)
    internal var filter by mutableStateOf(DiscussionFilter())
    internal var focusedId by mutableStateOf<Long?>(null)
        private set
    private var alternate: DiscussionState? = null
    private val drafts = mutableMapOf<Long, String>()
    var draft by mutableStateOf("")
    var sending by mutableStateOf(false)
    var replyRoot by mutableStateOf(0L)
    var replyTarget by mutableStateOf<Comment?>(null)
    var toast by mutableStateOf<String?>(null)

    init {
        if (seed == null) reload() else loadComments(reset = true)
    }

    fun reload() {
        detailRequest?.cancel()
        loading = true
        error = null
        detailRequest = viewModelScope.launch {
            val result = repo.dynamicDetail(id)
            ensureActive()
            result.onSuccess { fresh ->
                val before = entry?.post
                if (before?.oid != fresh.post?.oid || before?.commentType != fresh.post?.commentType ||
                    before?.commentsClosed != fresh.post?.commentsClosed
                ) {
                    clearThread()
                    drafts.clear()
                    if (replyTarget != null) draft = ""
                    replyRoot = 0L
                    replyTarget = null
                }
                alternate = null
                entry = fresh
                loadComments(reset = true)
            }.onFailure {
                error = it.message ?: "动态加载失败"
                if (entry != null) toast = "刷新失败，已保留当前动态"
            }
            loading = false
        }
    }

    private fun clearThread() {
        commentRequest?.cancel()
        comments = emptyList()
        nextCommentCursor = null
        commentLoading = false
        refreshingComments = false
        commentError = null
        commentTotal = 0
        hasCommentTotal = false
        collapsed = emptySet()
        focusedId = null
        replyExtra = emptyMap()
        replyPagination = emptyMap()
    }

    fun switchSort(mode: Int) {
        if (commentMode == mode) return
        val restore = alternate?.takeIf { it.mode == mode }
        alternate = if (hasCommentTotal && commentError == null && !refreshingComments && reacting.isEmpty()) {
            DiscussionState(
                commentMode, comments, commentTotal, nextCommentCursor, replyExtra,
                replyPagination.mapValues { (_, page) -> page.copy(loading = false) }, collapsed,
            )
        } else null
        clearThread()
        commentMode = mode
        if (restore == null) {
            loadComments(reset = true)
        } else {
            comments = restore.comments
            commentTotal = restore.total
            hasCommentTotal = true
            nextCommentCursor = restore.next
            replyExtra = restore.replies
            replyPagination = restore.pagination
            collapsed = restore.collapsed
        }
    }

    fun loadComments(reset: Boolean) {
        val post = entry?.post?.takeIf { it.canComment } ?: return
        if (commentLoading && !reset) return
        val cursor = if (reset) 0 else nextCommentCursor ?: return
        commentRequest?.cancel()
        refreshingComments = reset
        commentLoading = true
        commentError = null
        val mode = commentMode
        commentRequest = viewModelScope.launch {
            val result = repo.comments(post.oid, cursor, mode, post.commentType)
            ensureActive()
            result
                .onSuccess { got ->
                    val loaded = if (reset) got else got.appendTo(comments)
                    comments = loaded.items
                    nextCommentCursor = loaded.next
                    if (reset || loaded.total > 0) commentTotal = loaded.total
                    hasCommentTotal = true
                    if (reset) {
                        focusedId = null
                        replyExtra = emptyMap()
                        replyPagination = emptyMap()
                    }
                }
                .onFailure {
                    retryCommentReset = reset
                    commentError = it.message ?: "评论加载失败"
                }
            commentLoading = false
            refreshingComments = false
        }
    }

    fun loadNextCommentPage(cursor: Int) {
        if (commentError == null && nextCommentCursor == cursor) loadComments(reset = false)
    }

    fun retryComments() = loadComments(reset = retryCommentReset)

    var collapsed by mutableStateOf(emptySet<Long>())
        private set

    internal fun focusThread(root: Comment) {
        focusedId = root.rpid
        if (root.rpid !in replyPagination && root.replyCount > root.replies.size) {
            loadReplies(root, ReplyPagination())
        }
    }

    internal fun leaveDiscussion() {
        if (focusedId != null) {
            focusedId = null
        } else {
            searching = false
            filter = DiscussionFilter()
        }
    }

    fun expandReplies(root: Comment) {
        collapsed = collapsed - root.rpid
        if (root.rpid !in replyPagination && root.replyCount > root.replies.size) {
            loadReplies(root, ReplyPagination())
        }
    }

    fun collapseReplies(root: Comment) {
        collapsed = collapsed + root.rpid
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
        val post = entry?.post?.takeIf { it.canComment } ?: return
        val requestedPage = pagination.nextPage ?: return
        val request = pagination.copy(loading = true, error = null)
        replyPagination = replyPagination + (root.rpid to request)
        viewModelScope.launch {
            val result = repo.replies(post.oid, root.rpid, requestedPage, post.commentType)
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

    fun selectReply(root: Long = 0L, target: Comment? = null) {
        val from = replyTarget?.rpid ?: 0L
        val to = target?.rpid ?: 0L
        if (from == to) return
        if (draft.isNotBlank()) drafts[from] = draft else drafts.remove(from)
        replyRoot = root
        replyTarget = target
        draft = drafts.remove(to).orEmpty()
    }

    fun react(target: Comment, like: Boolean) {
        val post = entry?.post?.takeIf { it.canComment } ?: return
        if (!repo.session.value.loggedIn) {
            toast = "请先登录"
            return
        }
        if (!reacting.add(target.rpid)) return
        val updated = target.toggleReaction(like)
        val turningOn = if (like) updated.liked else updated.disliked
        alternate = null
        applyReaction(updated)
        viewModelScope.launch {
            val result = if (like) {
                repo.commentLike(post.oid, target.rpid, turningOn, post.commentType)
            } else {
                repo.commentDislike(post.oid, target.rpid, turningOn, post.commentType)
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
        if (!repo.session.value.loggedIn) {
            toast = "点赞需要先登录"
            return
        }
        if (likingPost || loading) return
        likingPost = true
        val next = !post.liked
        entry = current.copy(
            post = post.copy(
                liked = next,
                likeCount = (post.likeCount + if (next) 1 else -1).coerceAtLeast(0),
            ),
        )
        viewModelScope.launch {
            val result = repo.dynamicLike(current.id, next)
            likingPost = false
            result.onFailure {
                entry = entry?.let { e ->
                    e.copy(post = e.post?.copy(liked = post.liked, likeCount = post.likeCount))
                }
                toast = it.message ?: "点赞失败"
            }
        }
    }

    fun send() {
        val post = entry?.post?.takeIf { it.canComment } ?: return
        val sentDraft = draft
        val root = replyRoot
        val parent = replyTarget?.rpid ?: 0L
        if (sentDraft.isBlank() || sending) return
        if (sentDraft.trim().length > COMMENT_MAX_LENGTH) {
            toast = "评论超过 ${COMMENT_MAX_LENGTH} 字，缩短后再发送"
            return
        }
        if (!repo.session.value.loggedIn) {
            toast = "请先登录后再评论"
            return
        }
        sending = true
        viewModelScope.launch {
            repo.postComment(
                post.oid, sentDraft.trim(), root = root, parent = parent, type = post.commentType,
            ).onSuccess {
                if (draft == sentDraft && replyRoot == root && (replyTarget?.rpid ?: 0L) == parent) {
                    draft = ""
                    selectReply()
                } else if (drafts[parent] == sentDraft) {
                    drafts.remove(parent)
                }
                alternate = null
                toast = "已发送"
                val target = comments.firstOrNull { root > 0 && it.rpid == root }
                if (target != null) {
                    collapsed = collapsed - root
                    loadReplies(target, ReplyPagination())
                    commentTotal++
                } else {
                    loadComments(reset = true)
                }
            }.onFailure { toast = it.message ?: "发送失败" }
            sending = false
        }
    }
}
