package app.ailiaili.feature.dynamic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DynamicRoute(
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    onPost: (DynamicEntry) -> Unit = {},
    visible: Boolean = true,
    onPlayAll: (List<VideoItem>) -> Unit = {},
) {
    val session by AppGraph.repo.session.collectAsState()
    key(session.accountKey) {
        val vm = appViewModel(key = "dynamic-${session.accountKey}") { DynamicViewModel() }
        DynamicScreen(vm, session.loggedIn, onVideo, onAuthor, onLogin, onPost, visible, onPlayAll)
    }
}

@Composable
internal fun DynamicScreen(
    vm: DynamicViewModel,
    loggedIn: Boolean,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onLogin: () -> Unit,
    onPost: (DynamicEntry) -> Unit,
    visible: Boolean,
    onPlayAll: (List<VideoItem>) -> Unit,
) {
    val manageFilters = rememberContentFilterEditor()
    if (visible) RegisterPageRefresh(vm::refresh)
    val bottom = shellBottomClearance()
    LaunchedEffect(vm, visible, loggedIn) {
        if (!loggedIn || !visible) return@LaunchedEffect
        vm.onEnter()
        while (true) {
            delay(60_000)
            vm.refreshLive()
            delay(60_000)
            vm.refreshLive()
            vm.checkUpdates()
        }
    }
    if (!loggedIn) {
        Column {
            AliStagePageHeader("动态")
            AliStageNotice(
                title = "关注动态",
                message = "登录后查看关注作者的视频、动态和直播。",
                icon = Icons.Filled.People,
                modifier = Modifier.padding(bottom = bottom),
                actionLabel = "登录哔哩哔哩",
                onAction = onLogin,
            )
        }
        return
    }

    val home = rememberFilteredEntries(vm.home.entries, ::entryAllowed)
    val live = rememberFilteredVideos(vm.liveNow)
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var picker by rememberSaveable { mutableStateOf(false) }
    var authorQuery by rememberSaveable { mutableStateOf("") }
    val holder = rememberSaveableStateHolder()
    val selected = vm.selected
    val source = selected?.mid?.toString() ?: if (vm.starredOnly) "stars" else "all"
    val title = selected?.name ?: if (vm.starredOnly) "星标动态" else "动态"
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        val side = if (maxWidth >= 980.dp) 258.dp else 224.dp
        Column(Modifier.fillMaxSize()) {
            AliStagePageHeader(title, globalSearch = source == "all" && wide) {
                if (!wide) BiliHeaderAction(Icons.Filled.People, "关注", { picker = true }, showLabel = source == "all")
                if (selected != null) {
                    AliStageIconButton(Icons.Filled.Person, "打开 UP 主主页", {
                        onAuthor(VideoItem(ownerMid = selected.mid, author = selected.name))
                    })
                }
                if (source != "all") AliStageIconButton(Icons.Filled.Close, "返回全部关注", { vm.select() })
                AliStageIconButton(Icons.Filled.FilterList, "内容筛选", manageFilters, selected = ContentFilter.active)
                AliStageIconButton(Icons.Filled.Refresh, "刷新动态", vm::refresh)
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (wide) {
                    AliStagePanel(Modifier.width(side).fillMaxHeight().padding(bottom = bottom + 10.dp), PaddingValues(9.dp)) {
                        FollowingList(vm, home, live, authorQuery, { authorQuery = it }, visible) {}
                    }
                }
                AliStageBody(Modifier.weight(1f)) {
                    val rooms = remember(live, source, vm.stars) {
                        live.filter { (selected == null || selected.mid == it.ownerMid) && (!vm.starredOnly || it.ownerMid in vm.stars) }
                    }
                    val count = rooms.count { it.liveStatus == 1 }
                    AliStageTabs(
                        FeedTab.entries.map { if (it == FeedTab.Live && count > 0) "直播 $count" else it.label },
                        vm.tab.ordinal,
                        { vm.switchTab(FeedTab.entries[it]) },
                        modifier = Modifier.fillMaxWidth(),
                        underline = true,
                    )
                    AliTabContent(vm.tab, Modifier.weight(1f)) { tab ->
                        holder.SaveableStateProvider("$source-$tab") {
                            if (tab == FeedTab.Live) {
                                LivePane(vm, rooms, onVideo, onAuthor)
                            } else {
                                FeedPane(vm, tab, visible, onVideo, onAuthor, onPost, onPlayAll) { keys ->
                                    vm.mark(keys, true)
                                    scope.launch {
                                        host.currentSnackbarData?.dismiss()
                                        if (host.offerUndo("已将 ${keys.size} 条动态标为已读")) vm.mark(keys, false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 10.dp))
        if (picker && !wide) {
            AliStageSheet({ picker = false }) {
                Column(Modifier.fillMaxWidth().fillMaxHeight(.82f).padding(horizontal = 14.dp)) {
                    FollowingList(vm, home, live, authorQuery, { authorQuery = it }, visible) { picker = false }
                }
            }
        }
    }
}

@Composable
private fun FollowingList(
    vm: DynamicViewModel,
    home: List<DynamicEntry>,
    live: List<VideoItem>,
    query: String,
    onQuery: (String) -> Unit,
    visible: Boolean,
    close: () -> Unit,
) {
    val state = rememberLazyListState()
    val recent = remember(home) { home.groupBy { it.authorMid }.mapValues { (_, rows) -> rows.maxOf { it.pubTs } } }
    val unread = remember(home, vm.read) { home.filter { it.readKey !in vm.read }.groupingBy { it.authorMid }.eachCount() }
    val rooms = remember(live) { live.filter { it.liveStatus == 1 }.associateBy { it.ownerMid } }
    val authors = remember(vm.users, recent, vm.stars, query, vm.selected, home) {
        val fromFeed = home.map { FollowUser(it.authorMid, it.authorName, it.authorFace) }
        (vm.users + fromFeed + listOfNotNull(vm.selected)).distinctBy { it.mid }
            .filter { it.mid > 0 && (it.name.contains(query.trim(), true) || it.mid.toString().contains(query.trim())) }
            .sortedWith(compareByDescending<FollowUser> { it.mid in vm.stars }.thenByDescending { recent[it.mid] ?: 0L })
    }
    val first = authors.firstOrNull()?.mid
    var previous by remember { mutableStateOf(query to first) }
    val atStart by remember(state) { derivedStateOf { !state.canScrollBackward } }
    if (previous != (query to first)) {
        val returnToStart = previous.first != query || atStart
        SideEffect {
            previous = query to first
            if (returnToStart) state.requestScrollToItem(0)
        }
    }
    LaunchedEffect(visible, state, query, vm.users.size, authors.size, vm.usersHasMore, vm.usersError) {
        if (!visible || query.isNotBlank() || !vm.usersHasMore || vm.usersError != null) return@LaunchedEffect
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { if (it >= authors.size - 3) vm.loadMoreUsers() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BiliSearchField(query, onQuery, null, "查找关注的人", Modifier.fillMaxWidth(), accessibilityLabel = "搜索 UP 主或 UID")
        FollowingScope("全部关注", Icons.Filled.People, vm.selected == null && !vm.starredOnly, unread.values.sum()) {
            vm.select()
            close()
        }
        FollowingScope("星标动态", Icons.Filled.Star, vm.starredOnly, unread.filterKeys { it in vm.stars }.values.sum()) {
            vm.select(starred = true)
            close()
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).smoothWheelScroll(state, LocalWheelSpeed.current),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(authors, key = { it.mid }) { author ->
                val star = author.mid in vm.stars
                val selected = vm.selected?.mid == author.mid
                val playing = author.mid in rooms
                val time = recent[author.mid]?.takeIf { it > 0 }?.let { formatRelativeTime(it) }
                val colors = MaterialTheme.colorScheme
                val interaction = remember { MutableInteractionSource() }
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .background(if (selected) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .aliControlFeedback(interaction)
                        .clickable(interaction, null, role = Role.Button) { vm.select(author); close() }
                        .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FeedAvatar(author.name, author.face)
                    Column(Modifier.weight(1f)) {
                        Text(author.name, color = if (selected) colors.onPrimaryContainer else colors.onSurface, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val caption = listOfNotNull(
                            if (playing) "直播中" else time,
                            unread[author.mid]?.let { "$it 未读" },
                        ).joinToString(" · ")
                        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.labelSmall,
                            color = if (playing) colors.primary else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    AliStageIconButton(if (star) Icons.Filled.Star else Icons.Filled.StarBorder,
                        (if (star) "取消星标" else "星标") + " · ${author.name}", { vm.toggleStar(author.mid) })
                }
            }
            if (authors.isEmpty() && !vm.usersLoading && vm.usersError == null) {
                item { Text(if (query.isBlank()) "暂无关注" else "已加载的关注中没有匹配项", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall) }
            }
            if (vm.usersLoading || vm.usersError != null || vm.usersHasMore) {
                item { BiliPaginationFooter(vm.usersLoading, vm.usersError, vm::loadMoreUsers, retryLabel = "重试") }
            }
        }
    }
}

@Composable
private fun FollowingScope(title: String, icon: ImageVector, active: Boolean, count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink = if (active) colors.onPrimaryContainer else colors.onSurface
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(if (active) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .aliControlFeedback(interaction).clickable(interaction, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = ink)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = ink, fontWeight = FontWeight.SemiBold)
        if (count > 0) Text("$count 未读", style = MaterialTheme.typography.labelSmall, color = ink)
    }
}

@Composable
internal fun FeedAvatar(name: String, url: String, modifier: Modifier = Modifier) {
    Box(modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        if (url.isBlank()) {
            Text(name.take(1), color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge)
        } else {
            AsyncImage(cdnThumb(url, 96), name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
