package app.ailiaili.feature.space

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ailiaili.core.model.ItemPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal data class SpacePage<T, K>(val items: List<T>, val next: K?, val total: Long = 0)

internal fun <T> numberedPages(
    scope: CoroutineScope,
    key: (T) -> Any,
    load: suspend (Int) -> Result<ItemPage<T>>,
) = SpacePager(scope, 1, key) { page ->
    load(page).map { SpacePage(it.items, if (it.hasMore) page + 1 else null, it.total) }
}

internal class SpacePager<T, K : Any>(
    private val scope: CoroutineScope,
    private val first: K,
    private val key: (T) -> Any,
    private val fetch: suspend (K) -> Result<SpacePage<T, K>>,
) {
    var rows by mutableStateOf(emptyList<T>())
        private set
    var total by mutableStateOf(0L)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var next by mutableStateOf<K?>(first)
    private val visited = mutableSetOf<K>()
    private var job: Job? = null
    val more get() = next != null

    fun cancel() {
        job?.cancel()
        loading = false
        refreshing = false
    }

    fun refresh() {
        cancel()
        next = first
        load()
    }

    fun load() {
        val cursor = next ?: return
        if (loading) return
        val reset = cursor == first
        loading = true
        refreshing = reset && rows.isNotEmpty()
        error = null
        job = scope.launch {
            val result = try {
                fetch(cursor)
            } catch (failure: Exception) {
                ensureActive()
                Result.failure(failure)
            }
            ensureActive()
            result.onSuccess { page ->
                if (reset) visited.clear()
                visited.add(cursor)
                val before = if (reset) emptyList() else rows
                val merged = (before + page.items).distinctBy(key)
                next = page.next?.takeIf { it !in visited && merged.size > before.size }
                if (reset || page.total > 0) total = page.total
                rows = merged
            }.onFailure {
                error = it.message?.takeIf(String::isNotBlank) ?: "加载失败，请重试"
            }
            loading = false
            refreshing = false
        }
    }
}
