package app.ailiaili.feature.dynamic

import app.ailiaili.core.designsystem.withItemMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import app.ailiaili.core.designsystem.BiliPrimaryButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.rememberContentFilterEditor
import app.ailiaili.core.designsystem.FilterAutoLoad
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.VideoGrid
import app.ailiaili.core.designsystem.appViewModel
import app.ailiaili.core.designsystem.BiliPaginationFooter
import androidx.compose.foundation.lazy.grid.GridItemSpan
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import app.ailiaili.core.model.matchesSearch
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.DynamicSeenStore
import androidx.compose.runtime.key

class DynamicViewModel(
    private val repo: BiliRepository = AppGraph.repo,
    private val seenStore: DynamicSeenStore = AppGraph.dynamicSeen,
) : ViewModel() {
    private val account = repo.session.value.dedeUserId
    private var refreshOnReturn = false

    private fun activeAccount(): Boolean {
        val session = repo.session.value
        val active = session.loggedIn && session.dedeUserId == account
        if (!active) refreshOnReturn = true
        return active
    }

    var users by mutableStateOf<List<FollowUser>>(emptyList())
    var usersHasMore by mutableStateOf(false)
    var selected by mutableStateOf<FollowUser?>(null)
    var items by mutableStateOf<List<VideoItem>>(emptyList())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var hasMore by mutableStateOf(false)
    var liveNow by mutableStateOf<List<VideoItem>>(emptyList())
    var liveLoading by mutableStateOf(false)
    var liveOpen by mutableStateOf(false)
    /** UP 主 mid → 未读投稿数。只在左栏/筛选条上显示，不持久化。 */
    var unread by mutableStateOf<Map<Long, Int>>(emptyMap())
        private set
    /** UP mid → 动态流里最近一条投稿的发布时间（秒）。用于左栏按最近更新排序。 */
    var userActivity by mutableStateOf<Map<Long, Long>>(emptyMap())
        private set
    /** 综合动态流（视频 + 图文），「全部动态」用；选中 UP 时仍走视频流。 */
    var entries by mutableStateOf<List<app.ailiaili.core.model.DynamicEntry>>(emptyList())
    var feedLoading by mutableStateOf(false)
    var feedError by mutableStateOf<String?>(null)
    var feedHasMore by mutableStateOf(false)
    private var feedOffset: String? = null
    private var feedTicket = 0
    private val feedSeen = mutableSetOf<String>()

    private var liveTicket = 0
    private var liveBusy = false
    private var unreadBusy = false
    private var usersPage by mutableIntStateOf(1)
    private var usersLoading = false
    /** 关注列表请求代号：刷新作废在途翻页，防旧页拼进新列表后跳页。 */
    private var usersTicket = 0
    private var offset: String? = null
    private var upPage = 1
    private var selfMid = 0L
    private var ticket = 0
    private val seen = mutableSetOf<String>()

    fun loadFeedEntries(reset: Boolean) {
        if (!activeAccount()) return
        if (!reset && (!feedHasMore || feedLoading)) return
        val current = if (reset) ++feedTicket else feedTicket
        feedLoading = true
        feedError = null
        if (reset) {
            feedOffset = null
            feedSeen.clear()
            feedHasMore = false
        }
        viewModelScope.launch {
            val result = repo.dynamicFeed(if (reset) null else feedOffset)
            if (current != feedTicket) return@launch
            feedLoading = false
            if (!activeAccount()) return@launch
            result.onSuccess { page ->
                val previous = feedOffset
                feedOffset = page.nextOffset
                val fresh = page.entries.filter { feedSeen.add(it.id) }
                entries = if (reset) fresh else entries + fresh
                feedHasMore = page.hasMore && !page.nextOffset.isNullOrBlank() && page.nextOffset != previous
                // 视频投稿部分继续喂未读角标与最近更新排序。
                val videos = entries.mapNotNull { it.video }
                updateUnread(videos)
                updateUserActivity(videos)
            }.onFailure {
                feedError = it.message ?: "动态加载失败"
            }
        }
    }

    fun refresh() {
        if (!activeAccount()) {
            users = emptyList()
            items = emptyList()
            liveNow = emptyList()
            unread = emptyMap()
            error = "请先登录后查看动态"
            return
        }
        viewModelScope.launch {
            val mid = repo.session.value.dedeUserId?.toLongOrNull()
                ?: repo.userState().getOrNull()?.mid
                ?: 0L
            if (!activeAccount()) return@launch
            if (mid <= 0) {
                error = "请先登录后查看动态"
                return@launch
            }
            selfMid = mid
            refreshLive()
            val usersTicketNow = ++usersTicket
            repo.followings(mid, 1).onSuccess { page ->
                if (usersTicketNow != usersTicket || !activeAccount()) return@onSuccess
                users = page.items
                usersPage = 1
                usersHasMore = page.hasMore
                if (selected != null && page.items.none { it.mid == selected?.mid }) selected = null
                sortUsers()
            }
            if (!activeAccount() || usersTicketNow != usersTicket) return@launch
            if (selected == null) loadFeedEntries(reset = true) else loadFeed(reset = true)
        }
    }

    /**
     * 进入动态页。页面实例是长期缓存的：从别的页面切回来时不能只靠首次加载，
     * 否则关注直播看板和未读角标会永远停在「第一次进动态页」那一刻。
     * 已加载过就只做两次轻量刷新，不动右栏列表和滚动位置。
     */
    fun onEnter() {
        if (!activeAccount()) {
            refresh()
            return
        }
        if (refreshOnReturn || users.isEmpty()) {
            refreshOnReturn = false
            refresh()
            return
        }
        refreshLive(showLoading = liveNow.isEmpty())
        refreshUnreadBadges()
    }

    /**
     * 关注直播看板。与动态流并行加载，失败静默：看板是锦上添花，
     * 不能因为它给整页报错。
     *
     * showLoading=false 用于后台轮询：没人在播时不要让空态文案每分钟闪一下。
     * liveBusy 挡住定时器与人工刷新撞车，避免两路结果先后覆盖。
     */
    fun refreshLive(showLoading: Boolean = true) {
        if (liveBusy) return
        val current = ++liveTicket
        liveBusy = true
        if (showLoading) liveLoading = true
        viewModelScope.launch {
            val result = repo.followingLive()
            liveBusy = false
            if (current != liveTicket) return@launch
            liveLoading = false
            if (!activeAccount()) return@launch
            // 失败保留上一次列表：主播下播后接口返回空列表会正常覆盖，
            // 网络抖动则不该把看板清空。
            result.onSuccess { liveNow = it }
        }
    }

    /**
     * 只刷新左栏未读角标，不动右栏列表。
     *
     * 不能复用 loadFeed：那会清空列表并弹整页 loading，用户只是切回来瞄一眼角标，
     * 不该被强制回到顶部。这里单独拉第一页动态就够了。
     */
    fun refreshUnreadBadges() {
        if (unreadBusy || users.isEmpty() || selected != null) return
        if (!activeAccount()) return
        unreadBusy = true
        viewModelScope.launch {
            repo.dynamics(null).onSuccess { page ->
                if (!activeAccount()) return@onSuccess
                updateUnread(page.items)
                updateUserActivity(page.items)
            }
            unreadBusy = false
        }
    }

    fun selectAll() {
        if (selected == null) return
        selected = null
        loadFeedEntries(reset = true)
    }

    fun select(user: FollowUser) {
        if (selected?.mid == user.mid) return
        // 点开某个 UP = 已读：清角标，并把基准推到 TA 当前最新一条。
        clearUnread(user)
        selected = user
        loadFeed(reset = true)
    }

    fun loadMoreUsers() {
        if (usersLoading || !usersHasMore || selfMid <= 0) return
        val next = usersPage + 1
        val ticketNow = usersTicket
        usersLoading = true
        viewModelScope.launch {
            repo.followings(selfMid, next).onSuccess { page ->
                if (ticketNow != usersTicket || !activeAccount()) return@onSuccess
                usersPage = next
                val known = users.map { it.mid }.toSet()
                users = users + page.items.filter { it.mid !in known }
                usersHasMore = page.hasMore
                // 左栏翻出新 UP 后按已缓存的动态流补算一次角标，
                // 否则关注 30+ 人的账号往下滚出来的 UP 永远没有未读数。
                if (selected == null) updateUnread(items)
                sortUsers()
            }
            usersLoading = false
        }
    }

    fun loadMore() {
        if (selected == null) {
            loadFeedEntries(reset = false)
            return
        }
        if (loading || !hasMore) return
        loadFeed(reset = false)
    }

    private fun loadFeed(reset: Boolean) {
        val current = if (reset) ++ticket else ticket
        val up = selected
        if (!reset && !hasMore) return
        loading = true
        if (reset) {
            error = null
            items = emptyList()
            seen.clear()
            offset = null
            upPage = 1
            hasMore = false
        }
        viewModelScope.launch {
            if (up == null) {
                val result = repo.dynamics(if (reset) null else offset)
                if (current != ticket) return@launch
                loading = false
                if (!activeAccount()) return@launch
                result.onSuccess { page ->
                    val previous = offset
                    offset = page.nextOffset
                    val fresh = page.items.filter { it.bvid.isNotBlank() && seen.add(it.bvid) }
                    items = if (reset) fresh else items + fresh
                    hasMore = !page.nextOffset.isNullOrBlank() && page.nextOffset != previous
                    if (items.isEmpty()) error = "关注的 UP 最近没有视频投稿"
                    updateUnread(items)
                    updateUserActivity(items)
                }.onFailure {
                    if (items.isEmpty()) error = it.message
                    hasMore = false
                }
            } else {
                val page = if (reset) 1 else upPage
                val result = repo.spaceVideos(up.mid, page)
                if (current != ticket) return@launch
                loading = false
                if (!activeAccount()) return@launch
                result.onSuccess { got ->
                    upPage = page + 1
                    val fresh = got.items.filter { it.bvid.isNotBlank() && seen.add(it.bvid) }
                    items = if (reset) fresh else items + fresh
                    hasMore = got.hasMore
                    if (items.isEmpty()) error = "该 UP 暂时没有投稿视频"
                    clearUnread(up)
                }.onFailure {
                    if (items.isEmpty()) error = it.message
                    hasMore = false
                }
            }
        }
    }

    /**
     * 用一页动态条目刷新左栏各 UP 的未读角标。
     *
     * 规则（基准存在 [AppGraph.dynamicSeen]，本地判断、不请求接口）：
     * · 没有基准的 UP：只把 TA 当前最新一条记成基准，不打角标；
     * · 基准与最新一条相同：角标清零；
     * · 不同：角标数 = 这一页里排在基准那条之前的该 UP 投稿数
     *   （基准那条已经翻出本页时，本页所有该 UP 的条目都算新的）。
     * 本页没有出现的 UP 不动：接口只给近期条目，无从判断「没更新」。
     */
    private fun updateUnread(source: List<VideoItem>) {
        if (users.isEmpty()) return
        // 动态流按时间倒序，每个 UP 先遇到的就是最新一条。
        val byOwner = source.filter { it.ownerMid > 0 && it.bvid.isNotBlank() }.groupBy { it.ownerMid }
        val next = unread.toMutableMap()
        users.forEach { user ->
            val ordered = byOwner[user.mid] ?: return@forEach
            val top = ordered.first().bvid
            val seen = seenStore.seen(selfMid, user.mid)
            if (seen == null) {
                seenStore.put(selfMid, user.mid, top)
                next.remove(user.mid)
            } else {
                val seenIndex = ordered.indexOfFirst { it.bvid == seen }
                val count = if (seenIndex < 0) ordered.size else seenIndex
                if (count > 0) next[user.mid] = count else next.remove(user.mid)
            }
        }
        seenStore.flush()
        unread = next
    }

    /** 用动态流里的发布时间刷新每个 UP 的「最近更新」，并按它稳定排序左栏。 */
    private fun updateUserActivity(source: List<VideoItem>) {
        if (source.isEmpty()) return
        val next = userActivity.toMutableMap()
        source.forEach { item ->
            if (item.ownerMid > 0 && item.pubdate > 0) {
                next[item.ownerMid] = maxOf(next[item.ownerMid] ?: 0L, item.pubdate)
            }
        }
        userActivity = next
        sortUsers()
    }

    /**
     * 有更新时间的按时间从新到旧；时间相同的按名字；
     * 没有更新时间的排最后，并保持它们原来的相对顺序。
     */
    private fun sortUsers() {
        if (users.size < 2) return
        users = users.sortedWith(
            compareByDescending<FollowUser> { userActivity[it.mid] ?: 0L }
                .thenBy { if ((userActivity[it.mid] ?: 0L) > 0) it.name else "" },
        )
    }

    /** 点开某个 UP（只看 TA 的投稿）= 已读：清角标，并把基准推到 TA 当前最新一条。 */
    private fun clearUnread(user: FollowUser) {
        items.firstOrNull { it.ownerMid == user.mid && it.bvid.isNotBlank() }?.let {
            seenStore.put(selfMid, user.mid, it.bvid)
        }
        seenStore.flush()
        if (unread.containsKey(user.mid)) unread = unread - user.mid
    }
}

@Composable
fun DynamicRoute(
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    onPost: (app.ailiaili.core.model.DynamicEntry) -> Unit = {},
) {
    val session by AppGraph.repo.session.collectAsState()
    key(session.loggedIn, session.dedeUserId) {
        val vm = appViewModel(key = "dynamic-${session.loggedIn}-${session.dedeUserId}") { DynamicViewModel() }
        DynamicScreen(vm, session.loggedIn, onVideo, onAuthor, onLogin, onPost)
    }
}

@Composable
private fun DynamicScreen(
    vm: DynamicViewModel,
    loggedIn: Boolean,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    onPost: (app.ailiaili.core.model.DynamicEntry) -> Unit,
) {
    val manageFilters = rememberContentFilterEditor()
    app.ailiaili.core.designsystem.RegisterPageRefresh(vm::refresh)
    val navBottom = shellBottomClearance()
    val haptic = LocalHapticFeedback.current
    val userRow = rememberLazyListState()
    // 宽屏左栏是 LazyColumn、窄屏是 LazyRow，翻页监听必须两个都盯：
    // 只盯窄屏的话，宽屏关注列表永远只有第一页。
    val userColumn = androidx.compose.foundation.lazy.rememberLazyListState()
    var userQuery by remember { mutableStateOf("") }
    var feedQuery by rememberSaveable { mutableStateOf("") }
    val query = feedQuery.trim()
    LaunchedEffect(loggedIn) { vm.onEnter() }
    // 看板每分钟刷新一次；未读角标慢一拍（每 2 分钟），避免多打一次动态接口。
    // 切到别的页面时 DynamicRoute 离开组合，协程自动取消，不会在后台空转。
    LaunchedEffect(loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        var tick = 0
        while (true) {
            delay(60_000)
            tick++
            vm.refreshLive(showLoading = false)
            if (tick % 2 == 0) vm.refreshUnreadBadges()
        }
    }
    LaunchedEffect(userRow, userColumn, vm.users.size, vm.usersHasMore) {
        snapshotFlow {
            val rowLast = userRow.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val colLast = userColumn.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            maxOf(rowLast, colLast)
        }.collect { last ->
            val total = maxOf(userRow.layoutInfo.totalItemsCount, userColumn.layoutInfo.totalItemsCount)
            if (total > 0 && last >= total - 3) vm.loadMoreUsers()
        }
    }
    Column(Modifier.fillMaxSize()) {
        AliStagePageHeader("动态") {
            if (loggedIn) AliStageIconButton(Icons.Filled.Refresh, "刷新", vm::refresh)
        }
        if (!loggedIn) {
            Box(
                Modifier.fillMaxSize().padding(start = 14.dp, top = 16.dp, end = 14.dp, bottom = navBottom),
                contentAlignment = Alignment.TopCenter,
            ) {
                AliStagePanel(Modifier.widthIn(max = 540.dp).fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.List, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("关注动态", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "登录后查看关注作者的视频、动态和直播。",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    BiliPrimaryButton(onClick = onLogin, modifier = Modifier.align(Alignment.End).padding(top = 14.dp)) {
                        Text("登录哔哩哔哩")
                    }
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 720.dp && vm.users.isNotEmpty()
            Row(Modifier.fillMaxSize()) {
            if (wide) {
                val userListState = userColumn
                LazyColumn(
                    state = userListState,
                    modifier = Modifier
                        .width(232.dp)
                        .fillMaxHeight()
                        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = navBottom)
                        .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .smoothWheelScroll(userListState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                ) {
                    item(key = "user-search") {
                        Text(
                            "关注的 UP 主", Modifier.padding(start = 12.dp, top = 12.dp),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        )
                        BiliSearchField(
                            value = userQuery,
                            onValueChange = { userQuery = it },
                            onSearch = null,
                            placeholder = "搜索已关注的 UP",
                            accessibilityLabel = "搜索已关注的 UP",
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                    item(key = "all-users") {
                        UserFilterRow(
                            name = "全部动态",
                            face = null,
                            selected = vm.selected == null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                vm.selectAll()
                            },
                        )
                    }
                    val matchedUsers = vm.users.filter {
                        userQuery.isBlank() || it.name.contains(userQuery.trim(), ignoreCase = true)
                    }
                    if (matchedUsers.isEmpty() && userQuery.isNotBlank()) {
                        item(key = "user-no-match") {
                            Text(
                                "没有匹配的 UP",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    items(matchedUsers, key = { it.mid }) { user ->
                        UserFilterRow(
                            name = user.name,
                            face = user.face,
                            selected = vm.selected?.mid == user.mid,
                            newCount = vm.unread[user.mid] ?: 0,
                            lastUpdate = vm.userActivity[user.mid] ?: 0,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                vm.select(user)
                            },
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
            val shownLive = app.ailiaili.core.designsystem.rememberFilteredVideos(vm.liveNow)
            LiveBoard(
                liveNow = shownLive,
                loading = vm.liveLoading,
                open = vm.liveOpen,
                onToggle = { vm.liveOpen = !vm.liveOpen },
                onVideo = onVideo,
            )
            if (!wide && (vm.users.isNotEmpty() || vm.selected != null)) {
                LazyRow(
                    state = userRow,
                    modifier = Modifier.selectableGroup(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    item(key = "all") {
                        FollowingAvatar("全部关注", "", vm.selected == null, 0, vm::selectAll)
                    }
                    items(vm.users, key = { it.mid }) { user ->
                        FollowingAvatar(
                            user.name, user.face, vm.selected?.mid == user.mid, vm.unread[user.mid] ?: 0,
                        ) { vm.select(user) }
                    }
                }
            }
            vm.selected?.let { picked ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${picked.name} 的视频", Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    androidx.compose.material3.TextButton(onClick = {
                        onAuthor(VideoItem(ownerMid = picked.mid, author = picked.name))
                    }) { Text("主页") }
                }
            }
            BiliSearchField(
                value = feedQuery,
                onValueChange = { feedQuery = it },
                onSearch = null,
                placeholder = "搜索当前动态",
                accessibilityLabel = "搜索当前动态",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
            if (vm.selected == null) {
                var videoOnly by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                AliStageTabs(
                    labels = listOf("全部动态", "只看视频"),
                    selected = if (videoOnly) 1 else 0,
                    onSelect = { videoOnly = it == 1 },
                    modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().padding(horizontal = 12.dp),
                )
                val source = remember(vm.entries, videoOnly, query) {
                    val matching = if (query.isEmpty()) vm.entries else vm.entries.filter { it.matchesSearch(query) }
                    if (videoOnly) {
                        matching.filter { it.video != null }
                            .sortedWith(compareByDescending<app.ailiaili.core.model.DynamicEntry> {
                                it.video?.pubdate?.takeIf { timestamp -> timestamp > 0 } ?: it.pubTs
                            }.thenBy { it.forwarded })
                            .distinctBy { it.video?.bvid }
                    } else {
                        matching
                    }
                }
                val shownEntries = app.ailiaili.core.designsystem.rememberFilteredEntries(source) { entryAllowed(it) }
                val feedBlocked = query.isEmpty() && source.isNotEmpty() && shownEntries.isEmpty() && ContentFilter.active
                val emptyPage = query.isEmpty() && source.isEmpty() && vm.feedHasMore &&
                    !vm.feedLoading && vm.feedError == null
                FilterAutoLoad(
                    shownEmpty = query.isEmpty() && shownEntries.isEmpty(),
                    hasMore = vm.feedHasMore && vm.feedError == null,
                    loading = vm.feedLoading,
                    onLoadMore = vm::loadMore,
                )
                PullToRefreshBox(
                    isRefreshing = vm.feedLoading && !vm.feedHasMore && vm.entries.isNotEmpty(),
                    onRefresh = vm::refresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LoadBox(
                        vm.feedLoading,
                        vm.feedError,
                        shownEntries.isEmpty() && !feedBlocked && !emptyPage,
                        when {
                            query.isNotEmpty() -> "当前列表没有匹配的内容"
                            videoOnly -> "关注的 UP 还没有新视频"
                            else -> "关注的 UP 还没有新动态"
                        },
                        if (vm.feedHasMore) vm::loadMore else vm::refresh,
                    ) {
                        if (feedBlocked && vm.feedError != null) {
                            BiliPaginationFooter(vm.feedLoading, vm.feedError, if (vm.feedHasMore) vm::loadMore else vm::refresh)
                        } else if (emptyPage) {
                            BiliEmptyState(
                                title = if (videoOnly) "本页没有视频动态" else "本页没有动态",
                                action = { BiliPaginationFooter(false, null, vm::loadMore) },
                            )
                        } else if (feedBlocked) {
                            BiliEmptyState(
                                title = "本页没有符合筛选条件的内容",
                                message = ContentFilter.summary(),
                                icon = Icons.Filled.FilterList,
                                modifier = Modifier.fillMaxSize(),
                                action = {
                                    androidx.compose.material3.TextButton(onClick = manageFilters) { Text("调整内容筛选") }
                                    if (vm.feedHasMore) BiliPaginationFooter(vm.feedLoading, vm.feedError, vm::loadMore)
                                },
                            )
                        } else {
                            val gridState = key(videoOnly) {
                                androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                            }
                            if (vm.feedHasMore && vm.feedError == null && query.isEmpty()) {
                                androidx.compose.runtime.LaunchedEffect(gridState, shownEntries.size) {
                                    androidx.compose.runtime.snapshotFlow {
                                        gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                    }.collect { last ->
                                        if (shownEntries.isNotEmpty() && last >= shownEntries.size - 4) vm.loadMore()
                                    }
                                }
                            }
                            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(310.dp),
                                state = gridState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .smoothWheelScroll(
                                        gridState,
                                        app.ailiaili.core.designsystem.LocalWheelSpeed.current,
                                    ),
                                contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 16.dp + navBottom),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                gridItems(shownEntries, key = { it.id }) { entry ->
                                    DynamicEntryCard(
                                        entry = entry,
                                        onVideo = onVideo,
                                        onAuthor = onAuthor,
                                        onPost = onPost,
                                        modifier = Modifier.withItemMotion { animateItem() },
                                    )
                                }
                                if (vm.feedError != null && query.isEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        BiliPaginationFooter(vm.feedLoading, vm.feedError, if (vm.feedHasMore) vm::loadMore else vm::refresh)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
            val visible = app.ailiaili.core.designsystem.rememberFilteredVideos(vm.items)
            val shown = remember(visible, query) {
                if (query.isEmpty()) visible else visible.filter { it.matchesSearch(query) }
            }
            val blockedOut = query.isEmpty() && vm.items.isNotEmpty() && shown.isEmpty() && ContentFilter.active
            FilterAutoLoad(
                shownEmpty = blockedOut,
                hasMore = vm.hasMore,
                loading = vm.loading,
                onLoadMore = vm::loadMore,
            )
            PullToRefreshBox(
                isRefreshing = vm.loading && vm.items.isNotEmpty(),
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LoadBox(
                    vm.loading, vm.error, shown.isEmpty() && !blockedOut,
                    if (query.isEmpty()) "关注的 UP 还没有新动态" else "当前列表没有匹配的内容",
                    vm::refresh,
                ) {
                    if (blockedOut) {
                        BiliEmptyState(
                            title = "本页没有符合筛选条件的内容",
                            message = ContentFilter.summary(),
                            icon = Icons.Filled.FilterList,
                            modifier = Modifier.fillMaxSize(),
                            action = {
                                androidx.compose.material3.TextButton(onClick = manageFilters) { Text("调整内容筛选") }
                                if (vm.hasMore) BiliPaginationFooter(vm.loading, vm.error, vm::loadMore)
                            },
                        )
                    } else VideoGrid(
                        shown,
                        onVideo,
                        onAuthor,
                        onLoadMore = if (vm.hasMore && query.isEmpty()) vm::loadMore else null,
                        contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 16.dp + navBottom),
                    )
                }
            }
            }
            }
            }
            }
        }
    }
}

@Composable
private fun FollowingAvatar(name: String, face: String, selected: Boolean, unread: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Column(
        Modifier.width(70.dp).heightIn(min = 74.dp).clip(RoundedCornerShape(10.dp))
            .selectable(selected, role = Role.Tab) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            Box(
                Modifier.size(43.dp).border(2.dp, if (selected) colors.primary else colors.outlineVariant, CircleShape)
                    .padding(3.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (face.isBlank()) {
                    Icon(Icons.Filled.Person, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                } else {
                    AsyncImage(
                        app.ailiaili.core.model.cdnThumb(face, 90), null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    )
                }
            }
            if (unread > 0) {
                BiliBadge(
                    text = if (unread > 99) "99+" else unread.toString(),
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp),
                    style = BiliBadgeStyle.Solid,
                )
            }
        }
        Text(
            name, color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun UserFilterRow(
    name: String,
    face: String?,
    selected: Boolean,
    newCount: Int = 0,
    lastUpdate: Long = 0,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else Color.Transparent,
        contentColor = if (selected) accent else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (newCount > 0) {
                Box(
                    Modifier
                        .padding(end = 6.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                )
            }
            Box {
                if (face.isNullOrBlank()) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.List,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    AsyncImage(
                        model = app.ailiaili.core.model.cdnThumb(face, 72),
                        contentDescription = name,
                        modifier = Modifier.size(30.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
                if (newCount > 0) {
                    BiliBadge(
                        text = if (newCount > 99) "99+" else newCount.toString(),
                        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp),
                        style = BiliBadgeStyle.Solid,
                    )
                }
            }
            Text(
                text = name,
                modifier = Modifier.padding(start = 10.dp).weight(1f),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (lastUpdate > 0) {
                Text(
                    formatRelativeTime(lastUpdate),
                    modifier = Modifier.padding(start = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LiveBoard(
    liveNow: List<VideoItem>,
    loading: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    onVideo: (VideoItem) -> Unit,
) {
    // 解析已保留全部状态：直播中在前，未开播/轮播垫后（灰态展示）。
    val living = liveNow.filter { it.liveStatus == 1 }
    val offline = liveNow.filter { it.liveStatus != 1 }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "关注直播",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (living.isNotEmpty()) {
                Text(
                    " · ${living.size} 人在播",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (open) "收起" else "展开",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp,
            )
        }
        if (open) {
            if (loading && liveNow.isEmpty()) {
                Text(
                    "正在查询关注主播…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            } else if (liveNow.isEmpty()) {
                Text(
                    "还没有关注的主播",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            } else {
                if (living.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        items(living, key = { it.roomId }) { item ->
                            LiveCard(item, onClick = { onVideo(item) })
                        }
                    }
                } else {
                    Text(
                        "关注的主播暂时都没有在直播",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                if (offline.isNotEmpty()) {
                    Text(
                        "未开播 · ${offline.size}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        items(offline, key = { it.roomId }) { item ->
                            OfflineLiveChip(item)
                        }
                    }
                }
            }
        }
    }
}

/** 未开播主播：小头像+名字灰态条；点击仍进直播间（可看简介/回放态）。 */
@Composable
private fun OfflineLiveChip(item: VideoItem) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AsyncImage(
            model = app.ailiaili.core.model.cdnThumb(item.cover, 48),
            contentDescription = null,
            modifier = Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape),
            contentScale = ContentScale.Crop,
        )
        Text(
            item.author.ifBlank { "主播" },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 96.dp),
        )
    }
}

@Composable
private fun LiveCard(item: VideoItem, onClick: () -> Unit) {
    Column(
        Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = app.ailiaili.core.model.cdnThumb(item.cover, 480, 250),
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            BiliBadge(
                text = "直播中",
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                tone = BiliBadgeTone.Dark,
                style = BiliBadgeStyle.Solid,
            )
        }
        Text(
            text = item.title.ifBlank { "直播" },
            modifier = Modifier.padding(top = 4.dp),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MetaRow(
            items = listOfNotNull(
                item.author.takeIf { it.isNotBlank() }?.let {
                    MetaSpec(Icons.Filled.Person, it, MetricTone.Neutral)
                },
                formatCount(item.viewCount).takeIf { it.isNotBlank() }?.let {
                    MetaSpec(Icons.Filled.Visibility, it, MetricTone.Online)
                },
            ),
            maxItems = 2,
        )
    }
}
