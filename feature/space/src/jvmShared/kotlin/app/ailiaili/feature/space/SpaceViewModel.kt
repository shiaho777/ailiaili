package app.ailiaili.feature.space

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.SpaceCollection
import app.ailiaili.core.model.SpaceInfo
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoLength
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal enum class SpaceSection(val label: String) {
    Home("主页"), Dynamic("动态"), Videos("投稿"), Collections("合集"), Favs("收藏")
}

internal open class SpacePane(val id: String, val hint: String) {
    var searching by mutableStateOf(false)
    var resetPosition by mutableStateOf(false)
    var query by mutableStateOf("")
    var filter by mutableStateOf(0)
    var byCount by mutableStateOf(false)
    val term get() = query.trim()
}

internal class VideoPane(
    id: String,
    hint: String,
    val title: String,
    val count: Int = 0,
    val remote: Boolean = true,
    private val scope: CoroutineScope,
    private val fetch: suspend (Int, String, String) -> Result<ItemPage<VideoItem>>,
) : SpacePane(id, hint) {
    var order by mutableStateOf("pubdate")
        private set
    var submitted by mutableStateOf("")
        private set
    var length by mutableStateOf(VideoLength.Any)
    var reverse by mutableStateOf(false)
    var list by mutableStateOf(false)
    var loadingAll by mutableStateOf(false)
    private fun pages(sort: String, term: String) = numberedPages(scope, VideoItem::stableKey) {
        fetch(it, sort, term)
    }
    val base = pages("pubdate", "")
    var pager by mutableStateOf(base)
        private set
    val pending get() = remote && term != submitted

    fun submit(sort: String = order) {
        if (!remote || sort == order && term == submitted) return
        loadingAll = false
        if (pager !== base) pager.cancel()
        order = sort
        submitted = term
        pager = if (sort == "pubdate" && submitted.isBlank()) base else pages(sort, submitted).also { it.load() }
    }

    fun refresh() {
        loadingAll = false
        if (pending) submit() else pager.refresh()
    }

    fun cancel() {
        if (base !== pager) base.cancel()
        pager.cancel()
    }
}

internal fun VideoItem.spaceSeconds(): Int {
    if (durationSec > 0) return durationSec
    val parts = durationText.trim().split(':')
    if (parts.size !in 2..3) return 0
    return parts.fold(0) { acc, part -> acc * 60 + (part.toIntOrNull() ?: return 0) }
}

internal fun VideoItem.spaceMatches(term: String) = term.isBlank() ||
    title.contains(term, true) || author.contains(term, true) || bvid.contains(term, true) ||
    aid > 0 && aid.toString() == term

internal fun VideoItem.withOwner(name: String): VideoItem =
    if (author.isBlank() && name.isNotBlank()) copy(author = name) else this

internal fun DynamicEntry.matchesKind(filter: Int) = when (filter) {
    1 -> video != null
    2 -> video == null
    3 -> forwarded
    else -> true
}

internal fun <T> List<T>.bySize(enabled: Boolean, count: (T) -> Int): List<T> =
    if (enabled) sortedByDescending(count) else this

class SpaceViewModel(val mid: Long, private val repo: BiliRepository = AppGraph.repo) : ViewModel() {
    internal val session = repo.session
    internal val home = SpacePane("home", "查找已加载的内容，回车搜索全部投稿")
    internal val feed = SpacePane("posts", "在已加载的动态中搜索正文、标题或原作者")
    internal val uploads = VideoPane("videos", "搜索全部投稿", "投稿", scope = viewModelScope) { page, sort, term ->
        repo.spaceVideos(mid, page, sort, term)
    }
    internal val sets = SpacePane("sets", "在已加载的合集、系列和预览视频中查找")
    internal val favorites = SpacePane("folders", "在已加载的公开收藏夹中查找")
    internal val posts = SpacePager(viewModelScope, "", DynamicEntry::id) { offset ->
        repo.creatorFeed(mid, offset.ifBlank { null }).map { feed ->
            SpacePage(feed.entries, feed.nextOffset?.takeIf { feed.hasMore && it.isNotBlank() })
        }
    }
    internal val collections = numberedPages(viewModelScope, { item: SpaceCollection -> item.series to item.id }) {
        repo.spaceCollections(mid, it)
    }
    internal val folders = numberedPages(viewModelScope, FavFolder::id) { repo.spaceFolders(mid, it) }
    internal var section by mutableStateOf(SpaceSection.Home)
        private set
    internal var collection by mutableStateOf<VideoPane?>(null)
        private set
    internal var folder by mutableStateOf<VideoPane?>(null)
        private set
    internal val current get() = when (section) {
        SpaceSection.Home -> home
        SpaceSection.Dynamic -> feed
        SpaceSection.Videos -> uploads
        SpaceSection.Collections -> collection ?: sets
        SpaceSection.Favs -> folder ?: favorites
    }
    internal val currentPager: SpacePager<*, *>? get() = when (val pane = current) {
        is VideoPane -> pane.pager
        feed -> posts
        sets -> collections
        favorites -> folders
        else -> null
    }

    var info by mutableStateOf<SpaceInfo?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var followed by mutableStateOf<Boolean?>(null)
        private set
    var followBusy by mutableStateOf(false)
        private set
    var checkingRelation by mutableStateOf(false)
        private set
    private var relationJob: Job? = null
    private val stats = mutableMapOf<String, Triple<Long, Long, Long>>()
    private val gate = Semaphore(4)

    init { loadHome(false) }

    internal fun select(tab: SpaceSection, root: Boolean = false) {
        section = tab
        if (root) closeDetail()
    }

    internal fun browse(tab: SpaceSection, query: String) {
        select(tab, root = true)
        val pane = current
        pane.searching = query.isNotBlank()
        pane.query = query
        pane.filter = 0
        pane.byCount = false
        pane.resetPosition = true
        if (pane === uploads) {
            uploads.length = VideoLength.Any
            uploads.submit("pubdate")
        }
    }

    internal fun closeDetail() {
        when (section) {
            SpaceSection.Collections -> {
                collection?.cancel()
                collection = null
            }
            SpaceSection.Favs -> {
                folder?.cancel()
                folder = null
            }
            else -> Unit
        }
    }

    internal fun open(item: SpaceCollection) {
        select(SpaceSection.Collections, root = true)
        collection = VideoPane(
            "set-${item.series}-${item.id}", "在已加载的视频中查找标题或 BV 号",
            item.title, item.count, remote = false, scope = viewModelScope,
        ) { page, _, _ ->
            repo.spaceCollectionVideos(mid, item.id, item.series, page).map { videos ->
                ItemPage(videos, videos.size >= 30 && (item.count <= 0 || page * 30 < item.count))
            }
        }.also { it.base.load() }
    }

    internal fun open(item: FavFolder) {
        select(SpaceSection.Favs, root = true)
        folder = VideoPane(
            "folder-${item.id}", "搜索这个收藏夹中的视频", item.title, item.count, scope = viewModelScope,
        ) { page, _, term -> repo.favVideos(item.id, page, term) }.also { it.base.load() }
    }

    internal fun refresh() {
        stats.clear()
        when (val pane = current) {
            is VideoPane -> pane.refresh()
            home -> loadHome(true)
            else -> currentPager?.refresh()
        }
    }

    private fun loadHome(force: Boolean) {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            repo.space(mid, refresh = force).onSuccess { info = it }
                .onFailure { error = it.message ?: "资料加载失败" }
            loading = false
        }
        uploads.base.refresh()
        posts.refresh()
        collections.refresh()
        folders.refresh()
        if (!followBusy) checkRelation()
    }

    private fun checkRelation() {
        val session = repo.session.value
        if (!session.loggedIn || session.dedeUserId?.toLongOrNull() == mid) return
        relationJob?.cancel()
        checkingRelation = true
        relationJob = viewModelScope.launch {
            val result = repo.relation(mid)
            ensureActive()
            checkingRelation = false
            followed = result.getOrNull()
        }
    }

    fun toggleFollow() {
        if (followBusy || checkingRelation) return
        val next = !(followed ?: return checkRelation())
        relationJob?.cancel()
        followBusy = true
        viewModelScope.launch {
            repo.follow(mid, next).onSuccess {
                followed = next
                QuickActions.showToast(if (next) "已关注" else "已取消关注")
            }.onFailure { QuickActions.showToast(it.message ?: "操作失败") }
            followBusy = false
        }
    }

    internal suspend fun enriched(video: VideoItem): VideoItem {
        if (video.statsReady || video.bvid.isBlank()) return video
        val values = stats[video.bvid] ?: gate.withPermit {
            stats[video.bvid] ?: repo.videoStats(video.bvid).getOrNull()?.also { stats[video.bvid] = it }
        } ?: return video
        return video.copy(
            viewCount = values.first.takeIf { it > 0 } ?: video.viewCount,
            danmakuCount = values.second,
            likeCount = values.third,
            statsReady = true,
        )
    }
}
