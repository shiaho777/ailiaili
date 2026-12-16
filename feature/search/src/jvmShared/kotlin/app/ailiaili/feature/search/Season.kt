package app.ailiaili.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material3.DropdownMenuItem
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.PlaybackMark
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.VideoListRow
import app.ailiaili.core.designsystem.pageViewModel
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.BangumiDetail
import app.ailiaili.core.model.BangumiEpisode
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.formatSeconds
import app.ailiaili.core.model.playbackResumePosition
import app.ailiaili.core.model.playbackReachedEnd
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SeasonViewModel(private val seasonId: Long) : ViewModel() {
    var detail by mutableStateOf<BangumiDetail?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var followed by mutableStateOf<Boolean?>(null)
        private set
    var followError by mutableStateOf(false)
        private set
    var updating by mutableStateOf(false)
        private set
    private var followLookup: Job? = null
    private val owner = AppGraph.repo.session.value.accountKey

    init { reload() }

    fun reload() {
        if (loading || updating) return
        loading = true
        error = null
        viewModelScope.launch {
            AppGraph.repo.bangumiDetail(seasonId).onSuccess {
                if (AppGraph.repo.session.value.accountKey != owner) return@onSuccess
                followLookup?.cancel()
                detail = it
                followed = it.followed
                followError = false
                if (followed == null && AppGraph.repo.session.value.loggedIn) lookupFollow()
            }.onFailure { error = it.message ?: "选集加载失败" }
            loading = false
        }
    }

    fun lookupFollow() {
        val type = detail?.followType ?: return
        followLookup?.cancel()
        followError = false
        followLookup = viewModelScope.launch {
            val result = AppGraph.repo.bangumiFollowed(seasonId, type)
            if (!isActive || AppGraph.repo.session.value.accountKey != owner) return@launch
            result.onSuccess { followed = it }.onFailure { followError = true }
        }
    }

    fun toggleFollow() {
        val next = followed?.not() ?: return
        if (loading || updating || AppGraph.repo.session.value.accountKey != owner) return
        updating = true
        viewModelScope.launch {
            val result = AppGraph.repo.setBangumiFollow(seasonId, next)
            if (AppGraph.repo.session.value.accountKey == owner) {
                result.onSuccess { followed = next }.onFailure { QuickActions.showToast(it.message ?: "操作失败") }
            }
            updating = false
        }
    }
}

private data class SeasonPlayback(val episode: BangumiEpisode, val label: String, val startAtMs: Long? = null)

private fun chooseSeasonPlayback(episodes: List<BangumiEpisode>, marks: Map<BangumiEpisode, PlaybackMark>): SeasonPlayback? {
    val first = episodes.firstOrNull() ?: return null
    val last = marks.maxByOrNull { it.value.updatedAt } ?: return SeasonPlayback(first, "播放${first.episodeLabel}")
    val episode = last.key
    val mark = last.value
    val duration = episode.durationSec.takeIf { it > 0 }?.times(1000L) ?: mark.durationMs
    val resume = playbackResumePosition(mark.positionMs, duration)
    if (resume > 0) return SeasonPlayback(episode, "继续${episode.episodeLabel} · ${formatClock(resume)}", resume)
    if (!playbackReachedEnd(mark.positionMs, duration)) return SeasonPlayback(episode, "播放${episode.episodeLabel}")
    val next = episodes.getOrNull(episodes.indexOf(episode) + 1)
    return if (next == null) SeasonPlayback(episode, "重播${episode.episodeLabel}", 0L)
    else SeasonPlayback(next, "播放${next.episodeLabel}", 0L)
}

private val BangumiEpisode.episodeLabel: String
    get() = when {
        title.isBlank() -> longTitle.ifBlank { "本集" }
        title.toDoubleOrNull() != null -> "第 ${title} 集"
        else -> title
    }

@Composable
fun SeasonRoute(
    seasonId: Long,
    title: String,
    onBack: () -> Unit,
    onPlay: (BangumiEpisode, String, List<BangumiEpisode>, Long?) -> Unit,
    onLogin: () -> Unit = {},
    visible: Boolean = true,
    vm: SeasonViewModel = pageViewModel(key = "season-$seasonId") { SeasonViewModel(seasonId) },
) {
    RegisterPageRefresh(vm::reload)
    val detail = vm.detail
    val session by AppGraph.repo.session.collectAsState()
    Scaffold(topBar = {
        AliStagePageHeader(detail?.title?.ifBlank { title } ?: title, onBack = onBack) {
            if (detail != null) {
                val action = if (detail.followType == 2) "追剧" else "追番"
                var menu by remember(vm) { mutableStateOf(false) }
                Box {
                    val knownFollow = session.loggedIn && vm.followed == true
                    val enabled = !vm.updating && (!session.loggedIn || !vm.loading && (vm.followed != null || vm.followError))
                    FollowPill(
                        label = when {
                            !session.loggedIn -> action
                            vm.updating -> "更新中…"
                            vm.followError -> "重试追看状态"
                            knownFollow -> "已$action"
                            vm.followed == false -> action
                            else -> "查询中…"
                        },
                        checked = knownFollow,
                        enabled = enabled,
                        onClick = {
                            when {
                                !session.loggedIn -> onLogin()
                                vm.followError -> vm.lookupFollow()
                                knownFollow -> menu = true
                                else -> vm.toggleFollow()
                            }
                        },
                    )
                    AliStageMenu(menu && knownFollow, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("取消$action") },
                            onClick = {
                                menu = false
                                if (vm.followed == true) vm.toggleFollow()
                            },
                        )
                    }
                }
            }
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding), maxWidth = 960.dp) {
            if (detail != null && vm.error != null) {
                SeasonRetryAction("刷新失败，点此重试", vm::reload)
            }
            LoadBox(vm.loading, vm.error, detail == null, "暂无选集", vm::reload) {
                if (detail == null) return@LoadBox
                val episodes = detail.episodes
                val memory = AppGraph.playbackMemory
                val revision = if (visible) memory.positionsRevision.collectAsState().value else -1L
                val marks = remember(episodes, revision, session.accountKey) { memory.episodePositions(episodes, session.accountKey) }
                val playback = remember(episodes, marks) { chooseSeasonPlayback(episodes, marks) }
                var reversed by rememberSaveable(seasonId) { mutableStateOf(false) }
                val ordered = remember(episodes, reversed) { if (reversed) episodes.asReversed() else episodes }
                val state = rememberLazyListState()
                val scope = rememberCoroutineScope()
                var episodeHeaderHeight by remember { mutableIntStateOf(0) }
                LazyColumn(Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current), state = state,
                    contentPadding = PaddingValues(bottom = 24.dp)) {
                    item(key = "header") {
                        SeasonHeader(detail, playback?.label.orEmpty(), playback?.let { { onPlay(it.episode, detail.title, episodes, it.startAtMs) } })
                    }
                    if (episodes.isEmpty()) item(key = "empty") { AliStageNotice("暂无选集", null, Icons.Filled.PlayArrow) }
                    else stickyHeader(key = "episodes") {
                        Row(
                            Modifier.fillMaxWidth().onSizeChanged { episodeHeaderHeight = it.height }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                Modifier.weight(1f)
                                    .aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.extraLarge, elevated = true)
                                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "选集 · ${episodes.size} 集",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (episodes.size > 30) {
                                        EpisodeJumpMenu(ordered, playback?.episode?.takeIf { marks.isNotEmpty() }) { index ->
                                            scope.launch {
                                                val item = index + 2
                                                state.animateScrollToItem(item, -episodeHeaderHeight)
                                            }
                                        }
                                    }
                                    if (episodes.size > 1) BiliFilterChip(
                                        selected = reversed, label = { Text(if (reversed) "倒序" else "正序") },
                                        leadingIcon = { Icon(Icons.Filled.SwapVert, null, Modifier.size(16.dp)) },
                                        onClick = {
                                            reversed = !reversed
                                            if (state.firstVisibleItemIndex > 0) state.requestScrollToItem(1)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    items(ordered, key = { "${it.epId}-${it.bvid}-${it.cid}" }) { ep ->
                        val mark = marks[ep]
                        val duration = ep.durationSec.takeIf { it > 0 }?.times(1000L) ?: mark?.durationMs ?: 0L
                        val progress = mark?.takeIf { duration > 0 }?.let { (it.positionMs.toFloat() / duration).coerceIn(0f, 1f) }
                        val label = ep.episodeLabel
                        VideoListRow(
                            title = ep.longTitle.ifBlank { label },
                            cover = ep.cover,
                            onClick = { onPlay(ep, detail.title, episodes, null) },
                            modifier = Modifier.animateItem().padding(horizontal = 4.dp),
                            coverWidth = 88.dp, coverPlaceholder = false, panel = false, videoActions = false,
                            selected = marks.isNotEmpty() && playback?.episode == ep,
                            coverProgress = progress,
                            badge = if (ep.durationSec > 0) formatSeconds(ep.durationSec) else "",
                            meta = {
                                val parts = listOfNotNull(
                                    label.takeIf { ep.longTitle.isNotBlank() && label != ep.longTitle },
                                    formatSeconds(ep.durationSec).takeIf { ep.cover.isBlank() && ep.durationSec > 0 },
                                    mark?.let {
                                        if (playbackReachedEnd(it.positionMs, duration)) "已看完" else "已看 ${formatClock(it.positionMs)}"
                                    },
                                    "最新".takeIf { ep.epId > 0 && ep.epId == detail.latestEpisodeId },
                                )
                                if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowPill(label: String, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val ink = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .biliPressScale(interaction)
            .aliMaterial(if (checked) AliMaterial.Accent else AliMaterial.Inset, MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (checked) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = ink)
        Text(
            label,
            color = ink.copy(alpha = if (enabled) 1f else .38f),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

@Composable
private fun SeasonRetryAction(label: String, onClick: () -> Unit) {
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
private fun EpisodeJumpMenu(ordered: List<BangumiEpisode>, resume: BangumiEpisode?, onJump: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        AliStageIconButton(Icons.Filled.FormatListNumbered, "快速定位选集", { open = true })
        AliStageMenu(open, onDismissRequest = { open = false }) {
            val index = resume?.let(ordered::indexOf) ?: -1
            if (index >= 0) DropdownMenuItem(
                text = { Text("定位续看 · ${ordered[index].episodeLabel}") },
                onClick = {
                    open = false
                    onJump(index)
                },
            )
            for (start in ordered.indices step 30) {
                val end = (start + 29).coerceAtMost(ordered.lastIndex)
                DropdownMenuItem(
                    text = { Text(if (end == start) ordered[start].episodeLabel else "${ordered[start].episodeLabel} – ${ordered[end].episodeLabel}") },
                    onClick = {
                        open = false
                        onJump(start)
                    },
                )
            }
        }
    }
}
