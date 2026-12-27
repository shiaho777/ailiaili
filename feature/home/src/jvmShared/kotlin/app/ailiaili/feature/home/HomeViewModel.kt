package app.ailiaili.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.LiveArea
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoLength
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) { Recommend("推荐"), Popular("热门"), Ranking("排行榜"), Live("直播") }

internal enum class FindScope {
    All, Title, Creator, Id;

    fun label(live: Boolean) = when (this) {
        All -> "全部"
        Title -> "标题"
        Creator -> if (live) "主播" else "UP 主"
        Id -> if (live) "房间号" else "BV 号"
    }
}

internal class HomeFeed(val key: String) {
    var revision by mutableIntStateOf(0)
    var previewPage by mutableIntStateOf(0)
    var items by mutableStateOf<List<VideoItem>>(emptyList())
    var loading by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var paginationError by mutableStateOf<String?>(null)
    var hasMore by mutableStateOf(false)
    var page = 0
    var request: Job? = null
    var duration by mutableStateOf(VideoLength.Any)
    var query by mutableStateOf("")
    var findScope by mutableStateOf(FindScope.All)
    var searching by mutableStateOf(false)
    var position = GridPlace()
    var pending: GridPlace? = null
    var followPreview = false
    val narrowed get() = query.isNotBlank() || duration != VideoLength.Any

    fun matching(source: List<VideoItem>) = source.findInFeed(query, duration, findScope)

    fun closeFind() {
        query = ""
        findScope = FindScope.All
        searching = false
    }

    fun resetFind() {
        query = ""
        findScope = FindScope.All
        duration = VideoLength.Any
    }

    fun clearFind() {
        resetFind()
        searching = false
    }

    private var past by mutableStateOf<List<RecommendationBatch>>(emptyList())
    private var future by mutableStateOf<List<RecommendationBatch>>(emptyList())
    val hasPrevious get() = past.isNotEmpty()
    val hasNext get() = future.isNotEmpty()

    private fun snapshot() = RecommendationBatch(items, page, hasMore, position, previewPage, query, findScope)

    fun archive() {
        past = (past + snapshot()).takeLast(4)
        future = emptyList()
    }

    fun move(back: Boolean) {
        if (loading) return
        val destination = (if (back) past else future).lastOrNull() ?: return
        val now = snapshot()
        past = if (back) past.dropLast(1) else past + now
        future = if (back) future + now else future.dropLast(1)
        items = destination.items
        hasMore = destination.hasMore
        page = destination.page
        query = destination.query
        findScope = destination.scope
        searching = query.isNotEmpty() || findScope != FindScope.All
        previewPage = destination.preview
        pending = destination.position
        position = destination.position
        followPreview = false
        error = null
        paginationError = null
        revision++
    }
}

internal data class GridPlace(val index: Int = 0, val offset: Int = 0)

private data class RecommendationBatch(
    val items: List<VideoItem>,
    val page: Int,
    val hasMore: Boolean,
    val position: GridPlace,
    val preview: Int,
    val query: String,
    val scope: FindScope,
)

internal fun List<VideoItem>.findInFeed(query: String, duration: VideoLength, scope: FindScope = FindScope.All): List<VideoItem> {
    if (query.isBlank() && duration == VideoLength.Any) return this
    val words = query.trim().split(Regex("\\s+"))
    return filter { item ->
        duration.includes(item.durationSec) && words.all { word ->
            val id = if (item.isLive) item.roomId.toString() else item.bvid
            when (scope) {
                FindScope.All -> item.title.contains(word, true) || item.author.contains(word, true) || id.contains(word, true)
                FindScope.Title -> item.title.contains(word, true)
                FindScope.Creator -> item.author.contains(word, true)
                FindScope.Id -> id.contains(word, true)
            }
        }
    }
}

class HomeViewModel(internal val repo: BiliRepository = AppGraph.repo) : ViewModel() {
    internal val queue = HomeQueue()
    internal var directoryPinned by mutableStateOf<Boolean?>(null)
    internal var feedSpeed by mutableStateOf(1f)
    private var areasLoading by mutableStateOf(false)
    internal var areaError by mutableStateOf(false)
        private set
    private var source = repo.settings.value.recommendSource
    internal var feed by mutableStateOf(HomeFeed("recommend-$source"))
        private set
    private val feeds = mutableMapOf(feed.key to feed)
    var tab by mutableStateOf(HomeTab.Recommend)
        private set
    var liveAreas by mutableStateOf<List<LiveArea>>(emptyList())
        private set
    var liveAreaId by mutableIntStateOf(-1)
        private set

    init {
        refresh()
    }

    internal fun fetchAreas() {
        if (areasLoading || liveAreas.isNotEmpty()) return
        areasLoading = true
        areaError = false
        viewModelScope.launch {
            liveAreas = repo.liveAreas().getOrNull().orEmpty().distinctBy { it.id }
            areaError = liveAreas.isEmpty()
            areasLoading = false
        }
    }

    fun selectLiveArea(id: Int) {
        if (liveAreaId == id) return
        liveAreaId = id
        if (tab == HomeTab.Live) switchFeed()
    }

    fun onSourceChanged() {
        val next = repo.settings.value.recommendSource
        if (next == source) return
        source = next
        if (tab == HomeTab.Recommend) switchFeed()
    }

    fun select(next: HomeTab) {
        if (tab == next) return
        tab = next
        if (next == HomeTab.Live) {
            queue.selecting = false
            fetchAreas()
        }
        switchFeed()
    }

    fun refresh() = load(reset = true)

    fun loadMore() {
        if (feed.loading || !feed.hasMore) return
        load(reset = false)
    }

    fun dismiss(item: VideoItem) {
        feed.items = feed.items.filterNot { it.stableKey == item.stableKey }
        if (feed.items.isEmpty() && feed.hasMore) loadMore()
        if (item.feedbackId.isBlank() || !repo.session.value.loggedIn) {
            QuickActions.showToast("已从当前推荐移除")
            return
        }
        viewModelScope.launch {
            val result = repo.feedDislike(item.feedbackGoto.ifBlank { "av" }, item.feedbackId)
            QuickActions.showToast(if (result.isSuccess) "已反馈不感兴趣" else "已从本页移除，反馈提交失败")
        }
    }

    private fun switchFeed() {
        val key = when (tab) {
            HomeTab.Recommend -> "recommend-$source"
            HomeTab.Live -> "live-$liveAreaId"
            else -> tab.name
        }
        feed = feeds.getOrPut(key) { HomeFeed(key) }
        if (feed.page == 0 && !feed.loading) refresh()
    }

    private fun load(reset: Boolean) {
        val target = feed
        target.request?.cancel()
        val current = tab
        val area = liveAreaId
        val replacing = reset && target.items.isNotEmpty()
        val requestPage = if (!reset || current == HomeTab.Recommend && replacing) target.page + 1 else 1
        target.loading = true
        target.refreshing = reset
        if (reset) target.error = null
        target.paginationError = null
        target.request = viewModelScope.launch {
            val result = when (current) {
                HomeTab.Recommend -> if (requestPage == 1) StartupRecommendations.take(repo) ?: repo.recommend()
                    else repo.recommend(requestPage)
                HomeTab.Popular -> repo.popular(requestPage)
                HomeTab.Ranking -> repo.ranking()
                HomeTab.Live -> repo.liveList(requestPage, area)
            }
            if (!isActive) return@launch
            target.loading = false
            target.refreshing = false
            result.onSuccess { list ->
                if (replacing && list.isEmpty()) {
                    target.error = "暂时没有新内容，已保留原列表"
                    return@onSuccess
                }
                if (replacing && current == HomeTab.Recommend) target.archive()
                target.page = requestPage
                val incoming = if (current == HomeTab.Ranking) {
                    list.mapIndexed { index, item -> item.copy(reason = "第 ${index + 1} 名") }
                } else list
                val merged = (if (reset) incoming else target.items + incoming).distinctBy { it.stableKey }
                val grew = reset || merged.size > target.items.size
                if (replacing) {
                    target.position = GridPlace()
                    target.pending = GridPlace()
                    target.followPreview = false
                    target.previewPage = 0
                    target.revision++
                }
                target.items = merged
                target.hasMore = when (current) {
                    HomeTab.Ranking -> false
                    else -> list.isNotEmpty() && grew
                }
            }.onFailure {
                val message = it.message?.takeIf(String::isNotBlank) ?: "加载失败，请重试"
                if (reset) target.error = message else target.paginationError = message
            }
        }
    }
}
