package app.ailiaili.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.PinnedSearch
import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.SearchPage
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import app.ailiaili.core.model.searchPageError
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal enum class SearchOrder(val value: String, val label: String) {
    Relevance("totalrank", "综合"),
    Plays("click", "最多播放"),
    Latest("pubdate", "最新发布"),
    Danmaku("dm", "最多弹幕"),
}

internal data class SearchQuery(
    val keyword: String,
    val kind: ContentKind,
    val order: SearchOrder,
)

internal fun SearchQuery.toPin() = PinnedSearch(keyword, kind, order.value)

internal fun PinnedSearch.toQuery() = SearchQuery(
    keyword, kind,
    SearchOrder.entries.firstOrNull { kind == ContentKind.Video && it.value == order } ?: SearchOrder.Relevance,
)

internal data class SearchTrends(
    val words: List<String> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
) {
    fun receive(result: Result<List<String>>) = result.fold(
        onSuccess = { SearchTrends(it) },
        onFailure = { copy(loading = false, failed = true) },
    )
}

internal data class SearchResults(
    val query: SearchQuery,
    val content: SearchPage = SearchPage(emptyList(), hasMore = false),
    val page: Int = 0,
    val loading: Boolean = true,
    val error: String? = null,
    val requestedPage: Int? = null,
) {
    val nextPage get() = page + 1

    fun receive(requestedPage: Int, result: Result<SearchPage>): SearchResults {
        val received = result.getOrElse {
            return copy(loading = false, error = it.message ?: "搜索失败，请重试", requestedPage = requestedPage)
        }
        searchPageError(received.blocked)?.let {
            return copy(loading = false, error = it, requestedPage = requestedPage)
        }
        val previous = content.takeUnless { requestedPage == 1 }
        val merged = received.copy(
            items = (previous?.items.orEmpty() + received.items).distinctBy { it.stableKey },
            bangumiItems = (previous?.bangumiItems.orEmpty() + received.bangumiItems).distinctBy { it.seasonId },
            userItems = (previous?.userItems.orEmpty() + received.userItems).distinctBy { it.mid },
        )
        return copy(
            content = merged,
            page = requestedPage,
            loading = false,
            error = null,
            requestedPage = null,
        )
    }
}

object SearchEntry {
    var fresh by mutableStateOf(false)
}

class SearchViewModel(initial: String) : ViewModel() {
    internal val editor = SearchEditor(initial) { changeKeyword("") }
    val draft get() = editor.value.text
    var kind by mutableStateOf(AppGraph.repo.settings.value.lastSearchKind)
        private set
    internal var order by mutableStateOf(SearchOrder.Relevance)
        private set
    var recordHistory by mutableStateOf(true)
    internal var trends by mutableStateOf(SearchTrends())
        private set
    private var keyword by mutableStateOf("")
    private val pages = mutableStateMapOf<SearchQuery, SearchResults>()
    private val requests = mutableMapOf<SearchQuery, Job>()
    private val query get() = SearchQuery(keyword, kind, if (kind == ContentKind.Video) order else SearchOrder.Relevance)
    internal val results get() = pages[query]
    private var hotJob: Job? = null
    private var initialLink: String? = null

    init {
        val hit = UrlParser.parse(initial)
        if (hit is UrlHit.Keyword) {
            if (hit.word.isNotBlank()) search(hit.word)
        } else {
            initialLink = initial
        }
        loadHotSearch()
    }

    fun takeInitialLink(): String? = initialLink.also { initialLink = null }

    internal fun openPin(pin: PinnedSearch) {
        val saved = pin.toQuery()
        if (saved.kind != kind) {
            kind = saved.kind
            AppGraph.repo.updateSettings { it.copy(lastSearchKind = saved.kind) }
        }
        if (kind == ContentKind.Video) order = saved.order
        search(saved.keyword)
    }

    fun search(word: String) {
        val keyword = word.trim()
        if (keyword.isEmpty()) {
            editor.fill("")
            return
        }
        editor.fill(keyword)
        if (recordHistory) AppGraph.searchHistory.add(keyword)
        changeKeyword(keyword)
        load(results ?: SearchResults(query), page = 1)
    }

    fun selectKind(next: ContentKind) {
        if (next == kind) return
        kind = next
        AppGraph.repo.updateSettings { it.copy(lastSearchKind = next) }
        loadIfMissing()
    }

    internal fun selectOrder(next: SearchOrder) {
        if (next == order || kind != ContentKind.Video) return
        order = next
        loadIfMissing()
    }

    fun refresh() {
        val current = results
        if (current == null) loadHotSearch(fresh = true) else load(current, page = 1)
    }

    private fun loadHotSearch(fresh: Boolean = false) {
        if (hotJob?.isActive == true) return
        trends = trends.copy(loading = true, failed = false)
        hotJob = viewModelScope.launch {
            val result = AppGraph.repo.hotSearch(fresh)
            if (isActive) trends = trends.receive(result)
        }
    }

    fun retry() {
        val current = results ?: return
        val failedPage = current.requestedPage ?: return
        if (!current.loading) load(current, page = failedPage)
    }

    fun loadMore() {
        val current = results ?: return
        if (current.loading || !current.content.hasMore) return
        load(current)
    }

    private fun changeKeyword(next: String) {
        if (keyword == next) return
        requests.values.forEach { it.cancel() }
        requests.clear()
        pages.clear()
        keyword = next
    }

    private fun loadIfMissing() {
        if (keyword.isNotEmpty() && results == null) load(SearchResults(query))
    }

    private fun load(current: SearchResults, page: Int = current.nextPage) {
        val target = current.query
        requests[target]?.cancel()
        pages[target] = current.copy(loading = true, error = null, requestedPage = page)
        requests[target] = viewModelScope.launch {
            val result = AppGraph.repo.search(target.keyword, page, target.kind, target.order.value)
            if (isActive) pages[target] = current.receive(page, result)
        }
    }
}
