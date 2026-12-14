package app.ailiaili.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.HistoryCursor
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class HistoryViewModel(
    private val live: Boolean,
    private val repo: BiliRepository = AppGraph.repo,
    private val activeAccount: () -> Boolean = { true },
) : ViewModel() {
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var mutating by mutableStateOf(false)
        private set
    var loadedPages by mutableStateOf(0)
        private set
    private var page = 1
    private var cursor: HistoryCursor? = null
    private var request: Job? = null
    private val removed = mutableSetOf<String>()
    private var initialized = false
    private var retryReset = false
    private var overlap = 0

    private var lastRevision = 0L

    fun onEnter(revision: Long = 0L) {
        if (!initialized) reload()
        else if (!live && revision != lastRevision && !loading && !mutating && activeAccount()) {
            load(reset = true, keepOlder = true)
        }
        lastRevision = revision
    }

    fun reload() {
        if (mutating || !activeAccount()) return
        initialized = true
        request?.cancel()
        load(reset = true)
    }

    fun retry() {
        if (retryReset) reload() else loadMore()
    }

    fun loadMore() {
        if (!loading && hasMore && !mutating && activeAccount()) load(reset = false)
    }

    private fun load(reset: Boolean, keepOlder: Boolean = false) {
        loading = true
        error = null
        retryReset = reset
        request = viewModelScope.launch {
            val result = if (live) repo.liveHistory(if (reset) null else cursor) else repo.history(if (reset) 1 else page)
            if (!isActive) return@launch
            if (!activeAccount()) {
                initialized = false
                loading = false
                return@launch
            }
            result.onSuccess { batch ->
                if (keepOlder && batch.hasMore && page > 2) {
                    val incoming = batch.items.filterNot { it.stableKey in removed }
                    val anchor = incoming.lastOrNull()?.stableKey
                    val index = items.indexOfFirst { it.stableKey == anchor }
                    if (index >= 0) {
                        items = (incoming + items.drop(index + 1)).distinctBy { it.stableKey }
                        return@onSuccess
                    }
                }
                if (reset) {
                    removed.clear()
                    overlap = 0
                }
                val incoming = batch.items.filterNot { it.stableKey in removed }
                val base = if (reset) emptyList() else items
                val merged = (base + incoming).distinctBy { it.stableKey }
                hasMore = batch.hasMore && when {
                    live -> batch.next != null && (reset || batch.next != cursor)
                    else -> overlap > 0 || merged.size > base.size || batch.items.isEmpty()
                }
                items = merged
                cursor = batch.next
                if (overlap > 0) overlap--
                page = if (reset) 2 else page + 1
                loadedPages = if (reset) 1 else loadedPages + 1
            }.onFailure { error = it.message ?: "历史加载失败" }
            loading = false
        }
    }

    fun delete(selected: List<VideoItem>) {
        if (selected.isEmpty() || mutating || !activeAccount()) return
        request?.cancel()
        loading = false
        mutating = true
        viewModelScope.launch {
            val deleted = mutableSetOf<String>()
            try {
                for (item in selected.distinctBy { it.stableKey }) {
                    if (!isActive || !activeAccount()) break
                    val id = if (item.isLive) item.roomId else item.aid
                    if (id > 0 && repo.deleteHistory(id, live = item.isLive).isSuccess) deleted += item.stableKey
                }
            } finally {
                removed.addAll(deleted)
                items = items.filterNot { it.stableKey in deleted }
                if (!live && hasMore && deleted.isNotEmpty()) {
                    val rewind = minOf(page - 1, (deleted.size + 29) / 30)
                    page -= rewind
                    overlap += rewind
                }
                mutating = false
                val failures = selected.size - deleted.size
                if (failures > 0 && activeAccount()) QuickActions.showToast("$failures 条观看记录删除失败")
            }
        }
    }

    private fun emptied() {
        request?.cancel()
        initialized = true
        page = 1
        cursor = null
        loadedPages = 0
        overlap = 0
        items = emptyList()
        hasMore = false
        error = null
        loading = false
        removed.clear()
    }

    fun clear(otherTab: HistoryViewModel) {
        if (mutating || otherTab.mutating || !activeAccount()) return
        mutating = true
        otherTab.mutating = true
        viewModelScope.launch {
            try {
                repo.clearHistory().onSuccess {
                    emptied()
                    otherTab.emptied()
                }.onFailure { if (activeAccount()) QuickActions.showToast(it.message ?: "清空历史失败") }
            } finally {
                mutating = false
                otherTab.mutating = false
            }
        }
    }
}
