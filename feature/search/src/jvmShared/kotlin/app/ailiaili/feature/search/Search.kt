package app.ailiaili.feature.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import app.ailiaili.core.designsystem.offerUndo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.rememberCoroutineScope
import app.ailiaili.core.data.PinnedSearch
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.designsystem.AliTabContent
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.FilterAutoLoad
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.LocalWindowForm
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.VideoGrid
import app.ailiaili.core.designsystem.accountViewModel
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.rememberContentFilterEditor
import app.ailiaili.core.designsystem.rememberFilteredEntries
import app.ailiaili.core.designsystem.rememberFilteredVideos
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.BangumiItem
import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.SearchUser
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.searchEmptyMessage
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchRoute(
    initial: String,
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onOpenLink: (UrlHit) -> Unit,
    onBangumi: (BangumiItem) -> Unit = {},
    vm: SearchViewModel = accountViewModel(key = "search-$initial") { SearchViewModel(initial) },
) {
    RegisterPageRefresh(vm::refresh)
    val history by AppGraph.searchHistory.items.collectAsState()
    val session by AppGraph.repo.session.collectAsState()
    val library = remember(session.accountKey) { AppGraph.library(session.accountKey) }
    val pins by library.searches.collectAsState()
    val scope = rememberCoroutineScope()
    fun setPinned(pin: PinnedSearch, pinned: Boolean) {
        scope.launch {
            val ok = library.pin(pin, pinned)
            QuickActions.showToast(when {
                !ok -> "保存失败，请检查本机存储空间"
                pinned -> "已固定到常用搜索"
                else -> "已取消固定"
            })
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val feedback = remember { SnackbarHostState() }
    val requester = remember { FocusRequester() }
    fun removeHistory(words: Set<String>) {
        val previous = history
        val store = AppGraph.searchHistory
        if (!store.removeAll(words)) {
            QuickActions.showToast("删除失败，请检查本机存储空间")
            return
        }
        scope.launch {
            feedback.currentSnackbarData?.dismiss()
            if (feedback.offerUndo("已移除 ${words.size} 条最近搜索") && !store.restore(previous, words)) {
                QuickActions.showToast("恢复失败，请检查本机存储空间")
            }
        }
    }
    val desktop = remember { isDesktopHost() }
    var inputFocused by remember { mutableStateOf(false) }
    val link = remember(vm.draft) { linkSuggestion(vm.draft, UrlParser.parse(vm.draft)) }
    val suggestions = remember(vm.draft, history, vm.trends.words, pins, link) {
        if (link != null) listOf(link) else searchSuggestions(vm.draft, history, vm.trends.words, pins)
    }
    var selectedSuggestion by remember(suggestions, vm.draft) { mutableIntStateOf(-1) }
    var suggestionsDismissed by remember(vm.draft) { mutableStateOf(false) }
    val panelVisible = inputFocused && !suggestionsDismissed && suggestions.isNotEmpty() &&
        (link != null || vm.draft.trim() != vm.results?.query?.keyword)
    val focusOnEntry = remember(vm) { initial.isBlank() && (SearchEntry.fresh || vm.results == null) }
    val keyboardDismissal = remember(focus, keyboard) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!desktop && keyboard != null && inputFocused && source == NestedScrollSource.UserInput && available.y != 0f) {
                    focus.clearFocus()
                    keyboard.hide()
                }
                return Offset.Zero
            }
        }
    }
    fun submit(raw: String) {
        if (raw.isBlank()) return
        focus.clearFocus()
        keyboard?.hide()
        when (val hit = UrlParser.parse(raw)) {
            is UrlHit.Keyword -> vm.search(hit.word)
            else -> onOpenLink(hit)
        }
    }
    fun openPin(pin: PinnedSearch) {
        focus.clearFocus()
        keyboard?.hide()
        vm.openPin(pin)
    }
    fun choose(suggestion: SearchSuggestion) {
        suggestion.pin?.let(::openPin) ?: submit(suggestion.value)
    }
    fun fill(word: String) {
        vm.editor.fill(word)
        requester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(vm) {
        if (SearchEntry.fresh) {
            vm.recordHistory = true
            SearchEntry.fresh = false
            vm.editor.fill("")
        }
    }
    LaunchedEffect(vm) {
        vm.takeInitialLink()?.let(::submit)
    }
    val pin = vm.results?.query?.takeIf { it.keyword == vm.draft.trim() }?.toPin()
    Scaffold(
        modifier = Modifier.imePadding().onPreviewKeyEvent { event ->
            if (desktop && event.type == KeyEventType.KeyDown && event.key == Key.K &&
                (event.isMetaPressed xor event.isCtrlPressed) && !event.isShiftPressed && !event.isAltPressed) {
                requester.requestFocus()
                vm.editor.selectAll()
                true
            } else false
        },
        snackbarHost = { SnackbarHost(feedback) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SearchHeader(vm.editor, { submit(vm.draft) }, link != null,
                vm.kind, vm::selectKind, onBack, pin?.let { it in pins },
                { if (pin != null) setPinned(pin, pin !in pins) }, requester, vm.recordHistory,
                autoFocus = focusOnEntry,
                onFocus = { focused ->
                    if (!focused) selectedSuggestion = -1
                    if (focused && !inputFocused) suggestionsDismissed = false
                    inputFocused = focused
                },
                onKey = { event ->
                    if (!desktop || event.type != KeyEventType.KeyDown ||
                        event.isCtrlPressed || event.isAltPressed || event.isMetaPressed || event.isShiftPressed
                    ) false else if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                        val suggestion = suggestions.getOrNull(selectedSuggestion).takeIf { panelVisible }
                        if (suggestion == null) submit(vm.draft) else choose(suggestion)
                        true
                    } else if (!panelVisible) false else when (event.key) {
                        Key.DirectionDown -> { selectedSuggestion = (selectedSuggestion + 1) % suggestions.size; true }
                        Key.DirectionUp -> { selectedSuggestion = if (selectedSuggestion <= 0) suggestions.lastIndex else selectedSuggestion - 1; true }
                        Key.Tab -> suggestions.getOrNull(selectedSuggestion.coerceAtLeast(0))?.takeIf { link == null && it.value != vm.draft }
                            ?.let { fill(it.value); true } ?: false
                        Key.Escape -> { selectedSuggestion = -1; suggestionsDismissed = true; true }
                        else -> false
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AliStageBody(Modifier.nestedScroll(keyboardDismissal), maxWidth = if (vm.results == null) 1100.dp else 1180.dp) {
                val results = vm.results
                if (results == null) {
                    SearchDiscovery(history, vm.trends, pins, vm.kind, vm.order, vm.recordHistory,
                        onRecording = {
                            vm.recordHistory = it
                            QuickActions.showToast(if (it) "已恢复记录最近搜索" else "本次进入搜索页期间，不记录本机搜索历史")
                        },
                        onSearch = ::submit, onFill = ::fill, onRemove = ::removeHistory,
                        openPin = ::openPin, setPinned = ::setPinned, refresh = vm::refresh)
                } else {
                    key(results.query.keyword) {
                        val positions = rememberSaveableStateHolder()
                        positions.SaveableStateProvider("${results.query.kind.name}-${results.query.order.name}") {
                            AliTabContent(results.query.kind, Modifier.fillMaxSize()) {
                                SearchResultContent(results, vm, onVideo, onAuthor, onBangumi)
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = panelVisible,
                modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 1100.dp).fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                enter = fadeIn(aliSpring(AliSpring.Gentle)) + expandVertically(aliSpring(AliSpring.Spatial), Alignment.Top),
                exit = fadeOut(aliSpring(AliSpring.Gentle)) + shrinkVertically(aliSpring(AliSpring.Spatial), Alignment.Top),
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val inset = if (maxWidth >= 820.dp) (if (pin == null) 374.dp else 426.dp) else 0.dp
                    SearchSuggestionPanel(suggestions, selectedSuggestion, ::choose, ::fill, vm.draft,
                        Modifier.padding(start = 52.dp, end = inset).fillMaxWidth())
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchResultContent(
    results: SearchResults,
    vm: SearchViewModel,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onBangumi: (BangumiItem) -> Unit,
) {
    val manageFilters = rememberContentFilterEditor()
    val content = results.content
    val kind = results.query.kind
    Column(Modifier.fillMaxSize()) {
        if (vm.draft.trim() != results.query.keyword) {
            Text(
                text = "当前结果：${results.query.keyword}",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (kind == ContentKind.Video) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(end = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    SearchOrder.entries.forEach { order ->
                        BiliFilterChip(
                            selected = results.query.order == order,
                            onClick = { vm.selectOrder(order) },
                            label = { Text(order.label) },
                        )
                    }
                }
                AliStageIconButton(
                    Icons.Filled.Refresh,
                    "刷新搜索结果",
                    vm::refresh,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
        val shown = rememberFilteredVideos(content.items)
        val shownUsers = rememberFilteredEntries(content.userItems) {
            ContentFilter.allowsCreator(it.mid, it.name)
        }
        val shownSeasons = rememberFilteredEntries(content.bangumiItems) {
            ContentFilter.allowsTitle(it.title)
        }
        val blockedOut = when (kind) {
            ContentKind.Bangumi -> content.bangumiItems.isNotEmpty() && shownSeasons.isEmpty()
            ContentKind.User -> content.userItems.isNotEmpty() && shownUsers.isEmpty()
            else -> content.items.isNotEmpty() && shown.isEmpty()
        } && ContentFilter.active
        val empty = when (kind) {
            ContentKind.Bangumi -> shownSeasons.isEmpty()
            ContentKind.User -> shownUsers.isEmpty()
            else -> shown.isEmpty()
        } && !blockedOut
        val updating = results.page > 0 && results.requestedPage == 1
        if (updating && !empty && results.error != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(results.error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = vm::retry) { Text("重试刷新") }
            }
        }
        val autoLoadMore = if (content.hasMore && results.error == null) vm::loadMore else null
        val footer: (@Composable () -> Unit)? = if (content.hasMore && !updating) {
            {
                BiliPaginationFooter(
                    results.loading,
                    results.error,
                    if (results.error == null) vm::loadMore else vm::retry,
                )
            }
        } else {
            null
        }
        FilterAutoLoad(
            shownEmpty = blockedOut,
            hasMore = autoLoadMore != null,
            loading = results.loading,
            onLoadMore = vm::loadMore,
        )
        LoadBox(
            modifier = Modifier.weight(1f),
            loading = results.loading && (updating || results.page == 0 || empty),
            error = results.error,
            empty = empty,
            emptyText = searchEmptyMessage(kind),
            onRetry = vm::retry,
            emptyMessage = "试试缩短关键词、切换搜索类型，或粘贴 B 站链接",
        ) {
            when {
                blockedOut -> BiliEmptyState(
                    title = "当前结果没有符合筛选条件的内容",
                    message = ContentFilter.summary(),
                    icon = Icons.Filled.FilterList,
                    modifier = Modifier.fillMaxSize(),
                    action = {
                        TextButton(onClick = manageFilters) { Text("调整内容筛选") }
                        footer?.invoke()
                    },
                )
                kind == ContentKind.Bangumi -> BangumiGrid(shownSeasons, onBangumi, autoLoadMore, footer)
                kind == ContentKind.User -> UserSearchList(
                    users = shownUsers,
                    onUser = { user ->
                        onAuthor(VideoItem(ownerMid = user.mid, author = user.name, ownerFace = user.face))
                    },
                    onLoadMore = autoLoadMore,
                    footer = footer,
                )
                else -> VideoGrid(shown, onVideo, onAuthor, onLoadMore = autoLoadMore, footer = footer)
            }
        }
    }
}

@Composable
internal fun BangumiGrid(
    items: List<BangumiItem>,
    onClick: (BangumiItem) -> Unit,
    onLoadMore: (() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    val state = rememberLazyGridState()
    val loadLatest by rememberUpdatedState(onLoadMore)
    if (onLoadMore != null) {
        LaunchedEffect(state, items.size) {
            snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .collect { last ->
                    if (items.isNotEmpty() && last >= items.size - 4) loadLatest?.invoke()
                }
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(LocalWindowForm.current.gridMin),
        state = state,
        modifier = Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.seasonId }) { item ->
            BangumiCard(item, onClick, Modifier.animateItem())
        }
        if (footer != null) item(span = { GridItemSpan(maxLineSpan) }) { footer() }
    }
}

@Composable
private fun Modifier.resultButton(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return biliPressScale(interaction, .975f)
        .clip(MaterialTheme.shapes.medium)
        .aliControlFeedback(interaction, leadingMark = true)
        .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
}

@Composable
private fun BangumiCard(
    item: BangumiItem,
    onClick: (BangumiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
            .resultButton { onClick(item) },
    ) {
        Box {
            AsyncImage(
                model = cdnThumb(item.cover, 480, 640),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
            )
            if (item.badge.isNotBlank()) {
                BiliBadge(
                    text = item.badge,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    tone = BiliBadgeTone.Dark,
                    style = BiliBadgeStyle.Solid,
                )
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                item.title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.seasonTypeName.isNotBlank()) {
                    BiliBadge(
                        text = item.seasonTypeName,
                        tone = BiliBadgeTone.Neutral,
                        style = BiliBadgeStyle.Soft,
                    )
                }
                if (item.indexShow.isNotBlank()) {
                    MetaRow(
                        items = listOf(
                            MetaSpec(Icons.Filled.Tv, item.indexShow, MetricTone.Neutral),
                        ),
                        maxItems = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun UserSearchList(
    users: List<SearchUser>,
    onUser: (SearchUser) -> Unit,
    onLoadMore: (() -> Unit)?,
    footer: (@Composable () -> Unit)?,
) {
    val state = rememberLazyListState()
    val loadLatest by rememberUpdatedState(onLoadMore)
    if (onLoadMore != null) {
        LaunchedEffect(state, users.size) {
            snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .collect { last ->
                    if (users.isNotEmpty() && last >= users.size - 4) loadLatest?.invoke()
                }
        }
    }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(users, key = { it.mid }) { user ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
                    .resultButton { onUser(user) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (user.face.isNotBlank()) {
                    AsyncImage(
                        model = cdnThumb(user.face, 110),
                        contentDescription = user.name,
                        modifier = Modifier.size(52.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            user.name.take(1).ifBlank { "用" },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                Column(
                    Modifier.weight(1f).padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            user.name.ifBlank { "用户" },
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (user.level > 0) {
                            BiliBadge(
                                text = "LV${user.level}",
                                tone = BiliBadgeTone.Neutral,
                                style = BiliBadgeStyle.Soft,
                            )
                        }
                        if (user.official.isNotBlank()) {
                            BiliBadge(
                                text = user.official.take(8),
                                tone = BiliBadgeTone.Neutral,
                                style = BiliBadgeStyle.Soft,
                            )
                        }
                    }
                    if (user.sign.isNotBlank()) {
                        Text(
                            user.sign,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MetaRow(
                        items = listOf(
                            MetaSpec(Icons.Filled.Person, "${formatCount(user.fans)} 粉丝", MetricTone.Neutral),
                            MetaSpec(Icons.Filled.PlayArrow, "${formatCount(user.videos)} 投稿", MetricTone.Neutral),
                        ),
                        maxItems = 2,
                    )
                }
            }
        }
        if (footer != null) item { footer() }
    }
}
