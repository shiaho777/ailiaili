package app.ailiaili.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class FavoriteVideosViewModel(
    private val mediaId: Long,
    private val repo: BiliRepository = AppGraph.repo,
) : ViewModel() {
    var query by mutableStateOf("")
        private set
    var appliedQuery by mutableStateOf("")
        private set
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var totalPages by mutableIntStateOf(0)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loading by mutableStateOf(true)
        private set
    var mutating by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var requestedPage by mutableIntStateOf(1)
        private set
    var incomplete by mutableStateOf(false)
        private set
    var filtered by mutableStateOf(false)
        private set
    private var request: Job? = null
    private var pages = FavoritePages("")
    private var pageSize = FAVORITE_BATCH
    private var allows: (VideoItem) -> Boolean = { true }

    fun layout(columns: Int, filter: (VideoItem) -> Boolean, refresh: Boolean = false) {
        val size = favoritePageSize(columns)
        if (!refresh && pageSize == size && allows === filter) return
        pageSize = size
        allows = filter
        if (!mutating) load(refresh = refresh)
    }

    fun search(text: String) {
        query = text
        load(1, debounce = true)
    }

    fun load(target: Int = page, debounce: Boolean = false, refresh: Boolean = false) {
        request?.cancel()
        val keyword = query.trim()
        val targetPage = if (keyword == appliedQuery) target.coerceAtLeast(1) else 1
        if (refresh || keyword != pages.keyword) pages = FavoritePages(keyword)
        requestedPage = targetPage
        loading = true
        error = null
        incomplete = false
        request = viewModelScope.launch {
            if (debounce) delay(300)
            val result = runCatching {
                pages.read(targetPage, pageSize, allows) { repo.favVideos(mediaId, it, keyword) }
            }
            if (!isActive) return@launch
            result.onSuccess {
                appliedQuery = keyword
                page = it.number
                items = it.items
                totalPages = it.totalPages
                hasMore = it.hasMore
                filtered = it.filtered
                incomplete = it.incomplete
                error = it.error
            }.onFailure { error = it.message ?: "收藏加载失败" }
            loading = false
        }
    }

    fun remove(aids: List<Long>, onRemoved: () -> Unit) {
        if (aids.isEmpty() || aids.any { it <= 0 } || mutating || loading) return
        mutating = true
        viewModelScope.launch {
            repo.batchRemoveFav(mediaId, aids)
                .onSuccess { onRemoved(); load(refresh = true) }
                .onFailure { QuickActions.showToast(it.message ?: "移出收藏失败") }
            mutating = false
        }
    }

    suspend fun playableQueue(): Result<List<VideoItem>> {
        val keyword = appliedQuery
        val videos = linkedMapOf<String, VideoItem>()
        var pageNumber = 1
        val seenPages = mutableSetOf<List<String>>()
        while (true) {
            val response = repo.favVideos(mediaId, pageNumber, keyword)
            currentCoroutineContext().ensureActive()
            val page = response.getOrElse {
                if (it is CancellationException) throw it
                return Result.failure(it)
            }
            val identifiers = page.items.map { it.stableKey }
            if (identifiers.isEmpty() || !seenPages.add(identifiers)) break
            page.items.forEach { videos.putIfAbsent(it.stableKey, it) }
            if (!page.hasMore && (keyword.isNotEmpty() || page.total <= 0 || pageNumber.toLong() * FAVORITE_BATCH >= page.total)) break
            pageNumber++
        }
        return Result.success(videos.values.toList())
    }
}
