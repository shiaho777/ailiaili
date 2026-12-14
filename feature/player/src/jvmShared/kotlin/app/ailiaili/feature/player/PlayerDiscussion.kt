package app.ailiaili.feature.player

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.CommentPage
import app.ailiaili.core.model.scanTextLinks
import app.ailiaili.core.model.updateReaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val momentPattern = Regex("""(?<![\d:：])(?:\d{1,2}[:：])?\d{1,3}[:：][0-5]\d(?![\d:：])""")

internal fun commentMoments(text: String, duration: Long): List<Long> {
    if (duration <= 0 || ':' !in text && '：' !in text) return emptyList()
    val links = scanTextLinks(text)
    return momentPattern.findAll(text).filterNot { match ->
        links.any { match.range.first < it.end && match.range.last >= it.start }
    }.mapNotNull { jumpTarget(it.value, 0L, duration) }.distinct().toList()
}

internal data class CommentFilter(
    val query: String = "",
    val up: Boolean = false,
    val images: Boolean = false,
    val moments: Boolean = false,
) {
    val active get() = up || images || moments || query.isNotBlank()
    private val words = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)

    fun matches(comment: Comment, owner: Long, duration: Long): Boolean =
        (!up || comment.up || owner > 0 && comment.mid == owner) &&
            (!images || comment.pictures.isNotEmpty()) &&
            words.all { comment.name.contains(it, true) || comment.message.contains(it, true) } &&
            (!moments || commentMoments(comment.message, duration).isNotEmpty())
}

internal class CommentStream(
    private val scope: CoroutineScope,
    private val first: Int,
    initial: List<Comment> = emptyList(),
    private val fetch: suspend (Int) -> Result<CommentPage>,
) {
    var items by mutableStateOf(initial)
        private set
    var total by mutableIntStateOf(0)
        private set
    var next by mutableStateOf<Int?>(first)
        private set
    var busy by mutableStateOf(false)
        private set
    var failure by mutableStateOf<String?>(null)
        private set
    private var failedPage = first
    val refreshFailure get() = failure?.takeIf { failedPage == first && items.isNotEmpty() }
    val initializing get() = items.isEmpty() && failure == null && next == first
    private var generation = 0
    val position = LazyListState()
    val filteredPosition = LazyListState()

    fun start() {
        if (generation == 0) load(first)
    }

    fun more(page: Int) {
        if (next == page && failure == null && !busy) load(page)
    }

    fun retry() {
        if (failure != null && !busy) load(failedPage)
    }

    fun refresh() = load(first)

    fun update(comment: Comment) {
        items = items.updateReaction(comment)
    }

    private fun load(page: Int) {
        val request = ++generation
        busy = true
        failure = null
        scope.launch {
            val result = fetch(page)
            if (!isActive || request != generation) return@launch
            busy = false
            result.onSuccess { response ->
                val data = if (page == first) response else response.appendTo(items)
                items = data.items
                next = data.next?.takeUnless { it == page }
                if (data.total > 0 || page == first) total = data.total
            }.onFailure {
                failedPage = page
                val message = it.message ?: "加载失败"
                val wait = listOf("风控", "-412", "频繁").any(message::contains)
                failure = if (wait) "$message（30 秒后自动重试）" else message
                if (wait) {
                    delay(30_000)
                    if (generation == request) retry()
                }
            }
        }
    }
}

internal data class DiscussionRow(val comment: Comment, val root: Comment, val preview: Comment? = null)

internal class PlayerDiscussion(
    private val scope: CoroutineScope,
    comments: suspend (Int, Int) -> Result<CommentPage>,
    private val replies: suspend (Long, Int) -> Result<CommentPage>,
) {
    private val feeds = listOf(3, 2).map { mode -> CommentStream(scope, 0) { comments(mode, it) } }
    private val threads = mutableStateMapOf<Long, CommentStream>()
    var sort by mutableIntStateOf(0)
    val feed get() = feeds[sort]
    var threadId by mutableStateOf<Long?>(null)
        private set
    val root get() = threadId?.let { id -> feed.items.firstOrNull { it.rpid == id } }
    val stream get() = root?.let { threads[it.rpid] } ?: feed
    var filter by mutableStateOf(CommentFilter())
        private set
    var searching by mutableStateOf(false)
    var target by mutableStateOf<Comment?>(null)
        private set
    var replyRoot by mutableLongStateOf(0L)
        private set
    private val drafts = mutableStateMapOf<Long, String>()
    val recipient get() = target ?: root
    val draftKey get() = recipient?.rpid ?: 0L
    var draft: String
        get() = drafts[draftKey].orEmpty()
        set(value) {
            if (value.isEmpty()) drafts.remove(draftKey) else drafts[draftKey] = value
        }
    var sending by mutableStateOf(false)
    val reacting = mutableSetOf<Long>()

    fun select(rootId: Long = 0, comment: Comment? = null) {
        replyRoot = rootId
        target = comment
    }

    fun sent(key: Long, text: String, rootId: Long) {
        if (drafts[key] == text) {
            drafts.remove(key)
            if (draftKey == key) select()
        }
        if (rootId > 0) {
            feed.items.firstOrNull { it.rpid == rootId }?.let { thread(it).refresh() }
                ?: threads[rootId]?.refresh()
        } else {
            feed.refresh()
        }
    }

    fun open(comment: Comment) {
        select()
        threadId = comment.rpid
        thread(comment).start()
    }

    private fun thread(comment: Comment) = threads.getOrPut(comment.rpid) {
        CommentStream(scope, 1, comment.replies) { replies(comment.rpid, it) }
    }

    fun back(): Boolean {
        when {
            threadId != null -> {
                threadId = null
                select()
            }
            searching -> {
                searching = false
                changeFilter(CommentFilter())
            }
            else -> return false
        }
        return true
    }

    fun changeFilter(next: CommentFilter) {
        if (filter != next) {
            filter = next
            feeds.forEach { it.filteredPosition.requestScrollToItem(0) }
        }
    }

    fun react(comment: Comment) {
        feeds.forEach { it.update(comment) }
        threads.values.forEach { it.update(comment) }
    }

    fun rows(deleted: Set<Long>, owner: Long, duration: Long): List<DiscussionRow> = buildList {
        val current = root
        if (current != null) {
            if (current.rpid !in deleted) {
                add(DiscussionRow(current, current))
                for (reply in stream.items) if (reply.rpid !in deleted) add(DiscussionRow(reply, current))
            }
            return@buildList
        }
        for (item in feed.items) {
            if (item.rpid in deleted) continue
            val thread = threads[item.rpid]
            val loaded = thread?.items ?: item.replies
            val visible = loaded.filterNot { it.rpid in deleted }
            val count = maxOf(thread?.total ?: 0, item.replyCount, loaded.size) - (loaded.size - visible.size)
            val parent = item.copy(replyCount = count)
            if (filter.matches(item, owner, duration)) {
                val preview = if (filter.active) null else visible.firstOrNull { it.up } ?: visible.firstOrNull()
                add(DiscussionRow(parent, parent, preview))
            }
            if (filter.active) {
                for (reply in visible) {
                    if (filter.matches(reply, owner, duration)) add(DiscussionRow(reply, parent))
                }
            }
        }
    }
}
