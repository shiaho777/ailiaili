package app.ailiaili.feature.mine

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import kotlinx.coroutines.*

internal enum class MineAction { Login, Home, Dynamic }

internal enum class ProfileState { Guest, Loading, Ready, Unavailable, Expired }

internal data class MineProfile(
    val status: ProfileState,
    val user: UserState,
    val stats: NavStat? = null,
)

@Composable
fun MineRoute(
    onLogin: () -> Unit,
    onSpace: (Long) -> Unit,
    onOpenFolder: (FavFolder) -> Unit,
    onOpenDynamic: () -> Unit,
    onRelations: (Long, Boolean) -> Unit,
    onFollowedSeasons: () -> Unit,
    onResume: (ResumePlayback) -> Unit,
    onLocal: (CacheEntry) -> Unit,
    onDownloads: () -> Unit,
    onHome: () -> Unit,
) {
    val session by AppGraph.repo.session.collectAsState()
    val accounts by AppGraph.repo.accounts.collectAsState()
    val current = accounts.firstOrNull { it.uid == session.dedeUserId }
    key(session.accountKey) {
        val library = remember { AppGraph.library(session.accountKey) }
        val pins by library.pinnedFolders.collectAsState()
        val notes by library.notes.collectAsState()
        val recent by AppGraph.playbackMemory.recent.collectAsState()
        val owned = remember(recent) { recent.filter { it.accountKey == session.accountKey } }
        val visible = rememberFilteredEntries(owned) { ContentFilter.allows(it.video) }
        val marks = rememberFilteredEntries(notes) { ContentFilter.allows(it.playback.video) }
        val saved = UserState(session.loggedIn, session.dedeUserId?.toLongOrNull() ?: 0, current?.name.orEmpty(), current?.face.orEmpty())
        var profile by remember { mutableStateOf(MineProfile(if (session.loggedIn) ProfileState.Loading else ProfileState.Guest, saved)) }
        var folders by remember { mutableStateOf(emptyList<FavFolder>()) }
        var folderFailure by remember { mutableStateOf(false) }
        var fetching by remember { mutableStateOf(session.loggedIn) }
        var offline by remember { mutableStateOf(emptyList<CacheEntry>()) }
        var cacheFailure by remember { mutableStateOf(false) }
        var reading by remember { mutableStateOf(true) }
        var create by remember { mutableStateOf(false) }
        var edit by remember { mutableStateOf<TimeNote?>(null) }
        var reload by remember { mutableIntStateOf(0) }
        var updating by remember { mutableStateOf(false) }
        val refresh = { reload++; Unit }
        val scope = rememberCoroutineScope()
        val revision by AppGraph.downloads.completedRevision.collectAsState()
        val settings by AppGraph.repo.settings.collectAsState()
        RegisterPageRefresh(refresh)

        LaunchedEffect(reload, revision, settings.downloadDir) {
            reading = true
            withContext(ioDispatcher) { runCatching { AppGraph.cache.list() } }
                .onSuccess { offline = it; cacheFailure = false }
                .onFailure { cacheFailure = true }
            reading = false
        }
        LaunchedEffect(session.sessData, reload) {
            if (!session.loggedIn) return@LaunchedEffect
            updating = true
            coroutineScope {
                launch {
                    fetching = true
                    val result = AppGraph.repo.favFolderCards()
                    ensureActive()
                    folderFailure = result.isFailure
                    result.onSuccess { folders = it }
                    fetching = false
                }
                launch {
                    val state = AppGraph.repo.userState().getOrNull()
                    ensureActive()
                    if (state == null) {
                        profile = profile.copy(status = ProfileState.Unavailable)
                    } else if (!state.loggedIn) {
                        profile = MineProfile(ProfileState.Expired, saved)
                    } else {
                        profile = profile.copy(status = ProfileState.Ready, user = state)
                        AppGraph.repo.rememberCurrentAccount(state).onFailure {
                            QuickActions.showToast("账号信息保存失败，请检查存储空间")
                        }
                        val stats = AppGraph.repo.navStat().getOrNull() ?: AppGraph.repo.relationStat(state.mid)
                            .getOrNull()?.let { NavStat(it.first, it.second, -1) }
                        ensureActive()
                        if (stats != null) profile = profile.copy(stats = stats)
                    }
                }
            }
            updating = false
        }

        StageOverlayWhen(create) {
            CreateFavoriteFolderDialog(onDismiss = { create = false }) {
                create = false
                refresh()
            }
        }
        StageOverlay(edit) { TimeNoteEditor(library, it) { edit = null } }
        val shelf = remember(visible, marks, offline, folders, pins) { MineShelf(visible, marks, offline, folders, pins) }
        val action: (MineAction) -> Unit = {
            when (it) {
                MineAction.Home -> onHome()
                MineAction.Dynamic -> onOpenDynamic()
                MineAction.Login -> onLogin()
            }
        }
        Column(Modifier.fillMaxSize()) {
            AliStagePageHeader("我的", globalSearch = false) {
                if (session.loggedIn) {
                    val labels = LocalWindowForm.current.useRail
                    BiliHeaderAction(Icons.Filled.LiveTv, "我的追番", onFollowedSeasons, showLabel = labels, tonal = false)
                }
                if (updating || reading) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    BiliBusyIndicator(Modifier.size(18.dp))
                } else AliStageIconButton(Icons.Filled.Refresh, "刷新我的资料", refresh)
                AccountSwitcher(session, accounts, onLogin)
            }
            BiliRefreshBox(reload > 0 && (updating || reading), refresh, Modifier.fillMaxSize()) {
                MinePage(
                    profile, shelf, action, refresh,
                    onSpace = onSpace,
                    onRelations = { onRelations(profile.user.mid, it) },
                    onResume = onResume, onLocal = onLocal, onFolder = onOpenFolder, onCreate = { create = true },
                    onPin = { id, selected ->
                        scope.launch {
                            if (!library.pinFolder(id, selected)) QuickActions.showToast("无法保存收藏夹顺序，请重试")
                        }
                    },
                    onEdit = { edit = it },
                    loading = buildSet {
                        if (fetching) add(ShelfType.Folder)
                        if (reading) add(ShelfType.Video)
                    },
                    failed = buildSet {
                        if (folderFailure) add(ShelfType.Folder)
                        if (cacheFailure) add(ShelfType.Video)
                    },
                    transfers = { DownloadStatus(onDownloads) },
                )
            }
        }
    }
}

@Composable
internal fun MinePage(
    profile: MineProfile, shelf: MineShelf,
    action: (MineAction) -> Unit, refresh: () -> Unit, onSpace: (Long) -> Unit, onRelations: (Boolean) -> Unit,
    onResume: (ResumePlayback) -> Unit, onLocal: (CacheEntry) -> Unit, onFolder: (FavFolder) -> Unit,
    onCreate: () -> Unit, onPin: (Long, Boolean) -> Unit, onEdit: (TimeNote) -> Unit,
    loading: Set<ShelfType> = emptySet(), failed: Set<ShelfType> = emptySet(),
    transfers: @Composable () -> Unit = {},
) {
    var creatorKey by rememberSaveable { mutableStateOf<String?>(null) }
    val creator = shelf.creators.find { it.key == creatorKey }
    var pickCreator by rememberSaveable { mutableStateOf(false) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val choose: (String?) -> Unit = {
        creatorKey = if (it == creatorKey) null else it
        pickCreator = false
    }
    val cover: @Composable () -> Unit = {
        ProfileCover(profile, action, refresh, { onSpace(profile.user.mid) }, onRelations)
    }
    StageOverlayWhen(pickCreator) {
        CreatorPicker(shelf.creators, creator, choose, onSpace, { pickCreator = false })
    }
    AliStageDialog(visible = showProfile,
        onDismissRequest = { showProfile = false },
        text = {
            BoxWithConstraints {
                Column(Modifier.heightIn(max = (maxHeight - 64.dp).coerceAtLeast(80.dp)).verticalScroll(rememberScrollState())) {
                    cover()
                    transfers()
                }
            }
        },
        primary = StageAction("关闭") { showProfile = false },
    )
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = shellBottomClearance()), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 780.dp && (shelf.creators.isNotEmpty() || shelf.notes.isNotEmpty())
        val fixedProfile = maxHeight >= 465.dp
        val railWidth = (maxWidth * .34f).coerceIn(284.dp, 380.dp)
        val gap = if (wide) 16.dp else 10.dp
        val compact = !wide && (maxHeight < 520.dp || searching)
        Row(Modifier.widthIn(max = 1200.dp).fillMaxSize().padding(start = gap, end = gap, top = 4.dp, bottom = gap),
            horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (wide) {
                val state = rememberLazyListState()
                Column(Modifier.width(railWidth).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (fixedProfile) cover()
                    AliStagePanel(Modifier.weight(1f).fillMaxWidth(), PaddingValues(0.dp)) {
                        MineList(state, "mine-context") {
                            if (!fixedProfile) item("profile") { cover() }
                            item("transfers") { transfers() }
                            if (shelf.notes.isNotEmpty()) item("review") { NoteReview(shelf.notes, onResume) }
                            item("creators") {
                                Column {
                                    BiliSectionHeader("按 UP 主回看", if (creator != null) "清除筛选" else null,
                                        Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp)) { choose(null) }
                                    if (shelf.creators.isEmpty()) Text("有续看记录或时间笔记后，可以按 UP 主找回视频。",
                                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            items(shelf.creators, key = { it.key }) { row ->
                                CreatorRow(row, creator == row, choose, onSpace)
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                if (!wide && !compact) cover()
                ShelfPanel(
                    shelf, profile.status, action, refresh, onResume, onLocal, onFolder, onCreate,
                    onPin, onEdit, loading, failed, creator, { choose(null) },
                    onPickCreator = if (!wide && shelf.creators.isNotEmpty()) ({ pickCreator = true }) else null,
                    onProfile = if (compact) ({ showProfile = true }) else null,
                    searching = searching, search = { searching = it },
                    mobileExtras = if (wide) null else ({ type ->
                        if (!compact && type == ShelfType.Video) transfers()
                        if (type == ShelfType.Notes && creator == null) NoteReview(shelf.notes, onResume)
                    }),
                )
            }
        }
    }
}
