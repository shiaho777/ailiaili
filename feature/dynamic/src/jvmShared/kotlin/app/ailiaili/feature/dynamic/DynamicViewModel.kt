package app.ailiaili.feature.dynamic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.DynamicSeenStore
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.DynamicFeed
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal enum class FeedTab(val label: String) {
    All("综合"), Video("视频"), Post("图文"), Live("直播")
}

internal val DynamicEntry.readKey: String
    get() = if (!forwarded && !video?.bvid.isNullOrBlank()) "video/${video?.bvid}" else id

internal fun List<DynamicEntry>.matching(
    tab: FeedTab,
    query: String,
    unread: Boolean,
    original: Boolean,
    read: Set<String>,
    stars: Set<Long>?,
): List<DynamicEntry> {
    val result = filter {
        (stars == null || it.authorMid in stars) &&
            (!original || !it.forwarded) &&
            (!unread || it.readKey !in read) &&
            (tab != FeedTab.Video || it.isVideo) && (tab != FeedTab.Post || !it.isVideo) &&
            (query.isBlank() || it.matchesSearch(query))
    }
    return if (tab == FeedTab.Video) result.distinctBy { it.video?.bvid } else result
}

internal class FeedPage(val author: FollowUser? = null, val archive: Boolean = false) {
    var entries by mutableStateOf(emptyList<DynamicEntry>())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var cursor by mutableStateOf<String?>(null)
    var initialized = false
    var reset = false
    var ticket = 0
    var revision by mutableIntStateOf(0)

    fun replace(page: DynamicFeed, append: Boolean) {
        val previous = if (append) cursor else null
        entries = (if (append) entries + page.entries else page.entries).distinctBy { it.id }
        cursor = page.nextOffset?.takeIf { page.hasMore && it.isNotBlank() && it != previous }
        initialized = true
        error = null
        if (!append) revision++
    }
}

class DynamicViewModel(
    private val repo: BiliRepository = AppGraph.repo,
    private val seenStore: DynamicSeenStore = AppGraph.dynamicSeen,
) : ViewModel() {
    private val account = repo.session.value.accountKey
    private var uid = account?.toLongOrNull() ?: 0L
    private fun active() = account != null && repo.session.value.accountKey == account

    internal val home = FeedPage()
    private val creators = linkedMapOf<Long, Pair<FeedPage, FeedPage>>()
    private var current by mutableStateOf<Pair<FeedPage, FeedPage>?>(null)
    val selected get() = current?.first?.author
    internal var tab by mutableStateOf(FeedTab.All)
        private set
    internal var starredOnly by mutableStateOf(false)
        private set
    internal val page get() = current?.let { if (tab == FeedTab.Video) it.second else it.first } ?: home
    val entries get() = page.entries
    val feedError get() = page.error
    val feedHasMore get() = page.cursor != null
    var users by mutableStateOf(emptyList<FollowUser>())
        private set
    var usersHasMore by mutableStateOf(false)
        private set
    var usersLoading by mutableStateOf(false)
        private set
    var usersError by mutableStateOf<String?>(null)
        private set
    private var usersPage = 0
    private var userTicket = 0
    private var retryPage = 1
    var liveNow by mutableStateOf(emptyList<VideoItem>())
        private set
    var liveLoading by mutableStateOf(false)
        private set
    var liveError by mutableStateOf<String?>(null)
        private set
    var read by mutableStateOf(seenStore.readKeys(uid))
        private set
    var stars by mutableStateOf(seenStore.stars(uid))
        private set
    var pending by mutableStateOf<DynamicFeed?>(null)
        private set
    private var checking = false

    fun onEnter() {
        if (!active()) return
        if (!home.initialized && !home.loading) request(home, true)
        else checkUpdates()
        if (usersPage == 0 && !usersLoading) fetchUsers(1)
        refreshLive()
    }

    fun refresh() {
        if (!active()) return
        refreshLive()
        fetchUsers(1)
        if (tab != FeedTab.Live) request(page, true)
        if (page !== home || tab == FeedTab.Live) checkUpdates()
    }

    fun checkUpdates() {
        if (!active() || checking || !home.initialized || home.loading) return
        val version = home.revision
        checking = true
        viewModelScope.launch {
            val head = repo.dynamicFeed(null).getOrNull()
            checking = false
            if (!active() || head == null || version != home.revision || (home.loading && home.reset)) return@launch
            val ids = home.entries.mapTo(hashSetOf()) { it.id }
            pending = head.takeIf { it.entries.any { entry -> entry.id !in ids } }
        }
    }

    fun acceptUpdates() {
        val head = pending ?: return
        if (!active()) return
        home.ticket++
        home.loading = false
        val ids = head.entries.mapTo(hashSetOf()) { it.id }
        if (home.entries.any { it.id in ids }) {
            home.replace(DynamicFeed(head.entries + home.entries, home.cursor, home.cursor != null), false)
        } else {
            home.replace(head, false)
        }
        pending = null
    }

    fun refreshLive() {
        if (!active() || liveLoading) return
        liveLoading = true
        liveError = null
        viewModelScope.launch {
            val result = repo.followingLive()
            liveLoading = false
            if (!active()) return@launch
            result.onSuccess { liveNow = it }.onFailure { liveError = it.message ?: "直播加载失败" }
        }
    }

    fun loadMoreUsers() {
        if (!usersLoading && (usersHasMore || usersError != null)) {
            fetchUsers(if (usersError != null) retryPage else usersPage + 1)
        }
    }

    private fun fetchUsers(index: Int) {
        if (!active()) return
        val version = ++userTicket
        usersLoading = true
        usersError = null
        retryPage = index
        viewModelScope.launch {
            if (uid == 0L) {
                val mid = repo.userState().getOrNull()?.mid
                if (!active() || version != userTicket) return@launch
                if (mid == null || mid <= 0L) {
                    usersLoading = false
                    usersError = "无法获取关注列表"
                    return@launch
                }
                uid = mid
                read = seenStore.readKeys(mid)
                stars = seenStore.stars(mid)
            }
            val result = repo.followings(uid, index)
            if (version != userTicket) return@launch
            usersLoading = false
            if (!active()) return@launch
            result.onSuccess {
                val before = if (index == 1) emptyList() else users
                users = (before + it.items).distinctBy(FollowUser::mid)
                usersPage = index
                usersHasMore = it.hasMore && users.size > before.size
            }.onFailure { usersError = it.message ?: "关注列表加载失败" }
        }
    }

    internal fun switchTab(value: FeedTab) {
        tab = value
        ensurePage()
    }

    fun select(author: FollowUser? = null, starred: Boolean = false) {
        starredOnly = author == null && starred
        current = author?.let {
            val cached = creators.remove(it.mid) ?: (FeedPage(it) to FeedPage(it, archive = true))
            creators[it.mid] = cached
            if (creators.size > 6) creators.remove(creators.keys.first())
            cached
        }
        ensurePage()
    }

    private fun ensurePage() {
        if (tab != FeedTab.Live && !page.initialized && !page.loading) request(page, true)
    }

    fun loadMore() {
        if (!page.loading && (page.cursor != null || page.error != null)) {
            request(page, page.error != null && page.reset)
        }
    }

    private fun request(target: FeedPage, reset: Boolean) {
        if (!active()) return
        val version = ++target.ticket
        val offset = if (reset) null else target.cursor
        target.loading = true
        target.error = null
        target.reset = reset
        viewModelScope.launch {
            val author = target.author
            val result = when {
                author == null -> repo.dynamicFeed(offset)
                !target.archive -> repo.creatorFeed(author.mid, offset)
                else -> {
                    val number = offset?.toIntOrNull() ?: 1
                    repo.spaceVideos(author.mid, number).map { videos ->
                        val rows = videos.items.map { video ->
                            DynamicEntry("video/${video.bvid}", author.name, author.mid, author.face, video.pubdate, video = video)
                        }
                        DynamicFeed(rows, (number + 1).toString(), videos.hasMore && rows.isNotEmpty())
                    }
                }
            }
            if (version != target.ticket) return@launch
            target.loading = false
            if (!active()) return@launch
            result.onSuccess {
                target.replace(it, append = !reset)
                if (target === home && reset) pending = null
            }.onFailure { target.error = it.message ?: "动态加载失败" }
        }
    }

    fun toggleStar(mid: Long) {
        if (!active() || mid <= 0) return
        stars = if (mid in stars) stars - mid else stars + mid
        persist()
    }

    fun mark(keys: Set<String>, opened: Boolean) {
        if (!active() || keys.isEmpty()) return
        val next = if (opened) read + keys else read - keys
        if (next == read) return
        read = if (next.size > 4000) next.drop(next.size - 4000).toSet() else next
        persist()
    }

    private fun persist() {
        seenStore.update(uid, read, stars)
        viewModelScope.launch(Dispatchers.IO) { seenStore.flush() }
    }
}
