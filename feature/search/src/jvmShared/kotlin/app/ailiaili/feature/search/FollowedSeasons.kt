package app.ailiaili.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.accountViewModel
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.model.BangumiItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class FollowedSeasonsViewModel(private val type: Int) : ViewModel() {
    var items by mutableStateOf<List<BangumiItem>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var requestedPage by mutableIntStateOf(1)
        private set
    private var page = 0
    private var revision = -1L
    private var request: Job? = null

    fun onEnter(currentRevision: Long) {
        if (revision != currentRevision) refresh()
    }

    fun refresh() = load(1)
    fun retry() = load(requestedPage)

    fun more() {
        if (!loading && error == null && hasMore) load(page + 1)
    }

    private fun load(target: Int) {
        val currentRevision = AppGraph.repo.followRevision.value
        if (loading && requestedPage == target && revision == currentRevision) return
        request?.cancel()
        revision = currentRevision
        requestedPage = target
        loading = true
        error = null
        request = viewModelScope.launch {
            val result = AppGraph.repo.followedBangumi(target, type, fresh = target == 1)
            if (!isActive) return@launch
            result.onSuccess { batch ->
                val previous = if (target == 1) emptyList() else items
                items = (previous + batch.items).distinctBy { it.seasonId }
                hasMore = batch.hasMore && items.size > previous.size
                page = target
            }.onFailure { error = it.message ?: "追番列表加载失败" }
            loading = false
        }
    }
}

@Composable
private fun FollowedRetryAction(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .heightIn(min = 40.dp)
            .biliPressScale(interaction)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction, leadingMark = true)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FollowedSeasonsRoute(onBack: () -> Unit, onSeason: (BangumiItem) -> Unit, onLogin: () -> Unit) {
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        Scaffold(topBar = { AliStagePageHeader("我的追番", onBack = onBack) }) { padding ->
            AliStageNotice("登录后查看我的追番", "在这里继续浏览你关注的番剧和影视。", Icons.Filled.Tv,
                Modifier.padding(padding), actionLabel = "登录哔哩哔哩", onAction = onLogin)
        }
        return
    }
    key(session.accountKey) {
        var type by rememberSaveable { mutableIntStateOf(1) }
        val positions = rememberSaveableStateHolder()
        val vm = accountViewModel(key = "followed-seasons-$type") { FollowedSeasonsViewModel(type) }
        val revision by AppGraph.repo.followRevision.collectAsState()
        LaunchedEffect(vm, revision) { vm.onEnter(revision) }
        RegisterPageRefresh(vm::refresh)
        Scaffold(topBar = {
            AliStagePageHeader("我的追番", onBack = onBack) {
                AliStageIconButton(Icons.Filled.Refresh, "刷新当前列表", vm::refresh, enabled = !vm.loading)
            }
        }) { padding ->
            AliStageBody(Modifier.padding(padding).padding(bottom = shellBottomClearance()), maxWidth = 1050.dp) {
                AliStageTabs(listOf("番剧", "影视"), type - 1, { type = it + 1 },
                    Modifier.widthIn(max = 340.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
                val firstPage = vm.requestedPage == 1
                if (firstPage && vm.error != null && vm.items.isNotEmpty()) {
                    FollowedRetryAction("刷新失败，点此重试", vm::retry)
                }
                positions.SaveableStateProvider(type) {
                    LoadBox(vm.loading && firstPage, vm.error, vm.items.isEmpty(),
                        if (type == 1) "还没有追看的番剧" else "还没有追看的影视", vm::retry) {
                        val more = vm.hasMore && vm.error == null && !vm.loading
                        BangumiGrid(vm.items, onSeason, onLoadMore = if (more) vm::more else null,
                            footer = if (vm.hasMore && !(firstPage && (vm.loading || vm.error != null))) {
                                { BiliPaginationFooter(vm.loading, vm.error, if (vm.error == null) vm::more else vm::retry) }
                            } else null)
                    }
                }
            }
        }
    }
}
