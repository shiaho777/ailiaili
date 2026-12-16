package app.ailiaili.feature.messages

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.MessageCursor
import app.ailiaili.core.model.MessagePage
import app.ailiaili.core.model.MsgSession
import app.ailiaili.core.model.NoticeKind
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class MessagePager<T>(
    private val scope: CoroutineScope,
    private val key: (T) -> Long,
    private val retainOlder: Boolean = false,
    private val active: () -> Boolean,
    private val load: suspend (MessageCursor?) -> Result<MessagePage<T>>,
) {
    var items by mutableStateOf<List<T>>(emptyList())
        private set
    var next by mutableStateOf<MessageCursor?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var paging by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var pageError by mutableStateOf<String?>(null)
        private set
    private var request: Job? = null

    fun refresh(quiet: Boolean = false, onSuccess: () -> Unit = {}) {
        if (!active() || (quiet && request?.isActive == true)) return
        request?.cancel()
        paging = false
        loading = !quiet || items.isEmpty()
        if (!quiet) error = null
        request = scope.launch {
            val result = load(null)
            if (!isActive || !active()) return@launch
            result.onSuccess { page ->
                val fresh = page.items.distinctBy(key)
                val overlap = fresh.mapTo(hashSetOf(), key)
                val keep = retainOlder && page.next != null && items.any { key(it) in overlap }
                if (keep) {
                    val tail = items.dropWhile { key(it) !in overlap }.filterNot { key(it) in overlap }
                    items = fresh + tail
                } else {
                    items = fresh
                    next = page.next
                    pageError = null
                }
                error = null
                onSuccess()
            }.onFailure { error = it.message ?: "刷新失败" }
            loading = false
        }
    }

    fun more() {
        val cursor = next ?: return
        if (!active() || request?.isActive == true) return
        paging = true
        pageError = null
        request = scope.launch {
            val result = load(cursor)
            if (!isActive || !active()) return@launch
            result.onSuccess { page ->
                items = (items + page.items).distinctBy(key)
                next = page.next?.takeUnless { it == cursor }
            }.onFailure { pageError = it.message ?: "加载失败" }
            paging = false
        }
    }
}

internal enum class InboxFilter(val label: String) { All("全部"), Unread("未读"), Drafts("草稿") }

internal fun List<MsgSession>.matching(filter: InboxFilter, query: String, drafts: Map<Long, String>): List<MsgSession> {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return filter { session ->
        val draft = drafts[session.talkerId].orEmpty()
        val include = when (filter) {
            InboxFilter.All -> true
            InboxFilter.Unread -> session.unread > 0
            InboxFilter.Drafts -> draft.isNotBlank()
        }
        include && words.all { term ->
            val id = term.uppercase().removePrefix("UID").trimStart(':', '：').ifEmpty { term }
            session.name.contains(term, true) || session.talkerId.toString().contains(id) ||
                session.preview.contains(term, true) || session.sharedVideo?.bvid?.contains(term, true) == true || draft.contains(term, true)
        }
    }
}

internal fun String.messageLink(): UrlHit? = runCatching { UrlParser.parse(this) }.getOrNull()?.takeUnless { it is UrlHit.Keyword }

internal val UrlHit.actionLabel get() = when (this) {
    is UrlHit.Video -> "播放视频"
    is UrlHit.Post -> "查看动态"
    is UrlHit.Space -> "查看空间"
    is UrlHit.Live -> "进入直播间"
    else -> "打开分享"
}

class InboxViewModel(private val repo: BiliRepository = AppGraph.repo) : ViewModel() {
    internal val session = repo.session
    private val account = session.value.accountKey
    private fun active() = repo.session.value.let { it.loggedIn && it.accountKey == account }
    internal val inbox = MessagePager(viewModelScope, MsgSession::talkerId, true, ::active, repo::messages)
    internal val notices = NoticeKind.entries.associateWith { kind ->
        MessagePager(viewModelScope, { it.id }, active = ::active) { repo.notices(kind, it) }
    }
    private val contacts = mutableStateMapOf<Long, MsgSession>()
    internal val conversations get() = if (contacts.isEmpty()) inbox.items else (inbox.items + contacts.values).distinctBy { it.talkerId }

    internal suspend fun lookup(query: String): Result<MsgSession> {
        val id = recipientId(query) ?: return Result.failure(IllegalArgumentException("请输入有效的 UID 或个人空间链接"))
        if (!active() || id.toString() == session.value.dedeUserId) return Result.failure(IllegalArgumentException("请选择其他用户"))
        conversations.find { it.talkerId == id && it.name.isNotBlank() }?.let { return Result.success(it) }
        return repo.space(id).mapCatching {
            check(active() && it.mid == id && it.name.isNotBlank()) { "未找到该用户，请检查 UID" }
            MsgSession(id, it.name, it.face, "新会话", 0, "")
        }
    }

    internal fun rememberContact(contact: MsgSession) {
        if (active() && inbox.items.none { it.talkerId == contact.talkerId }) contacts[contact.talkerId] = contact
    }

    internal val outbox = MessageOutbox(repo, viewModelScope)
    internal val drafts = mutableStateMapOf<Long, String>()
    internal fun updateDraft(id: Long, text: String) {
        if (text.isBlank()) drafts.remove(id) else {
            drafts[id] = text
            inbox.items.find { it.talkerId == id }?.let { contacts[id] = it }
        }
    }
}
