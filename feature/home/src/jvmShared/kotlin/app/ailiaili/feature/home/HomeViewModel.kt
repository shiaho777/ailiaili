package app.ailiaili.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.LiveArea
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) { Recommend("推荐"), Popular("热门"), Ranking("排行榜"), Live("直播") }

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
}

class HomeViewModel : ViewModel() {
    private var source = AppGraph.repo.settings.value.recommendSource
    internal var feed by mutableStateOf(HomeFeed("recommend-$source"))
        private set
    private val feeds = mutableMapOf(feed.key to feed)
    var feedMuted by mutableStateOf(true)
    var tab by mutableStateOf(HomeTab.Recommend)
        private set
    var liveAreas by mutableStateOf<List<LiveArea>>(emptyList())
        private set
    var liveAreaId by mutableIntStateOf(-1)
        private set

    init {
        refresh()
        viewModelScope.launch {
            AppGraph.repo.liveAreas().onSuccess { liveAreas = it }
        }
    }

    fun selectLiveArea(id: Int) {
        if (liveAreaId == id) return
        liveAreaId = id
        if (tab == HomeTab.Live) switchFeed()
    }

    fun onSourceChanged() {
        val next = AppGraph.repo.settings.value.recommendSource
        if (next == source) return
        source = next
        if (tab == HomeTab.Recommend) switchFeed()
    }

    fun select(next: HomeTab) {
        if (tab == next) return
        tab = next
        switchFeed()
    }

    fun refresh() = load(reset = true)

    fun loadMore() {
        if (feed.loading || !feed.hasMore) return
        load(reset = false)
    }

    fun dismiss(item: VideoItem) {
        feed.items = feed.items.filterNot { it.stableKey == item.stableKey }
        QuickActions.showToast("已减少这类推荐")
        if (item.feedbackId.isBlank()) return
        viewModelScope.launch {
            if (AppGraph.repo.session.value.loggedIn) {
                AppGraph.repo.feedDislike(item.feedbackGoto.ifBlank { "av" }, item.feedbackId)
            }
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
        val requestPage = if (reset) 1 else target.page + 1
        target.loading = true
        target.refreshing = reset
        if (reset) target.error = null
        target.paginationError = null
        target.request = viewModelScope.launch {
            val result = when (current) {
                HomeTab.Recommend -> AppGraph.repo.recommend(requestPage)
                HomeTab.Popular -> AppGraph.repo.popular(requestPage)
                HomeTab.Ranking -> AppGraph.repo.ranking()
                HomeTab.Live -> AppGraph.repo.liveList(requestPage, area)
            }
            if (!isActive) return@launch
            target.loading = false
            target.refreshing = false
            result.onSuccess { list ->
                target.page = requestPage
                val merged = (if (reset) list else target.items + list).distinctBy { it.stableKey }
                val grew = reset || merged.size > target.items.size
                if (reset && target.items.isNotEmpty()) {
                    target.previewPage = 0
                    target.revision++
                }
                target.items = merged
                target.hasMore = when (current) {
                    HomeTab.Ranking -> false
                    else -> list.isNotEmpty() && grew
                }
            }.onFailure {
                val message = it.message ?: "加载失败，请重试"
                if (reset) target.error = message else target.paginationError = message
            }
        }
    }
}
