package app.ailiaili.feature.space

import app.ailiaili.core.designsystem.withItemMotion
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.BiliFilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.AvatarPreviewDialog
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.rememberContentFilterEditor
import androidx.compose.material.icons.filled.FilterList
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.FilterAutoLoad
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliErrorState
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliSectionHeader
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricStat
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.VideoCard
import app.ailiaili.core.designsystem.appViewModel
import app.ailiaili.core.designsystem.rememberFilteredEntries
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.SpaceCollection
import app.ailiaili.core.model.SpaceInfo
import app.ailiaili.core.model.SpacePost
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.matchesSearch
import coil3.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val PageSize = 30

enum class SpaceSection(val label: String) {
    Home("主页"),
    Dynamic("动态"),
    Videos("投稿"),
    Collections("合集"),
    Favs("收藏"),
}

internal data class SpaceVideoSearch(
    val keyword: String,
    val order: String,
    val items: List<VideoItem> = emptyList(),
    val page: Int = 0,
    val total: Long = 0,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val failedPage: Int? = null,
)

class SpaceViewModel(private val mid: Long) : ViewModel() {
    var info by mutableStateOf<SpaceInfo?>(null)
    var section by mutableStateOf(SpaceSection.Home)
    var items by mutableStateOf<List<VideoItem>>(emptyList())
    /**
     * 应用全站屏蔽规则后的投稿列表。派生状态：列表或规则变化才重算，
     * 页面多处读取共享同一份结果，滚动重组不再逐条过滤。
     */
    val visibleItems: List<VideoItem> by androidx.compose.runtime.derivedStateOf {
        if (!ContentFilter.active) items else items.filter { ContentFilter.allows(it.withOwner(ownerName())) }
    }
    var videosReady by mutableStateOf(false)
    var videoError by mutableStateOf<String?>(null)
    var posts by mutableStateOf<List<SpacePost>?>(null)
    var postError by mutableStateOf<String?>(null)
    var postOffset by mutableStateOf<String?>(null)
    var postHasMore by mutableStateOf(false)
    var postLoadingMore by mutableStateOf(false)
    var collections by mutableStateOf<List<SpaceCollection>?>(null)
    var collectionError by mutableStateOf<String?>(null)
    var opened by mutableStateOf<SpaceCollection?>(null)
    var collectionVideos by mutableStateOf<List<VideoItem>>(emptyList())
    var collectionPage by mutableStateOf(1)
    var collectionHasMore by mutableStateOf(false)
    var collectionLoading by mutableStateOf(false)
    var folders by mutableStateOf<List<FavFolder>?>(null)
    var folderError by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var loadingMore by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var followed by mutableStateOf(false)
    var followBusy by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
    var page by mutableStateOf(1)
    var hasMore by mutableStateOf(true)
    var videoTotal by mutableStateOf(0L)
    var order by mutableStateOf("pubdate")
    internal var videoSearch by mutableStateOf<SpaceVideoSearch?>(null)
        private set
    private var videoSearchRequest: Job? = null
    private var collectionRequest: Job? = null
    var collectionListPage by mutableStateOf(1)
    var collectionsHasMore by mutableStateOf(false)
    var collectionsLoadingMore by mutableStateOf(false)
    var folderPage by mutableStateOf(1)
    var foldersHasMore by mutableStateOf(false)
    var foldersLoadingMore by mutableStateOf(false)
    private val enriched = mutableSetOf<String>()
    /** 投稿列表请求代号：刷新/切排序作废在途翻页，防旧页混入与跳页。 */
    private var videosTicket = 0

    init { reload() }

    fun ownerName(): String = info?.name.orEmpty()

    fun dismissToast() {
        toast = null
    }

    fun select(next: SpaceSection) {
        if (next != SpaceSection.Collections) closeCollection()
        section = next
    }

    fun showCollection(item: SpaceCollection) {
        closeCollection()
        section = SpaceSection.Collections
        opened = item
        collectionVideos = item.videos
        enrich(item.videos)
        collectionPage = 1
        collectionHasMore = item.count > item.videos.size
        if (item.videos.isEmpty() || item.count > item.videos.size) {
            collectionPage = 0
            collectionHasMore = true
            loadMoreCollection()
        }
    }

    fun closeCollection() {
        collectionRequest?.cancel()
        collectionLoading = false
        opened = null
    }

    fun reload() {
        if (refreshing || (loading && info == null)) return
        val first = info == null
        if (first) loading = true else refreshing = true
        val ticketNow = ++videosTicket
        enriched.clear()
        viewModelScope.launch {
            coroutineScope {
                launch {
                    AppGraph.repo.space(mid).onSuccess { info = it }.onFailure { if (info == null) error = it.message }
                }
                launch {
                    AppGraph.repo.spaceVideos(mid, 1, order).onSuccess { got ->
                        if (ticketNow != videosTicket) return@onSuccess
                        items = got.items
                        page = 1
                        hasMore = got.hasMore
                        videoTotal = got.total
                        videoError = null
                        enrich(got.items)
                    }.onFailure { if (ticketNow == videosTicket) videoError = it.message ?: "投稿加载失败" }
                    if (ticketNow == videosTicket) videosReady = true
                }
                launch {
                    AppGraph.repo.spaceCollections(mid, 1).onSuccess {
                        collections = it.items
                        collectionListPage = 1
                        collectionsHasMore = it.hasMore
                        collectionError = null
                    }.onFailure {
                        if (collections == null) collections = emptyList()
                        collectionError = it.message
                    }
                }
                launch {
                    AppGraph.repo.spaceFolders(mid, 1).onSuccess {
                        folders = it.items
                        folderPage = 1
                        foldersHasMore = it.hasMore
                        folderError = null
                    }.onFailure {
                        if (folders == null) folders = emptyList()
                        folderError = it.message
                    }
                }
                launch {
                    AppGraph.repo.spaceDynamics(mid, null).onSuccess { feed ->
                        posts = feed.posts
                        postOffset = feed.nextOffset
                        postHasMore = feed.hasMore && feed.posts.isNotEmpty()
                        postError = null
                        enrich(feed.posts.mapNotNull { it.video })
                    }.onFailure {
                        if (posts == null) posts = emptyList()
                        postError = it.message
                    }
                }
                launch {
                    val mine = AppGraph.repo.session.value.dedeUserId?.toLongOrNull()
                    if (AppGraph.repo.session.value.loggedIn && mine != mid) {
                        followed = AppGraph.repo.relation(mid).getOrDefault(followed)
                    }
                }
            }
            loading = false
            refreshing = false
        }
    }

    fun loadMore() {
        if (loadingMore || refreshing || loading || !videosReady || !hasMore || items.isEmpty()) return
        val next = page + 1
        val ticketNow = videosTicket
        loadingMore = true
        viewModelScope.launch {
            AppGraph.repo.spaceVideos(mid, next, order).onSuccess { got ->
                if (ticketNow != videosTicket) return@onSuccess
                page = next
                val known = items.map { it.bvid }.toSet()
                val fresh = got.items.filter { it.bvid !in known }
                items = items + fresh
                hasMore = got.hasMore
                if (got.total > 0) videoTotal = got.total
                enrich(fresh)
            }.onFailure {
                if (ticketNow == videosTicket) toast = it.message ?: "投稿加载失败"
            }
            loadingMore = false
        }
    }

    fun searchVideos(input: String) {
        val keyword = input.trim()
        if (keyword == videoSearch?.keyword.orEmpty()) return
        if (keyword.isEmpty()) {
            videoSearchRequest?.cancel()
            videoSearch = null
            return
        }
        loadVideoSearch(SpaceVideoSearch(keyword, videoSearch?.order ?: order), 1)
    }

    fun refreshVideoSearch() {
        val current = videoSearch ?: return
        loadVideoSearch(current, 1)
    }

    fun loadMoreVideoSearch() {
        val current = videoSearch ?: return
        if (!current.loading && (current.hasMore || current.error != null)) {
            loadVideoSearch(current, current.failedPage ?: (current.page + 1))
        }
    }

    fun orderVideoSearch(next: String) {
        val current = videoSearch ?: return
        if (next != current.order) loadVideoSearch(SpaceVideoSearch(current.keyword, next), 1)
    }

    private fun loadVideoSearch(search: SpaceVideoSearch, next: Int) {
        videoSearchRequest?.cancel()
        videoSearch = search.copy(loading = true, error = null, failedPage = null)
        videoSearchRequest = viewModelScope.launch {
            val result = AppGraph.repo.spaceVideos(mid, next, search.order, search.keyword)
            ensureActive()
            val current = videoSearch ?: return@launch
            videoSearch = result.fold(
                onSuccess = { got ->
                    val previous = if (next == 1) emptyList() else current.items
                    val merged = (previous + got.items).distinctBy { it.stableKey }
                    current.copy(
                        items = merged,
                        page = next,
                        total = got.total.takeIf { it > 0 || next == 1 } ?: current.total,
                        hasMore = got.hasMore && merged.size > previous.size,
                        loading = false,
                    )
                },
                onFailure = { current.copy(loading = false, error = it.message ?: "投稿搜索失败", failedPage = next) },
            )
            result.getOrNull()?.let { enrich(it.items) }
        }
    }

    fun loadMorePosts() {
        if (postLoadingMore || refreshing || loading || posts == null || !postHasMore) return
        postLoadingMore = true
        val offset = postOffset
        viewModelScope.launch {
            AppGraph.repo.spaceDynamics(mid, offset).onSuccess { feed ->
                val known = posts.orEmpty().map { it.id }.toSet()
                val fresh = feed.posts.filter { it.id !in known }
                posts = posts.orEmpty() + fresh
                postOffset = feed.nextOffset
                postHasMore = feed.hasMore && feed.posts.isNotEmpty() && feed.nextOffset != offset
                enrich(fresh.mapNotNull { it.video })
            }.onFailure {
                toast = it.message ?: "动态加载失败"
            }
            postLoadingMore = false
        }
    }

    fun loadMoreCollection() {
        val current = opened ?: return
        if (collectionLoading || !collectionHasMore) return
        val next = collectionPage + 1
        collectionLoading = true
        collectionRequest = viewModelScope.launch {
            val result = AppGraph.repo.spaceCollectionVideos(mid, current.id, current.series, next)
            ensureActive()
            result.onSuccess { pageItems ->
                collectionPage = next
                collectionVideos = if (next == 1) {
                    pageItems
                } else {
                    val known = collectionVideos.map { it.bvid }.toSet()
                    collectionVideos + pageItems.filter { it.bvid !in known }
                }
                collectionHasMore = pageItems.size >= PageSize
                enrich(pageItems)
            }.onFailure {
                toast = it.message ?: "合集加载失败"
            }
            collectionLoading = false
        }
    }

    private fun enrich(videos: List<VideoItem>) {
        val todo = videos.map { it.bvid }.filter { it.isNotBlank() && it !in enriched }.distinct()
        if (todo.isEmpty()) return
        viewModelScope.launch {
            val gate = Semaphore(4)
            coroutineScope {
                todo.forEach { bvid ->
                    launch {
                        gate.withPermit {
                            AppGraph.repo.videoStats(bvid).onSuccess { (view, danmaku, like) ->
                                enriched += bvid
                                applyStat(bvid, view, danmaku, like)
                            }.onFailure {
                                enriched += bvid
                                applyStat(bvid, 0, 0, 0)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyStat(bvid: String, view: Long, danmaku: Long, like: Long) {
        fun VideoItem.patched() = if (this.bvid != bvid) {
            this
        } else {
            copy(
                viewCount = view.takeIf { it > 0 } ?: viewCount,
                danmakuCount = danmaku,
                likeCount = like,
                statsReady = true,
            )
        }
        items = items.map { it.patched() }
        videoSearch = videoSearch?.let { found -> found.copy(items = found.items.map { it.patched() }) }
        collectionVideos = collectionVideos.map { it.patched() }
        posts = posts?.map { post -> post.copy(video = post.video?.patched()) }
        collections = collections?.map { collection -> collection.copy(videos = collection.videos.map { it.patched() }) }
    }

    fun chooseOrder(next: String) {
        if (next == order) return
        val previous = order
        order = next
        val ticketNow = ++videosTicket
        viewModelScope.launch {
            videosReady = false
            AppGraph.repo.spaceVideos(mid, 1, next).onSuccess { got ->
                if (ticketNow != videosTicket) return@onSuccess
                items = got.items
                page = 1
                hasMore = got.hasMore
                videoTotal = got.total
                videoError = null
                enrich(got.items)
            }.onFailure {
                if (ticketNow != videosTicket) return@onFailure
                order = previous
                toast = it.message ?: "这个排序暂时拿不到"
            }
            if (ticketNow == videosTicket) videosReady = true
        }
    }

    fun loadMoreCollections() {
        if (collectionsLoadingMore || refreshing || loading || !collectionsHasMore || collections == null || opened != null) return
        val next = collectionListPage + 1
        collectionsLoadingMore = true
        viewModelScope.launch {
            AppGraph.repo.spaceCollections(mid, next).onSuccess { page ->
                collectionListPage = next
                val known = collections.orEmpty().map { it.series to it.id }.toSet()
                collections = collections.orEmpty() + page.items.filter { (it.series to it.id) !in known }
                collectionsHasMore = page.hasMore
            }.onFailure { toast = it.message ?: "合集加载失败" }
            collectionsLoadingMore = false
        }
    }

    fun loadMoreFolders() {
        if (foldersLoadingMore || !foldersHasMore || folders == null) return
        val next = folderPage + 1
        foldersLoadingMore = true
        viewModelScope.launch {
            AppGraph.repo.spaceFolders(mid, next).onSuccess { page ->
                folderPage = next
                val known = folders.orEmpty().map { it.id }.toSet()
                folders = folders.orEmpty() + page.items.filter { it.id !in known }
                foldersHasMore = page.hasMore
            }.onFailure { toast = it.message ?: "收藏夹加载失败" }
            foldersLoadingMore = false
        }
    }

    fun toggleFollow() {
        if (followBusy) return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "关注需要先登录"
            return
        }
        followBusy = true
        viewModelScope.launch {
            val next = !followed
            AppGraph.repo.follow(mid, next).onSuccess {
                followed = next
                toast = if (next) "已关注" else "已取消关注"
            }.onFailure {
                toast = it.message ?: "操作失败"
            }
            followBusy = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpaceRoute(
    mid: Long,
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onOpenFolder: (FavFolder) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit = {},
    onRelations: (Long, Boolean) -> Unit = { _, _ -> },
    onPost: (String) -> Unit = {},
    vm: SpaceViewModel = appViewModel(key = "space-$mid") { SpaceViewModel(mid) },
) {
    val gridState = key(vm.section, vm.opened?.id, vm.opened?.series) { rememberLazyGridState() }
    var searchOpen by rememberSaveable(mid) { mutableStateOf(false) }
    var videoQuery by rememberSaveable(mid) { mutableStateOf("") }
    var postQuery by rememberSaveable(mid) { mutableStateOf("") }
    var collectionsQuery by rememberSaveable(mid) { mutableStateOf("") }
    var collectionQuery by rememberSaveable(mid, vm.opened?.id, vm.opened?.series) { mutableStateOf("") }
    val opened = vm.opened != null
    val query = when (vm.section) {
        SpaceSection.Videos -> videoQuery
        SpaceSection.Dynamic -> postQuery
        SpaceSection.Collections -> if (opened) collectionQuery else collectionsQuery
        else -> ""
    }
    val searchHint = when (vm.section) {
        SpaceSection.Videos -> "搜索 TA 的投稿"
        SpaceSection.Dynamic -> "搜索 TA 的动态"
        SpaceSection.Collections -> if (opened) "搜索当前合集的视频" else "搜索 TA 的合集和系列"
        else -> null
    }
    fun setQuery(value: String) {
        when (vm.section) {
            SpaceSection.Videos -> {
                videoQuery = value
                if (value.isBlank()) vm.searchVideos("")
            }
            SpaceSection.Dynamic -> postQuery = value
            SpaceSection.Collections -> if (opened) collectionQuery = value else collectionsQuery = value
            else -> return
        }
        gridState.requestScrollToItem(0)
    }
    val showSearch = searchHint != null && (searchOpen || query.isNotEmpty())
    val activeSearch = vm.videoSearch.takeIf { vm.section == SpaceSection.Videos }
    val waitingForSearch = vm.section == SpaceSection.Videos && activeSearch == null && videoQuery.isNotBlank()
    val ownerName = vm.ownerName()
    val searchItems = key(ownerName) {
        rememberFilteredEntries(activeSearch?.items.orEmpty()) { ContentFilter.allows(it.withOwner(ownerName)) }
    }
    val localQuery = query.trim().takeUnless { vm.section == SpaceSection.Videos }.orEmpty()
    val refresh = if (activeSearch != null) vm::refreshVideoSearch else vm::reload
    val refreshing = if (activeSearch != null) activeSearch.loading && activeSearch.items.isNotEmpty() else vm.refreshing
    app.ailiaili.core.designsystem.RegisterPageRefresh(refresh)
    LaunchedEffect(vm.section, videoQuery) {
        if (vm.section == SpaceSection.Videos && videoQuery.isNotBlank()) {
            delay(260)
            vm.searchVideos(videoQuery)
        }
    }
    val session by AppGraph.repo.session.collectAsState()
    val self = session.dedeUserId?.toLongOrNull() == mid
    var avatarPreview by remember { mutableStateOf<String?>(null) }
    avatarPreview?.let { face ->
        AvatarPreviewDialog(
            url = face,
            name = vm.info?.name.orEmpty(),
            onDismiss = { avatarPreview = null },
            onSaved = { vm.toast = it },
        )
    }
    LaunchedEffect(vm.toast) {
        val message = vm.toast ?: return@LaunchedEffect
        QuickActions.showToast(message)
        if (vm.toast == message) vm.dismissToast()
    }
    FilterAutoLoad(
        shownEmpty = vm.section == SpaceSection.Videos && activeSearch == null && videoQuery.isBlank() &&
            vm.items.isNotEmpty() && vm.visibleItems.isEmpty(),
        hasMore = vm.hasMore,
        loading = vm.loadingMore,
        onLoadMore = vm::loadMore,
    )
    LaunchedEffect(
        gridState, vm.section, vm.items.size, vm.posts?.size, vm.collectionVideos.size,
        vm.collections?.size, localQuery, activeSearch?.keyword, searchItems.size,
        activeSearch?.loading, activeSearch?.error, waitingForSearch,
    ) {
        if (localQuery.isNotEmpty() || waitingForSearch) return@LaunchedEffect
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last ->
                val total = gridState.layoutInfo.totalItemsCount
                if (total <= 0 || last < total - 4) return@collect
                when (vm.section) {
                    SpaceSection.Videos -> {
                        if (activeSearch == null) {
                            if (vm.visibleItems.isNotEmpty()) vm.loadMore()
                        } else if (searchItems.isNotEmpty() && activeSearch.error == null) vm.loadMoreVideoSearch()
                    }
                    SpaceSection.Dynamic -> vm.loadMorePosts()
                    SpaceSection.Collections -> if (vm.opened != null) vm.loadMoreCollection() else vm.loadMoreCollections()
                    SpaceSection.Favs -> vm.loadMoreFolders()
                    else -> Unit
                }
            }
    }
    Scaffold(
        topBar = {
            Column {
                AliStagePageHeader(vm.info?.name ?: "UP 主空间", onBack = onBack) {
                    if (searchHint != null || vm.section == SpaceSection.Home) {
                        AliStageIconButton(
                            if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                            if (showSearch) "关闭空间搜索" else "搜索 UP 主空间",
                            onClick = {
                                if (showSearch) setQuery("")
                                if (vm.section == SpaceSection.Home) vm.select(SpaceSection.Videos)
                                searchOpen = !showSearch
                            },
                        )
                    }
                    AliStageIconButton(Icons.Filled.Refresh, "刷新空间", refresh, enabled = activeSearch?.loading != true && !vm.refreshing)
                }
                if (showSearch && searchHint != null) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        BiliSearchField(
                            value = query,
                            onValueChange = ::setQuery,
                            onSearch = if (vm.section == SpaceSection.Videos) ({ vm.searchVideos(videoQuery) }) else null,
                            placeholder = searchHint,
                            accessibilityLabel = searchHint,
                            autoFocus = true,
                            modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                if (vm.info != null || vm.items.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AliStageTabs(
                            labels = SpaceSection.entries.map { it.label },
                            selected = vm.section.ordinal,
                            onSelect = { vm.select(SpaceSection.entries[it]) },
                            modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        },
    ) { padding ->
        AliStageBody(Modifier.padding(padding), maxWidth = 1120.dp) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    vm.loading && vm.info == null -> {
                        BiliLoadingState(Modifier.align(Alignment.Center), label = "正在加载空间")
                    }
                    vm.info == null && vm.items.isEmpty() && !vm.loading -> {
                        BiliErrorState(
                            message = vm.error ?: "空间信息获取失败",
                            onRetry = vm::reload,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(168.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize()
                                .smoothWheelScroll(gridState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "profile", span = { GridItemSpan(maxLineSpan) }) {
                                ProfileHeader(
                                    info = vm.info,
                                    videoCount = vm.info?.videoCount?.takeIf { it > 0 } ?: vm.items.size.toLong(),
                                    followed = vm.followed,
                                    followBusy = vm.followBusy,
                                    showFollow = !self,
                                    onFollow = vm::toggleFollow,
                                    onAvatar = { avatarPreview = it },
                                    onRelations = { followers -> onRelations(mid, followers) },
                                )
                            }
                            when (vm.section) {
                                SpaceSection.Home -> homeSections(vm, onVideo, onOpenFolder, onPost)
                                SpaceSection.Dynamic -> dynamicSections(vm, localQuery, onVideo, onPost)
                                SpaceSection.Videos -> videoSections(vm, activeSearch, searchItems, onVideo)
                                SpaceSection.Collections -> collectionSections(vm, localQuery, onVideo, onPlayAll)
                                SpaceSection.Favs -> folderSections(vm, onOpenFolder)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.homeSections(
    vm: SpaceViewModel,
    onVideo: (VideoItem) -> Unit,
    onOpenFolder: (FavFolder) -> Unit,
    onPost: (String) -> Unit,
) {
    val posts = vm.posts
    val collections = vm.collections.orEmpty()
    val folders = vm.folders.orEmpty()
    if (!posts.isNullOrEmpty()) {
        item(key = "home-post-title", span = { GridItemSpan(maxLineSpan) }) {
            BiliSectionHeader("最近动态", "全部") { vm.select(SpaceSection.Dynamic) }
        }
        item(key = "home-post", span = { GridItemSpan(maxLineSpan) }) {
            PostCard(posts.first(), vm.ownerName(), onVideo, onPost)
        }
    }
    if (collections.isNotEmpty()) {
        item(key = "home-col-title", span = { GridItemSpan(maxLineSpan) }) {
            BiliSectionHeader("合集", "全部") {
                vm.closeCollection()
                vm.select(SpaceSection.Collections)
            }
        }
        item(key = "home-col-row", span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(collections, key = { it.id.toString() + it.series }) { item ->
                    CollectionCard(item, Modifier.width(168.dp)) { vm.showCollection(item) }
                }
            }
        }
    }
    item(key = "home-video-title", span = { GridItemSpan(maxLineSpan) }) {
        BiliSectionHeader(
            title = "最新投稿",
            action = if (vm.visibleItems.size > 4 || vm.items.isNotEmpty() && vm.hasMore) "全部" else null,
            onAction = { vm.select(SpaceSection.Videos) },
        )
    }
    when {
        !vm.videosReady -> item(key = "home-video-loading", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
        vm.visibleItems.isEmpty() -> item(key = "home-video-empty", span = { GridItemSpan(maxLineSpan) }) {
            when {
                vm.videoError != null -> EmptyLine(vm.videoError.orEmpty(), vm::reload)
                vm.items.isEmpty() -> EmptyLine("该 UP 主暂无投稿")
                else -> FilteredUploadsNotice()
            }
        }
        else -> gridItems(vm.visibleItems.take(4), key = { "home-${it.stableKey}" }) { item ->
            VideoCard(item.withOwner(vm.ownerName()), onVideo, onAuthor = {}, Modifier.withItemMotion { animateItem() })
        }
    }
    if (folders.isNotEmpty()) {
        item(key = "home-fav-title", span = { GridItemSpan(maxLineSpan) }) {
            BiliSectionHeader("收藏夹", "全部") { vm.select(SpaceSection.Favs) }
        }
        folders.take(4).forEach { folder ->
            item(key = "home-fav-${folder.id}", span = { GridItemSpan(maxLineSpan) }) {
                FolderRow(folder) { onOpenFolder(folder) }
            }
        }
    }
}

private fun LazyGridScope.dynamicSections(vm: SpaceViewModel, query: String, onVideo: (VideoItem) -> Unit, onPost: (String) -> Unit) {
    val posts = vm.posts?.let { loaded ->
        if (query.isEmpty()) loaded else loaded.filter {
            it.text.contains(query, ignoreCase = true) || it.video?.title?.contains(query, ignoreCase = true) == true
        }
    }
    val searching = query.isNotEmpty()
    when {
        posts == null -> item(key = "dyn-loading", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
        posts.isEmpty() -> item(key = "dyn-empty", span = { GridItemSpan(maxLineSpan) }) {
            EmptyLine(
                vm.postError ?: if (searching) "已加载的动态中没有匹配项" else "还没有动态",
                onRetry = if (vm.postError != null) vm::reload else null,
            )
        }
        else -> {
            posts.forEach { post ->
                item(key = "dyn-${post.id}", span = { GridItemSpan(maxLineSpan) }) {
                    PostCard(post, vm.ownerName(), onVideo, onPost)
                }
            }
            if (!searching && vm.postLoadingMore) {
                item(key = "dyn-more", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
            } else if (!searching && !vm.postHasMore) {
                item(key = "dyn-end", span = { GridItemSpan(maxLineSpan) }) { EndLine() }
            }
        }
    }
    if (searching) searchMore("dyn-search-more", vm.postLoadingMore, vm.postHasMore, vm::loadMorePosts)
}

private fun LazyGridScope.videoSections(
    vm: SpaceViewModel,
    search: SpaceVideoSearch?,
    searchItems: List<VideoItem>,
    onVideo: (VideoItem) -> Unit,
) {
    item(key = "order", span = { GridItemSpan(maxLineSpan) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("pubdate" to "最新", "click" to "最多播放", "stow" to "最多收藏").forEach { (id, label) ->
                BiliFilterChip(
                    selected = (search?.order ?: vm.order) == id,
                    onClick = { if (search == null) vm.chooseOrder(id) else vm.orderVideoSearch(id) },
                    label = { Text(label) },
                )
            }
        }
    }
    if (search != null) {
        if (search.loading && search.page == 0) {
            item(key = "video-search-loading", span = { GridItemSpan(maxLineSpan) }) {
                BiliLoadingState(label = "正在搜索投稿")
            }
            return
        }
        if (searchItems.isEmpty() && !search.loading && search.error == null) {
            item(key = "video-search-empty", span = { GridItemSpan(maxLineSpan) }) {
                if (search.items.isEmpty()) EmptyLine("没有匹配的投稿") else FilteredUploadsNotice()
            }
        }
        val localMatches = if (search.failedPage == 1 && search.items.isEmpty()) {
            vm.visibleItems.filter { it.title.contains(search.keyword, ignoreCase = true) }
        } else {
            emptyList()
        }
        if (localMatches.isNotEmpty()) {
            item(key = "video-search-local", span = { GridItemSpan(maxLineSpan) }) {
                EndLine("已加载投稿中的匹配项")
            }
        }
        gridItems(searchItems.ifEmpty { localMatches }, key = { it.stableKey }) { item ->
            VideoCard(item.withOwner(vm.ownerName()), onVideo, onAuthor = {}, Modifier.withItemMotion { animateItem() })
        }
        if (search.loading || search.hasMore || search.error != null) {
            item(key = "video-search-more", span = { GridItemSpan(maxLineSpan) }) {
                BiliPaginationFooter(search.loading, search.error, onLoadMore = vm::loadMoreVideoSearch)
            }
        } else if (search.total > 0 && searchItems.isNotEmpty()) {
            item(key = "video-search-total", span = { GridItemSpan(maxLineSpan) }) {
                EndLine("共 ${search.total} 条匹配投稿")
            }
        }
        return
    }
    when {
        !vm.videosReady -> item(key = "video-loading", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
        vm.visibleItems.isEmpty() -> item(key = "video-empty", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                when {
                    vm.videoError != null -> EmptyLine(vm.videoError.orEmpty(), vm::reload)
                    vm.items.isEmpty() -> EmptyLine("该 UP 主暂无投稿")
                    else -> FilteredUploadsNotice()
                }
                if (vm.items.isNotEmpty() && vm.hasMore && vm.videoError == null) {
                    BiliPaginationFooter(vm.loadingMore, null, vm::loadMore)
                }
            }
        }
        else -> {
            gridItems(vm.visibleItems, key = { it.stableKey + it.title }) { item ->
                VideoCard(item.withOwner(vm.ownerName()), onVideo, onAuthor = {}, Modifier.withItemMotion { animateItem() })
            }
            if (vm.loadingMore) {
                item(key = "video-more", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
            } else if (!vm.hasMore) {
                item(key = "video-end", span = { GridItemSpan(maxLineSpan) }) {
                    EndLine(
                        if (vm.videoTotal > 0) "共 ${vm.videoTotal} 个投稿 · 第 ${vm.page} 页" else "已经到底啦",
                    )
                }
            }
        }
    }
}

private fun LazyGridScope.collectionSections(
    vm: SpaceViewModel,
    query: String,
    onVideo: (VideoItem) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit = {},
) {
    val opened = vm.opened
    val searching = query.isNotEmpty()
    if (opened != null) {
        val videos = vm.collectionVideos.let { loaded ->
            if (searching) loaded.filter { it.title.contains(query, ignoreCase = true) } else loaded
        }
        item(key = "col-back", span = { GridItemSpan(maxLineSpan) }) {
            BiliSectionHeader(opened.title, "全部合集", onAction = vm::closeCollection)
        }
        if (vm.collectionVideos.isNotEmpty()) {
            item(key = "col-playall", span = { GridItemSpan(maxLineSpan) }) {
                androidx.compose.material3.TextButton(
                    onClick = { onPlayAll(vm.collectionVideos.map { it.withOwner(vm.ownerName()) }) },
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("播放全部（${vm.collectionVideos.size}）")
                }
            }
        }
        if (videos.isEmpty() && vm.collectionLoading) {
            item(key = "col-loading", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
        } else if (videos.isEmpty()) {
            item(key = "col-empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyLine(if (searching) "已加载的合集视频中没有匹配项" else "这个合集还没有视频")
            }
        } else {
            gridItems(videos, key = { "col-${it.stableKey}" }) { item ->
                VideoCard(item.withOwner(vm.ownerName()), onVideo, onAuthor = {}, Modifier.withItemMotion { animateItem() })
            }
            if (!searching && vm.collectionLoading) {
                item(key = "col-more", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
            } else if (!searching && !vm.collectionHasMore) {
                item(key = "col-end", span = { GridItemSpan(maxLineSpan) }) { EndLine() }
            }
        }
        if (searching && !(videos.isEmpty() && vm.collectionLoading)) {
            searchMore("col-search-more", vm.collectionLoading, vm.collectionHasMore, vm::loadMoreCollection)
        }
        return
    }
    val collections = vm.collections?.let { loaded ->
        if (searching) loaded.filter { it.title.contains(query, ignoreCase = true) } else loaded
    }
    when {
        collections == null -> item(key = "cols-loading", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
        collections.isEmpty() -> item(key = "cols-empty", span = { GridItemSpan(maxLineSpan) }) {
            EmptyLine(
                vm.collectionError ?: if (searching) "已加载的合集和系列中没有匹配项" else "还没有合集",
                onRetry = if (vm.collectionError != null) vm::reload else null,
            )
        }
        else -> {
            collections.forEach { collection ->
                item(key = "col-${collection.series}-${collection.id}", span = { GridItemSpan(maxLineSpan) }) {
                    CollectionCard(collection, Modifier.fillMaxWidth()) { vm.showCollection(collection) }
                }
            }
            if (!searching && vm.collectionsLoadingMore) {
                item(key = "cols-more", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
            } else if (!searching && !vm.collectionsHasMore) {
                item(key = "cols-end", span = { GridItemSpan(maxLineSpan) }) { EndLine() }
            }
        }
    }
    if (searching) searchMore("cols-search-more", vm.collectionsLoadingMore, vm.collectionsHasMore, vm::loadMoreCollections)
}

private fun LazyGridScope.searchMore(key: String, loading: Boolean, hasMore: Boolean, onLoadMore: () -> Unit) {
    if (loading || hasMore) {
        item(key = key, span = { GridItemSpan(maxLineSpan) }) {
            BiliPaginationFooter(loading, error = null, onLoadMore = onLoadMore)
        }
    }
}

private fun LazyGridScope.folderSections(vm: SpaceViewModel, onOpenFolder: (FavFolder) -> Unit) {
    val folders = vm.folders
    when {
        folders == null -> item(key = "fav-loading", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
        folders.isEmpty() -> item(key = "fav-empty", span = { GridItemSpan(maxLineSpan) }) {
            EmptyLine(vm.folderError ?: "没有公开的收藏夹", onRetry = if (vm.folderError != null) vm::reload else null)
        }
        else -> {
            folders.forEach { folder ->
                item(key = "fav-${folder.id}", span = { GridItemSpan(maxLineSpan) }) {
                    FolderRow(folder) { onOpenFolder(folder) }
                }
            }
            if (vm.foldersLoadingMore) {
                item(key = "fav-more", span = { GridItemSpan(maxLineSpan) }) { CenterProgress() }
            } else if (!vm.foldersHasMore) {
                item(key = "fav-end", span = { GridItemSpan(maxLineSpan) }) { EndLine() }
            }
        }
    }
}

private fun VideoItem.withOwner(name: String): VideoItem =
    if (author.isBlank() && name.isNotBlank()) copy(author = name) else this

@Composable
private fun PostCard(post: SpacePost, ownerName: String, onVideo: (VideoItem) -> Unit, onPost: (String) -> Unit) {
    val video = post.video?.withOwner(ownerName)
    val body = post.text.trim()
    val showText = body.isNotBlank() && body != video?.title
    AliStagePanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (post.timeText.isNotBlank()) {
                MetaRow(listOf(MetaSpec(Icons.Filled.Schedule, post.timeText, MetricTone.Neutral)))
            }
            if (showText) {
                Text(
                    body,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (video != null) VideoCard(video, onVideo, onAuthor = {})
            if (post.id.isNotBlank()) {
                TextButton(onClick = { onPost(post.id) }, modifier = Modifier.align(Alignment.End)) {
                    Text("查看动态")
                }
            }
        }
    }
}

@Composable
private fun CollectionCard(item: SpaceCollection, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    AliStagePanel(
        modifier = modifier.clickable {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        contentPadding = PaddingValues(0.dp),
    ) {
        if (item.cover.isBlank()) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        } else {
            AsyncImage(
                app.ailiaili.core.model.cdnThumb(item.cover, 800, 500),
                item.title,
                Modifier.fillMaxWidth().aspectRatio(16f / 10f),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                item.title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            BiliBadge(
                text = "${item.count} 个视频",
                tone = BiliBadgeTone.Neutral,
                style = BiliBadgeStyle.Soft,
            )
        }
    }
}

@Composable
private fun FolderRow(folder: FavFolder, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    AliStagePanel(
        modifier = Modifier.fillMaxWidth().clickable {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        contentPadding = PaddingValues(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (folder.cover.isBlank()) {
                Box(
                    Modifier.width(112.dp).aspectRatio(16f / 10f).clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                AsyncImage(
                    app.ailiaili.core.model.cdnThumb(folder.cover, 230, 140),
                    folder.title,
                    Modifier.width(112.dp).aspectRatio(16f / 10f).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    folder.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BiliBadge(
                    text = "${folder.count} 个视频",
                    modifier = Modifier.padding(top = 4.dp),
                    tone = BiliBadgeTone.Neutral,
                    style = BiliBadgeStyle.Soft,
                )
            }
        }
    }
}

@Composable
private fun CenterProgress() {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        BiliLoadingState()
    }
}

@Composable
private fun FilteredUploadsNotice() {
    val manageFilters = rememberContentFilterEditor()
    AliStageNotice("没有符合筛选条件的投稿", ContentFilter.summary(), Icons.Filled.FilterList,
        actionLabel = "调整内容筛选", onAction = manageFilters)
}

@Composable
private fun EmptyLine(text: String, onRetry: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        if (onRetry != null) {
            BiliErrorState(message = text, onRetry = onRetry)
        } else {
            BiliEmptyState(title = text)
        }
    }
}

@Composable
private fun EndLine(text: String = "已经到底啦") {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(24.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Box(Modifier.width(24.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

@Composable
private fun ProfileHeader(
    info: SpaceInfo?,
    videoCount: Long,
    followed: Boolean,
    followBusy: Boolean,
    showFollow: Boolean,
    onFollow: () -> Unit,
    onAvatar: (String) -> Unit,
    onRelations: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val sign = info?.sign.orEmpty()
    val level = info?.level ?: 0
    AliStagePanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (info?.face.isNullOrBlank()) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    AsyncImage(
                        app.ailiaili.core.model.cdnThumb(info.face, 150),
                        "预览头像",
                        Modifier
                            .size(68.dp).clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable(role = Role.Button) { onAvatar(info.face) }
                            .padding(4.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            info?.name?.ifBlank { "UP 主" } ?: "UP 主",
                            modifier = Modifier.weight(1f, fill = false),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (level > 0) {
                            BiliBadge(
                                text = "LV$level",
                                modifier = Modifier.padding(start = 8.dp),
                                style = BiliBadgeStyle.Soft,
                            )
                        }
                    }
                    if (sign.isNotBlank()) {
                        Text(
                            sign,
                            modifier = Modifier.padding(top = 5.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                MetricStat(formatCount(info?.follower ?: 0).ifBlank { "0" }, "粉丝", Modifier.weight(1f)) { onRelations(true) }
                MetricStat(formatCount(info?.following ?: 0).ifBlank { "0" }, "关注", Modifier.weight(1f)) { onRelations(false) }
                MetricStat(formatCount(videoCount).ifBlank { "0" }, "投稿", Modifier.weight(1f))
            }
            if (showFollow && followed) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onFollow()
                    },
                    enabled = !followBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("已关注", Modifier.padding(start = 6.dp))
                }
            } else if (showFollow) {
                BiliPrimaryButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onFollow()
                    },
                    enabled = !followBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("关注", Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

