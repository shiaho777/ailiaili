package app.ailiaili.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.pinnedFirst
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class FavoriteDirectory : ViewModel() {
    var folders by mutableStateOf(emptyList<FavFolder>())
        private set
    var selectedId by mutableStateOf<Long?>(null)
        private set
    var query by mutableStateOf("")

    fun select(folder: FavFolder) {
        selectedId = folder.id
        if (folders.none { it.id == folder.id }) folders = folders + folder
    }

    fun update(rows: List<FavFolder>, pins: List<Long>) {
        folders = rows.distinctBy { it.id }
        if (folders.none { it.id == selectedId }) {
            val sorted = folders.pinnedFirst(pins)
            selectedId = (sorted.firstOrNull { it.id in pins || it.count > 0 } ?: sorted.firstOrNull())?.id
        }
    }
}

@Composable
private fun favoriteDirectory() = accountViewModel("favorite-directory") { FavoriteDirectory() }

@Composable
fun rememberOpenFavoriteFolder(open: () -> Unit): (FavFolder) -> Unit {
    val directory = favoriteDirectory()
    return { folder ->
        directory.query = ""
        directory.select(folder)
        open()
    }
}

@Composable
fun FavoritesRoute(
    onBack: () -> Unit, onVideo: (VideoItem) -> Unit, onAuthor: (VideoItem) -> Unit, onLogin: () -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit, visible: Boolean,
) {
    val session by AppGraph.repo.session.collectAsState()
    if (!session.loggedIn) {
        LibrarySignIn("收藏夹", "登录后查看收藏夹和账号里的收藏视频。", Icons.Filled.Folder, onBack, onLogin)
        return
    }
    val directory = favoriteDirectory()
    val settings by AppGraph.repo.settings.collectAsState()
    key(directory) {
        val library = remember { AppGraph.library(session.accountKey) }
        val pins by library.pinnedFolders.collectAsState()
        var attempt by remember { mutableIntStateOf(0) }
        var refreshVideos by remember { mutableIntStateOf(0) }
        var loading by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf<String?>(null) }
        var create by remember { mutableStateOf(false) }
        var deleting by remember { mutableStateOf<FavFolder?>(null) }
        var busy by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val refresh = { attempt++; refreshVideos++; Unit }
        if (visible) RegisterPageRefresh(refresh)
        LaunchedEffect(visible, attempt) {
            if (!visible) return@LaunchedEffect
            loading = true
            error = null
            val result = AppGraph.repo.favFolders()
            if (!isActive) return@LaunchedEffect
            result.onSuccess { directory.update(it, pins) }
                .onFailure { error = it.message ?: "收藏夹加载失败" }
            loading = false
        }
        if (create) CreateFavoriteFolderDialog({ create = false }) { created ->
            create = false
            directory.query = ""
            if (created != null) directory.select(created)
            attempt++
        }
        deleting?.let { folder ->
            AliStageDialog(
                onDismissRequest = { if (!busy) deleting = null },
                title = { Text("删除收藏夹？") },
                text = { Text("将删除「${folder.title}」和其中的 ${folder.count} 条收藏记录。此操作无法撤销。") },
                confirmButton = {
                    TextButton(onClick = {
                        busy = true
                        scope.launch {
                            AppGraph.repo.deleteFavFolder(folder.id).onSuccess {
                                directory.update(directory.folders.filterNot { it.id == folder.id }, pins)
                                deleting = null
                                attempt++
                                if (folder.id in pins) library.pinFolder(folder.id, false)
                            }.onFailure { QuickActions.showToast(it.message ?: "删除收藏夹失败") }
                            busy = false
                        }
                    }, enabled = !busy) { Text("删除", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton({ deleting = null }, enabled = !busy) { Text("取消") } },
            )
        }
        Column(Modifier.fillMaxSize().padding(bottom = shellBottomClearance())) {
            AliStagePageHeader("收藏夹", globalSearch = false) {
                BiliHeaderAction(Icons.Filled.CreateNewFolder, "新建收藏夹", { create = true }, showLabel = LocalWindowForm.current.useRail)
                AliStageIconButton(Icons.Filled.Refresh, "刷新收藏夹", refresh, enabled = !loading && !busy)
            }
            if (directory.folders.isNotEmpty() && error != null) {
                TextButton(refresh, Modifier.padding(horizontal = 12.dp)) { Text("目录刷新失败，点此重试") }
            }
            if (directory.folders.isEmpty() && !loading && error == null) {
                BiliEmptyState("还没有收藏夹", Modifier.fillMaxSize(), icon = Icons.Filled.Folder,
                    action = { BiliPrimaryButton({ create = true }) { Text("创建第一个收藏夹") } })
            } else LoadBox(loading && directory.folders.isEmpty(), error, directory.folders.isEmpty(), "没有收藏夹", refresh) {
                FavoriteBrowser(directory, pins) { folder, wide ->
                    val vm = accountViewModel("fav-${folder.id}") { FavoriteVideosViewModel(folder.id) }
                    FavoriteContent(
                        folder, vm, wide, settings.favoriteGrid, visible, onVideo, onAuthor, onPlayAll,
                        toggleGrid = { AppGraph.repo.updateSettings { it.copy(favoriteGrid = !it.favoriteGrid) } },
                        pinned = folder.id in pins,
                        onPin = {
                            scope.launch {
                                if (!library.pinFolder(folder.id, folder.id !in pins)) QuickActions.showToast("置顶状态保存失败")
                            }
                        },
                        onDelete = if (folder.isDefault) null else ({ deleting = folder }),
                        onChanged = { attempt++ }, refreshKey = refreshVideos,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FavoriteBrowser(
    directory: FavoriteDirectory, pins: List<Long>, content: @Composable (FavFolder, Boolean) -> Unit,
) {
    val sorted = remember(directory.folders, pins) { directory.folders.pinnedFirst(pins) }
    val current = sorted.firstOrNull { it.id == directory.selectedId } ?: sorted.firstOrNull() ?: return
    val matches = remember(sorted, directory.query) { sorted.filter { it.title.contains(directory.query.trim(), ignoreCase = true) } }
    val states = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 760.dp
        val folderWidth = (maxWidth * .27f).coerceIn(222.dp, 292.dp)
        val gap = if (wide) 14.dp else 8.dp
        val choose: (FavFolder) -> Unit = {
            directory.select(it)
            if (!wide) directory.query = ""
        }
        Row(Modifier.widthIn(max = 1460.dp).fillMaxSize().padding(start = gap, end = gap, top = 2.dp, bottom = gap),
            horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (wide) {
                AliStagePanel(Modifier.width(folderWidth).fillMaxHeight(), PaddingValues(10.dp)) {
                    BiliSearchField(directory.query, { directory.query = it }, null, "查找收藏夹", Modifier.fillMaxWidth(),
                        accessibilityLabel = "查找收藏夹")
                    val list = rememberLazyListState()
                    LaunchedEffect(matches, current.id) {
                        val index = matches.indexOfFirst { it.id == current.id }
                        if (index >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.scrollToItem(index)
                    }
                    if (matches.isEmpty()) TextButton({ directory.query = "" }) { Text("无匹配，清除搜索") }
                    LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp).testTag("folder-list")
                        .smoothWheelScroll(list, LocalWheelSpeed.current), state = list,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(matches, key = { it.id }) { folder ->
                            FolderChoice(folder, folder.id == current.id, folder.id in pins, { choose(folder) })
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!wide) FolderStrip(directory, matches, current.id, pins, choose)
                AliTabContent(current.id, Modifier.weight(1f)) { id ->
                    states.SaveableStateProvider(id) { key(id) { content(current, wide) } }
                }
            }
        }
    }
}

@Composable
private fun FolderChoice(folder: FavFolder, active: Boolean, pinned: Boolean, choose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val ink = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MaterialTheme.shapes.medium)
        .background(if (active) colors.primaryContainer else colors.surface)
        .semantics { selected = active }.biliPressScale(source, .985f).aliControlFeedback(source, leadingMark = true)
        .clickable(source, indication = null, role = Role.Button, onClick = choose).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(if (pinned) Icons.Filled.PushPin else if (active) Icons.Filled.FolderOpen else Icons.Filled.Folder,
            if (pinned) "已置顶" else null, Modifier.size(20.dp), tint = ink)
        Text(folder.title.ifBlank { "收藏夹" }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis, color = if (active) ink else colors.onSurface)
        if (folder.privateFolder) Icon(Icons.Filled.Lock, "私密", Modifier.size(14.dp), tint = ink)
        Text(folder.count.toString(), style = MaterialTheme.typography.labelMedium, color = ink)
    }
}

@Composable
private fun FolderStrip(
    directory: FavoriteDirectory, folders: List<FavFolder>, current: Long, pins: List<Long>, choose: (FavFolder) -> Unit,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    val row = rememberLazyListState()
    val showSearch = searching || directory.query.isNotEmpty()
    if (showSearch) {
        BiliSearchField(directory.query, { directory.query = it }, null, "查找收藏夹", Modifier.fillMaxWidth(),
            autoFocus = true, accessibilityLabel = "查找收藏夹")
    }
    LaunchedEffect(folders, current) {
        val index = folders.indexOfFirst { it.id == current }
        if (index >= 0 && row.layoutInfo.visibleItemsInfo.none { it.index == index }) row.scrollToItem(index)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AliStageIconButton(if (showSearch) Icons.Filled.Close else Icons.Filled.ManageSearch,
            if (showSearch) "收起目录搜索" else "查找收藏夹", {
                directory.query = ""
                searching = !showSearch
            })
        if (folders.isEmpty()) Text("没有匹配的收藏夹", style = MaterialTheme.typography.bodyMedium)
        LazyRow(Modifier.weight(1f), state = row, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(folders, key = { it.id }) { folder ->
                BiliFilterChip(folder.id == current, { searching = false; choose(folder) },
                    { Text(folder.title.ifBlank { "收藏夹" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    Modifier.widthIn(max = 190.dp),
                    leadingIcon = if (folder.id in pins) ({ Icon(Icons.Filled.PushPin, "已置顶", Modifier.size(14.dp)) }) else null)
            }
        }
    }
}
