package app.ailiaili.feature.library

import app.ailiaili.core.designsystem.BrowseChip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.ContentFilter
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.FilterList
import app.ailiaili.core.designsystem.QuickActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import androidx.compose.runtime.derivedStateOf

class ListViewModel(private val loader: suspend () -> Result<List<VideoItem>>) : ViewModel() {
    private var rows by mutableStateOf(emptyList<VideoItem>())
    private var pending by mutableStateOf(emptySet<String>())
    val items by derivedStateOf { rows.filterNot { it.stableKey in pending } }
    val removing get() = pending.isNotEmpty()
    var loading by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    private var loadJob: Job? = null
    var clearing by mutableStateOf(false)
        private set

    fun onEnter() {
        if (!loading) reload()
    }

    init { reload() }

    fun reload() {
        if (pending.isNotEmpty() || clearing) return
        loadJob?.cancel()
        loading = true
        error = null
        loadJob = viewModelScope.launch {
            val result = loader()
            if (!isActive) return@launch
            result.onSuccess { rows = it }.onFailure { error = it.message ?: "稍后再看加载失败" }
            loading = false
        }
    }

    fun removeBatch(items: List<VideoItem>, remote: suspend (VideoItem) -> Result<Unit>) {
        if (clearing || removing || items.isEmpty()) return
        val targets = items.distinctBy { it.stableKey }
        loadJob?.cancel()
        loading = false
        pending = targets.mapTo(hashSetOf()) { it.stableKey }
        viewModelScope.launch {
            val removed = mutableSetOf<String>()
            try {
                for (item in targets) {
                    if (!isActive) break
                    if (runCatching { remote(item).getOrThrow() }.isSuccess) removed += item.stableKey
                }
            } finally {
                rows = rows.filterNot { it.stableKey in removed }
                pending = pending - targets.map { it.stableKey }.toSet()
            }
            val failed = targets.size - removed.size
            if (failed > 0) QuickActions.showToast("已移出 ${removed.size} 条，$failed 条移除失败")
        }
    }

    fun delete(item: VideoItem, remote: suspend () -> Result<Unit>) {
        val key = item.stableKey
        if (clearing || key in pending) return
        loadJob?.cancel()
        loading = false
        pending = pending + key
        viewModelScope.launch {
            runCatching { remote().getOrThrow() }
                .onSuccess { rows = rows.filterNot { it.stableKey == key } }
                .onFailure { QuickActions.showToast(it.message ?: "移除失败") }
            pending = pending - key
        }
    }

    fun deleteAll(remote: suspend () -> Result<Unit>) {
        if (clearing || pending.isNotEmpty()) return
        loadJob?.cancel()
        loading = false
        clearing = true
        viewModelScope.launch {
            runCatching { remote().getOrThrow() }.onSuccess { rows = emptyList() }
                .onFailure { QuickActions.showToast(it.message ?: "清空失败") }
            clearing = false
        }
    }
}

@Composable
private fun BackTitle(
    title: String,
    onBack: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    AliStagePageHeader(title, onBack = onBack, actions = actions)
}

@Composable
internal fun LibrarySignIn(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, onLogin: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BackTitle(title, onBack)
        AliStageBody(Modifier.weight(1f)) {
            AliStageNotice(
                "登录后查看$title", subtitle, icon,
                actionLabel = "登录哔哩哔哩", onAction = onLogin,
            )
        }
    }
}

@Composable
internal fun LibraryChip(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    danger: Boolean = false,
) {
    BrowseChip(label, selected, enabled, onClick, modifier, icon, danger)
}

@Composable
internal fun FilteredEmptyState(manageFilters: () -> Unit, footer: (@Composable () -> Unit)? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BiliEmptyState(
            title = "没有符合筛选条件的内容",
            message = ContentFilter.summary(),
            icon = Icons.Filled.FilterList,
            action = {
                LibraryChip(Icons.Filled.FilterList, "调整内容筛选", manageFilters)
                footer?.invoke()
            },
        )
    }
}
