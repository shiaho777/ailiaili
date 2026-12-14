package app.ailiaili.feature.space

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import kotlinx.coroutines.flow.StateFlow
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import kotlinx.coroutines.delay

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SpaceRoute(
    mid: Long,
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onOpenFolder: (FavFolder) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit,
    onRelations: (Long, Boolean) -> Unit,
    onPost: (String) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    visible: Boolean,
    recent: StateFlow<List<ResumePlayback>> = AppGraph.playbackMemory.recent,
    vm: SpaceViewModel = accountViewModel("space-$mid") { SpaceViewModel(mid) },
) {
    val session by vm.session.collectAsState()
    val self = session.dedeUserId?.toLongOrNull() == mid
    val holder = key(vm) { rememberSaveableStateHolder() }
    val pane = vm.current
    val detail = pane === vm.collection || pane === vm.folder
    val pager = vm.currentPager
    val refreshing = pager?.refreshing ?: ((vm.loading && vm.info != null) ||
        vm.posts.refreshing || vm.uploads.base.refreshing || vm.collections.refreshing || vm.folders.refreshing)
    val wide = LocalWindowForm.current.useRail
    val author: (VideoItem) -> Unit = {
        if (it.ownerMid == mid || it.ownerMid == 0L) vm.select(SpaceSection.Home) else onAuthor(it)
    }
    var activeGrid by remember(vm) { mutableStateOf<LazyGridState?>(null) }
    fun closeSearch() {
        if (pane.term.isNotEmpty()) activeGrid?.requestScrollToItem(0)
        pane.searching = false
        pane.query = ""
        if (pane is VideoPane) pane.submit()
    }
    fun back() {
        when {
            pane.searching -> closeSearch()
            detail -> vm.closeDetail()
            else -> onBack()
        }
    }
    if (visible) RegisterPageRefresh(vm::refresh)
    BackHandler(visible && (detail || pane.searching), ::back)
    LaunchedEffect(pane, pane.term) {
        if (pane is VideoPane && pane.pending) {
            delay(280)
            pane.submit()
        }
    }
    val tabs: @Composable (Modifier) -> Unit = { modifier ->
        AliStageTabs(SpaceSection.entries.map { it.label }, vm.section.ordinal, { index ->
            val next = SpaceSection.entries[index]
            if (next != vm.section) vm.select(next)
            else if (detail) vm.closeDetail() else activeGrid?.requestScrollToItem(0)
        }, modifier, underline = true)
    }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val inline = maxWidth >= 820.dp
            val tabsWidth = (maxWidth * .50f).coerceAtMost(540.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val name = vm.info?.name ?: "UP 主空间"
                AliStagePageHeader(
                    if (detail) pane.title else name, onBack = ::back,
                    subtitle = if (detail) ({
                        Text(if (pane.count > 0) "$name · ${pane.count} 个视频" else name,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }) else null,
                ) {
                    if (inline) tabs(Modifier.width(tabsWidth).padding(end = 14.dp))
                    AliStageIconButton(
                        if (pane.searching) Icons.Filled.Close else Icons.Filled.Search,
                        if (pane.searching) "关闭搜索" else pane.hint,
                        { if (pane.searching) closeSearch() else pane.searching = true },
                    )
                    AliStageIconButton(Icons.Filled.Refresh, "刷新${if (detail) pane.title else vm.section.label}",
                        vm::refresh, enabled = !refreshing && (pager != null || !vm.loading))
                }
                if (!inline) tabs(Modifier.widthIn(max = 600.dp).fillMaxWidth())
            }
        }
        AliTabContent(pane.id, Modifier.weight(1f)) {
            holder.SaveableStateProvider(pane.id) {
                val grid = rememberLazyGridState()
                SideEffect { activeGrid = grid }
                LaunchedEffect(pane, pane.resetPosition) {
                    if (pane.resetPosition) {
                        grid.scrollToItem(0)
                        pane.resetPosition = false
                    }
                }
                fun top() = grid.requestScrollToItem(0)
                fun submit() {
                    if (pane === vm.home) {
                        vm.browse(SpaceSection.Videos, pane.term)
                    } else if (pane is VideoPane) pane.submit()
                }
                AliStageBody(Modifier.fillMaxSize(), maxWidth = if (pane === vm.feed) 780.dp else 1120.dp) {
                    if (pane.searching) BiliSearchField(
                        value = pane.query,
                        onValueChange = { pane.query = it; top() },
                        onSearch = if (pane === vm.home || pane is VideoPane && pane.remote) ::submit else null,
                        placeholder = pane.hint, accessibilityLabel = pane.hint, autoFocus = true,
                        submitLabel = if (pane === vm.home) "搜索全部投稿" else "搜索",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    val bottom = shellBottomClearance()
                    val owner = vm.info?.name.orEmpty()
                    val name = if (pane === vm.folder) "" else owner
                    val videos = if (pane is VideoPane) pane.pager else vm.uploads.base
                    val fallback = pane === vm.uploads && videos.error != null && videos.rows.isEmpty() && pane.term.isNotEmpty()
                    val source = when {
                        fallback -> vm.uploads.base.rows
                        pane === vm.home || pane is VideoPane -> videos.rows
                        else -> emptyList()
                    }
                    val allowed = rememberFilteredVideos(remember(source, name) { source.map { it.withOwner(name) } })
                    val shown = remember(allowed, pane.term, pane, (pane as? VideoPane)?.length, (pane as? VideoPane)?.reverse, fallback) {
                        allowed.filter { video ->
                            (pane is VideoPane && pane.remote && !fallback || video.spaceMatches(pane.term)) &&
                                (pane !is VideoPane || pane.length.includes(video.spaceSeconds()))
                        }.let { if (pane is VideoPane && pane.reverse) it.reversed() else it }
                    }
                    val posts = rememberFilteredEntries(
                        if (pane === vm.home || pane === vm.feed) vm.posts.rows else emptyList(), ::postAllowed,
                    )
                    val entries = remember(posts, pane, pane.term, pane.filter) {
                        posts.filter { it.matchesKind(pane.filter) && it.matchesSearch(pane.term) }
                    }
                    val sets = remember(vm.collections.rows, pane, pane.term, pane.filter, pane.byCount) {
                        if (pane !== vm.home && pane !== vm.sets) emptyList() else vm.collections.rows.filter { set ->
                            (pane.filter == 0 || set.series == (pane.filter == 2)) &&
                                (set.title.contains(pane.term, true) || set.videos.any { it.spaceMatches(pane.term) })
                        }.bySize(pane.byCount, SpaceCollection::count)
                    }
                    val folders = remember(vm.folders.rows, pane, pane.term, pane.filter, pane.byCount) {
                        if (pane !== vm.home && pane !== vm.favorites) emptyList() else vm.folders.rows.filter {
                            !it.privateFolder && (pane.filter == 0 || it.count > 0) && it.title.contains(pane.term, true)
                        }.bySize(pane.byCount, FavFolder::count)
                    }
                    val openFolder: (FavFolder) -> Unit = { if (self) onOpenFolder(it) else vm.open(it) }
                    val pending = pane is VideoPane && pane.pending
                    val matches = when (pane) {
                        vm.feed -> entries.size
                        vm.sets -> sets.size
                        vm.favorites -> folders.size
                        else -> shown.size
                    }
                    if (pane is VideoPane) {
                        VideoTools(pane, shown, wide, ::top, onPlayAll)
                        if (detail) {
                            val page = pane.pager
                            LaunchedEffect(pane.loadingAll, page.rows.size, page.loading, page.error, visible) {
                                if (!pane.loadingAll || !visible || page.loading) return@LaunchedEffect
                                if (!page.more || page.error != null) pane.loadingAll = false
                                else {
                                    delay(250)
                                    page.load()
                                }
                            }
                            DisposableEffect(pane) { onDispose { pane.loadingAll = false } }
                        }
                    } else if (pane !== vm.home) {
                        BrowseTools(pane, matches, pager?.rows?.size ?: 0, ::top)
                    }
                    if (pager != null && !pending) {
                        val local = (pane is VideoPane && pane.loadingAll) || (pane.term.isNotBlank() && (pane !is VideoPane || !pane.remote)) ||
                            pane.filter != 0 || pane is VideoPane && (pane.length != VideoLength.Any || pane.reverse)
                        FilterAutoLoad(!local && matches == 0 && pager.rows.isNotEmpty(),
                            pager.more && pager.error == null, pager.loading, pager::load)
                        LaunchedEffect(grid, pager, local, matches, visible) {
                            if (local || matches == 0 || !visible) return@LaunchedEffect
                            snapshotFlow {
                                val layout = grid.layoutInfo
                                val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
                                last >= 0 && last >= layout.totalItemsCount - 4
                            }.collect { if (it && pager.error == null) pager.load() }
                        }
                    }
                    PullToRefreshBox(refreshing, vm::refresh, Modifier.fillMaxSize()) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val min = when (pane) {
                                vm.favorites -> 286.dp
                                vm.sets -> 224.dp
                                else -> 178.dp
                            }
                            val capacity = ((maxWidth - 12.dp) / (min + 12.dp)).toInt().coerceAtLeast(1)
                            val columns = when {
                                detail && !pane.pager.more -> balancedColumns(capacity, shown.size)
                                pane === vm.favorites && !vm.folders.more -> balancedColumns(capacity, folders.size)
                                else -> capacity
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns), state = grid,
                                modifier = Modifier.fillMaxSize().smoothWheelScroll(grid, LocalWheelSpeed.current),
                                contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 28.dp + bottom),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when {
                                    pending -> full("waiting") { BiliLoadingState(label = "正在查找视频") }
                                    pane === vm.home -> homeSections(
                                        vm, session, recent, columns, shown, entries, sets, folders,
                                        onLogin, onRelations, onVideo, author, onPost, openFolder, ::submit,
                                    )
                                    pane === vm.feed -> items(entries, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) {
                                        PostCard(it, onVideo, onPost, author)
                                    }
                                    pane === vm.sets -> {
                                        items(sets, key = { "set-${it.series}-${it.id}" },
                                            span = { GridItemSpan(if (sets.size <= 2 && wide && it.videos.isNotEmpty()) maxLineSpan else 1) },
                                        ) { set ->
                                            val previews = rememberFilteredVideos(set.videos)
                                            if (sets.size <= 2 && wide && set.videos.isNotEmpty()) {
                                                CollectionPreview(set, previews, pane.term, onVideo) { vm.open(set) }
                                            } else CollectionCard(set) { vm.open(set) }
                                        }
                                    }
                                    pane === vm.favorites -> items(folders, key = { it.id }) {
                                        FolderRow(it) { openFolder(it) }
                                    }
                                    pane is VideoPane -> {
                                        if (fallback && shown.isNotEmpty()) full("fallback") { Hint("在线搜索失败，以下为已加载投稿中的匹配项") }
                                        videoItems(shown, pane.list, vm, onVideo, author)
                                    }
                                }
                                if (pager != null && !pending) {
                                    if (matches == 0 && pager.error == null && !pager.loading) full("empty") {
                                        if (pager.rows.isNotEmpty() && pane.term.isEmpty() && pane.filter == 0 &&
                                            (pane !is VideoPane || pane.length == VideoLength.Any) && ContentFilter.active) {
                                            val edit = rememberContentFilterEditor()
                                            AliStageNotice("内容已被筛选", ContentFilter.summary(), Icons.Filled.FilterList,
                                                actionLabel = "调整内容筛选", onAction = edit)
                                        } else BiliEmptyState(when {
                                            pane.term.isNotBlank() || pager.rows.isNotEmpty() -> "没有匹配的内容"
                                            pane === vm.favorites -> "暂无公开收藏夹"
                                            pane is VideoPane -> "暂无视频"
                                            else -> "暂无${vm.section.label}"
                                        })
                                    }
                                    full("more") { PagerFooter(pager, matches, pane !== vm.uploads && pane !== vm.folder) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.full(key: String, content: @Composable () -> Unit) {
    item(key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
internal fun Hint(text: String) {
    Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun PagerFooter(pager: SpacePager<*, *>, count: Int, local: Boolean) {
    when {
        pager.loading && pager.rows.isEmpty() -> BiliLoadingState()
        pager.error != null || pager.loading -> BiliPaginationFooter(
            pager.loading, pager.error, pager::load,
            retryLabel = if (pager.rows.isEmpty()) "重新加载" else "重试",
        )
        pager.more -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = pager::load) { Text(if (local) "继续加载 · 已加载 ${pager.rows.size} 条" else "加载更多") }
        }
        count > 0 -> Hint("已显示 $count 条")
    }
}

private fun LazyGridScope.homeSections(
    vm: SpaceViewModel, session: Session, recent: StateFlow<List<ResumePlayback>>, columns: Int,
    shown: List<VideoItem>, entries: List<DynamicEntry>, sets: List<SpaceCollection>, folders: List<FavFolder>,
    onLogin: () -> Unit, onRelations: (Long, Boolean) -> Unit, onVideo: (VideoItem) -> Unit,
    author: (VideoItem) -> Unit, onPost: (String) -> Unit, openFolder: (FavFolder) -> Unit, submit: () -> Unit,
) {
    val mid = vm.mid
    val self = session.dedeUserId?.toLongOrNull() == mid
    val pane = vm.home
    if (pane.term.isEmpty()) {
        full("profile") {
            Profile(vm, self, session.loggedIn, onLogin) { onRelations(mid, it) }
        }
        full("resume") {
            val history by recent.collectAsState()
            val match = history.firstOrNull { it.accountKey == session.accountKey &&
                it.video.ownerMid == mid && ContentFilter.allows(it.video) &&
                playbackResumePosition(it.positionMs, it.durationMs) > 0 }
            if (match != null) ResumeRow(match, onVideo)
        }
    } else full("find") {
        BiliSectionHeader("已加载内容", "搜索全部投稿", onAction = submit)
    }
    fun heading(title: String, tab: SpaceSection, page: SpacePager<*, *>, found: Int) {
        if (found == 0 && page.error == null && !page.loading && (pane.term.isNotEmpty() || tab != SpaceSection.Videos)) return
        full("head-$tab") {
            BiliSectionHeader(title, "查看全部") {
                vm.browse(tab, pane.term)
            }
            if (page.error != null) BiliPaginationFooter(false, page.error, page::load, retryLabel = "重试")
            else if (found == 0) {
                if (page.loading) BiliLoadingState()
                else Hint("暂无可显示的${tab.label}")
            }
        }
    }
    heading("最新投稿", SpaceSection.Videos, vm.uploads.base, shown.size)
    videoItems(shown.take(columns), false, vm, onVideo, author)
    heading("近期动态", SpaceSection.Dynamic, vm.posts, entries.size)
    entries.firstOrNull()?.let { entry ->
        full("recent") { PostCard(entry, onVideo, onPost, author) }
    }
    heading("合集与系列", SpaceSection.Collections, vm.collections, sets.size)
    items(sets.take(columns), key = { "set-${it.series}-${it.id}" }) { set ->
        CollectionCard(set) { vm.open(set) }
    }
    heading("公开收藏夹", SpaceSection.Favs, vm.folders, folders.size)
    items(folders.take(columns), key = { "fav-${it.id}" }) { folder ->
        FolderRow(folder, compact = true) { openFolder(folder) }
    }
    if (pane.term.isNotBlank() && shown.isEmpty() && entries.isEmpty() && sets.isEmpty() && folders.isEmpty()) {
        full("empty") { Hint("已加载内容中没有匹配项，可搜索全部投稿") }
    }
}
