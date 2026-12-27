package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import kotlinx.coroutines.isActive

@Composable
fun FavVideosRoute(
    mediaId: Long, title: String, onBack: () -> Unit, onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit, onLogin: () -> Unit, onPlayAll: (List<VideoItem>) -> Unit,
    visible: Boolean,
) {
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn(title, "登录后查看这个收藏夹。", Icons.Filled.Folder, onBack, onLogin)
        return
    }
    val vm = pageViewModel("fav-$mediaId") { FavoriteVideosViewModel(mediaId) }
    val settings by AppGraph.repo.settings.collectAsState()
    if (visible) RegisterPageRefresh { vm.load(refresh = true) }
    Column(Modifier.fillMaxSize().padding(bottom = shellBottomClearance())) {
        AliStagePageHeader("收藏夹", onBack = onBack) {
            AliStageIconButton(Icons.Filled.Refresh, "刷新", { vm.load(refresh = true) }, enabled = !vm.loading)
        }
        AliStageBody(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            key(vm) {
                FavoriteContent(
                    FavFolder(mediaId, title, 0), vm, LocalWindowForm.current.useRail, settings.favoriteGrid,
                    visible, onVideo, onAuthor, onPlayAll,
                    toggleGrid = { AppGraph.repo.updateSettings { it.copy(favoriteGrid = !it.favoriteGrid) } },
                )
            }
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun FavoriteContent(
    folder: FavFolder, vm: FavoriteVideosViewModel, wide: Boolean, grid: Boolean, visible: Boolean,
    onVideo: (VideoItem) -> Unit, onAuthor: (VideoItem) -> Unit, onPlayAll: (List<VideoItem>) -> Unit,
    toggleGrid: () -> Unit, pinned: Boolean = false, onPin: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null, onChanged: () -> Unit = {}, refreshKey: Int = 0,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val padding = PaddingValues(vertical = 6.dp, horizontal = 4.dp)
    val columns = if (grid) videoGridColumns(constraints.maxWidth, padding, wide) else 1
    val filter = rememberVideoFilter()
    LaunchedEffect(vm, visible, refreshKey) {
        if (visible) vm.layout(columns, filter, refresh = true)
    }
    LaunchedEffect(vm, columns, filter) { if (visible) vm.layout(columns, filter) }
    val manageFilters = rememberContentFilterEditor()
    val current = vm.query.trim() == vm.appliedQuery
    val shown = if (current) vm.items else emptyList()
    val ready = current && !vm.loading && !vm.mutating
    var editing by remember { mutableStateOf(false) }
    var picked by remember(vm.page, vm.query) { mutableStateOf(emptySet<String>()) }
    val selection = shown.filter { it.stableKey in picked }
    var removing by remember { mutableStateOf(emptyList<VideoItem>()) }
    var shuffle by remember { mutableStateOf<Boolean?>(null) }
    var menu by remember { mutableStateOf(false) }
    val title = folder.title.ifBlank { "收藏夹" }
    fun activate(item: VideoItem) {
        if (!editing) onVideo(item)
        else picked = if (item.stableKey in picked) picked - item.stableKey else picked + item.stableKey
    }
    val removeMenu: (@Composable (VideoItem, () -> Unit) -> Unit)? = if (onPin == null || editing) null else ({ item, close ->
        if (item.aid > 0) BiliMenuItem(text = "移出收藏夹", enabled = ready,
            onClick = { close(); removing = listOf(item) })
    })
    fun finish() {
        editing = false
        picked = emptySet()
    }
    BackHandler(enabled = visible && (editing || shuffle != null || vm.query.isNotEmpty())) {
        when {
            shuffle != null -> shuffle = null
            editing -> finish()
            else -> vm.search("")
        }
    }
    LaunchedEffect(shuffle, visible, vm.query) {
        val random = shuffle ?: return@LaunchedEffect
        if (visible) {
            val result = vm.playableQueue()
            if (!isActive) return@LaunchedEffect
            result.onSuccess {
                if (it.isEmpty()) QuickActions.showToast("没有可播放的视频")
                else onPlayAll(if (random) it.shuffled() else it)
            }.onFailure { QuickActions.showToast(it.message ?: "播放队列加载失败") }
        }
        shuffle = null
    }
    StageOverlay(removing.takeIf { it.isNotEmpty() }) { targets ->
        val subject = targets.singleOrNull()?.let { "「${it.title}」" } ?: "选中的 ${targets.size} 个视频"
        AliStageDialog(
            onDismissRequest = { removing = emptyList() },
            heading = "移出收藏夹？",
            text = { Text("将${subject}从「$title」移出。其他收藏夹不受影响。") },
            secondary = StageAction("取消") { removing = emptyList() },
            primary = StageAction("确认移出", enabled = ready, destructive = true) {
                val ids = targets.map { it.aid }.distinct()
                removing = emptyList()
                vm.remove(ids) {
                    finish()
                    onChanged()
                    QuickActions.showToast("已从「$title」移出 ${ids.size} 个视频")
                }
            },
        )
    }
    Column(Modifier.fillMaxSize().testTag("favorite-content")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (onPin != null) Text("${folder.count} 个视频" + if (folder.privateFolder) " · 私密" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                editing -> BiliTextButton({ finish() }) { Text("完成") }
                shuffle != null -> {
                    BiliBusyIndicator(Modifier.size(18.dp))
                    AliStageIconButton(Icons.Filled.Close, "取消准备播放", { shuffle = null })
                }
                else -> {
                    val playable = ready && vm.items.isNotEmpty()
                    BiliHeaderAction(Icons.Filled.PlayArrow, if (vm.query.isBlank()) "播放全部" else "播放搜索结果",
                        { shuffle = false }, enabled = playable, showLabel = wide)
                    if (wide) AliStageIconButton(Icons.Filled.Shuffle, "随机播放", { shuffle = true }, enabled = playable)
                    AliStageIconButton(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        if (grid) "切换列表" else "切换封面", toggleGrid)
                    if (wide && onPin != null) AliStageIconButton(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        if (pinned) "取消置顶" else "置顶收藏夹", onPin, selected = pinned)
                    if (wide) BiliHeaderAction(Icons.Filled.Checklist, "多选", { editing = true },
                        enabled = ready && shown.isNotEmpty(), showLabel = true, tonal = false)
                    if (!wide || onDelete != null) Box {
                        AliStageIconButton(Icons.Filled.MoreHoriz, "收藏夹操作", { menu = true })
                        AliStageMenu(menu, { menu = false }) {
                            if (!wide) {
                                BiliMenuItem(text = "多选", enabled = ready && shown.isNotEmpty(),
                                    onClick = { menu = false; editing = true })
                                BiliMenuItem(text = "随机播放", enabled = playable,
                                    onClick = { menu = false; shuffle = true })
                                if (onPin != null) BiliMenuItem(text = if (pinned) "取消置顶" else "置顶收藏夹",
                                    onClick = { menu = false; onPin() })
                            }
                            if (onDelete != null) BiliMenuItem(
                                text = "删除收藏夹", destructive = true,
                                enabled = !vm.mutating, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
        }
        if (!editing) {
            BiliSearchField(
                vm.query, { shuffle = null; vm.search(it) }, { shuffle = null; vm.load(1) },
                placeholder = "在「$title」中搜索视频", accessibilityLabel = "搜索整个收藏夹",
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        } else {
            val all = shown.isNotEmpty() && selection.size == shown.size
            val length = selection.sumOf { it.durationSec.coerceAtLeast(0).toLong() }
            FlowRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                LibraryChip(Icons.Filled.DoneAll, if (all) "取消全选" else "全选本页",
                    { picked = if (all) emptySet() else shown.mapTo(mutableSetOf()) { it.stableKey } })
                Text("已选 ${selection.size}" + if (length > 0) " · ${formatClock(length * 1000)}" else "",
                    style = MaterialTheme.typography.labelMedium)
                LibraryChip(Icons.Filled.PlayArrow, "播放所选", { onPlayAll(selection) }, enabled = selection.isNotEmpty())
                if (onPin != null) LibraryChip(Icons.Filled.Delete, "移出", { removing = selection },
                    enabled = ready && selection.isNotEmpty() && selection.all { it.aid > 0 }, danger = true)
            }
        }
        if (current && vm.incomplete) {
            BiliTextButton({ vm.load(vm.page) }) {
                Text(if (vm.error == null) "继续查找符合条件的视频" else "部分视频加载失败，点此重试")
            }
        } else if (current && vm.items.isNotEmpty() && vm.error != null) {
            BiliTextButton({ vm.load(vm.requestedPage) }) { Text("第 ${vm.requestedPage} 页加载失败，点此重试") }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(vm.page, vm.appliedQuery) {
                val list = rememberLazyListState()
                val covers = rememberLazyGridState()
                LoadBox(vm.loading, vm.error, !current || (vm.items.isEmpty() && (!vm.filtered || vm.error != null) && !vm.incomplete),
                    if (vm.query.isBlank()) "这个收藏夹是空的" else "没有匹配的视频",
                    { vm.load(vm.requestedPage) }, onRefresh = { vm.load(refresh = true) },
                    refreshEnabled = !editing && !vm.mutating) {
                    if (!grid && shown.isNotEmpty()) PrefetchVideoRows(shown, list, if (wide) 122.dp else 92.dp, canPlay = !editing)
                    when {
                        shown.isEmpty() -> FilteredEmptyState(manageFilters)
                        grid -> VideoGrid(shown, ::activate, onAuthor, state = covers,
                            selection = if (editing) picked else null, extraMenuItems = removeMenu,
                            compact = wide, contentPadding = padding, modifier = Modifier.testTag("favorite-grid"))
                        else -> StageLazyColumn(
                            state = list, modifier = Modifier.fillMaxSize().testTag("favorite-videos")
                                .smoothWheelScroll(list, LocalWheelSpeed.current), contentPadding = PaddingValues(bottom = 8.dp),
                        ) {
                            items(shown, key = { it.stableKey }) { item ->
                                VideoListRow(
                                    title = item.title, cover = item.cover, badge = item.durationText,
                                    playback = item,
                                    coverPlaceholder = false, coverWidth = if (wide) 122.dp else 92.dp,
                                    author = item.author, ownerMid = item.ownerMid, aid = item.aid,
                                    checked = if (editing) item.stableKey in picked else null,
                                    onClick = { activate(item) },
                                    extraMenuItems = if (removeMenu == null) null else ({ close -> removeMenu(item, close) }),
                                    meta = {
                                        if (item.author.isNotBlank()) Text(item.author, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    panel = true,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (current && (vm.page > 1 || vm.hasMore || vm.totalPages > 1)) {
            FavoritePageNavigation(vm.page, vm.totalPages, vm.hasMore && !vm.incomplete, ready && shuffle == null) { vm.load(it) }
        }
    }
}
