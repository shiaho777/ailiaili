package app.ailiaili.feature.region

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.launch

@Composable
fun RegionRoute(
    initialTid: Int?,
    onBack: (() -> Unit)?,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit,
    onSearch: (String) -> Unit,
) {
    val session by AppGraph.repo.session.collectAsState()
    val library = remember(session.accountKey) { AppGraph.library(session.accountKey) }
    val vm = accountViewModel("regions") { RegionViewModel(AppGraph.repo::regionFeed) }
    val scope = rememberCoroutineScope()
    key(session.accountKey) {
        val pins by library.pinnedRegions.collectAsState()
        RegionBrowser(vm, initialTid, pins.filter(regions::containsKey), { id, pin ->
            scope.launch {
                if (!library.pinRegion(id, pin)) QuickActions.showToast("无法保存分区置顶")
            }
        }, onBack, onVideo, onAuthor, onPlayAll, onSearch)
    }
}

@Composable
internal fun RegionBrowser(
    vm: RegionViewModel,
    initialTid: Int?,
    pins: List<Int>,
    pin: (Int, Boolean) -> Unit,
    onBack: (() -> Unit)?,
    onVideo: (VideoItem) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit,
    onSearch: (String) -> Unit,
) {
    val start = pins.firstOrNull() ?: regions.keys.first()
    var selection by rememberSaveable { mutableIntStateOf(initialTid?.takeIf(regions::containsKey) ?: start) }
    val active = if (selection == 0 && pins.size < 2) start else selection
    val ids = if (active == 0) pins else listOf(active)
    val name = regions[active]?.name ?: "混合浏览"
    var picker by remember { mutableStateOf(false) }
    var listMode by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    val bottom = shellBottomClearance()
    val editor = rememberContentFilterEditor()
    val pages = ids.associateWith { vm.feeds[it] ?: RegionPage() }
    val loading = pages.values.any { it.loading || it.fresh }
    val reload = { vm.refresh(ids) }
    RegisterPageRefresh(reload)
    LaunchedEffect(ids) {
        selection = active
        vm.open(ids)
    }
    fun select(id: Int) {
        selection = id
        picker = false
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        Column(Modifier.fillMaxSize()) {
            AliStagePageHeader(if (wide) "分区" else name, onBack = onBack) {
                if (wide) BiliHeaderAction(Icons.Filled.FilterList, "内容筛选", editor, showLabel = true, tonal = false)
                if (!wide) AliStageIconButton(Icons.Filled.GridView, "切换分区", { picker = true })
                AliStageIconButton(
                    if (listMode) Icons.Filled.GridView else Icons.AutoMirrored.Filled.ViewList,
                    if (listMode) "封面视图" else "列表视图", { listMode = !listMode },
                )
                AliStageIconButton(Icons.Filled.Refresh, "刷新分区", reload, enabled = !loading)
            }
            if (!wide) {
                val order = remember(pins) {
                    (if (pins.size >= 2) listOf(0) else emptyList()) + pins + regions.keys.filter { it !in pins }
                }
                val strip = rememberLazyListState()
                LaunchedEffect(active, order) { strip.scrollToItem((order.indexOf(active) - 1).coerceAtLeast(0)) }
                LazyRow(state = strip, contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(order, key = { it }) { id ->
                        BiliFilterChip(active == id, { select(id) }, { Text(regions[id]?.name ?: "混合浏览") },
                            leadingIcon = if (id in pins) {
                                { Icon(Icons.Filled.PushPin, null, Modifier.size(14.dp)) }
                            } else null)
                    }
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (wide) 14.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (wide) {
                    RegionDirectory(active, pins, ::select, pin,
                        Modifier.width(if (this@BoxWithConstraints.maxWidth > 1060.dp) 214.dp else 188.dp)
                            .fillMaxHeight().padding(bottom = bottom + 12.dp))
                }
                AliTabContent(active, Modifier.weight(1f).fillMaxHeight()) { id ->
                    holder.SaveableStateProvider(id) {
                        RegionFeed(
                            name, wide, listMode, pages,
                            more = { vm.more(ids) }, retry = { vm.retry(ids) },
                            onVideo, onAuthor, onPlayAll, onSearch,
                        )
                    }
                }
            }
        }
        if (picker && !wide) {
            AliStageSheet(onDismissRequest = { picker = false }) {
                RegionDirectory(active, pins, ::select, pin, Modifier.fillMaxWidth().fillMaxHeight(.82f))
            }
        }
    }
}

internal val filterSaver = listSaver<RegionFilter, Any>(
    save = { listOf(it.query, it.length.name, it.unique, it.sort.name) },
    restore = { RegionFilter(it[0] as String, Length.valueOf(it[1] as String), it[2] as Boolean, RegionSort.valueOf(it[3] as String)) },
)

@Composable
internal fun RegionTools(
    name: String,
    wide: Boolean,
    sources: Int,
    count: Int,
    loaded: Int,
    filter: RegionFilter,
    update: (RegionFilter) -> Unit,
    onMore: (() -> Unit)?,
    onPlay: () -> Unit,
    onSearch: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (wide) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val prefix = if (sources > 1) "$sources 个分区 · " else ""
                Text(prefix + if (filter.filtered) "匹配 $count / $loaded" else "已加载 $loaded 个视频",
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        AliStageTabs(
            RegionSort.entries.map { it.label }, filter.sort.ordinal,
            { update(filter.copy(sort = RegionSort.entries[it])) },
            if (wide) Modifier.width(244.dp) else Modifier.weight(1f),
            underline = true,
        )
        AliStageIconButton(Icons.Filled.Tune, "筛选分区视频", { expanded = !expanded },
            selected = expanded || filter.filtered)
        BiliHeaderAction(Icons.Filled.PlayArrow, "连播", onPlay, enabled = count > 0, showLabel = wide)
    }
    val moreAction: @Composable () -> Unit = {
        if (filter.manual && onMore != null) BiliAssistChip("再加载一批", onMore)
    }
    if (expanded) {
        AliStagePanel(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentPadding = PaddingValues(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BiliSearchField(filter.query, { update(filter.copy(query = it)) }, null,
                    "在已加载的视频中查找标题、UP 主或 BV 号", Modifier.weight(1f),
                    accessibilityLabel = "查找分区视频")
                if (filter.query.isNotBlank()) {
                    BiliHeaderAction(Icons.Filled.Search, "全站搜", { onSearch(filter.query.trim()) }, showLabel = true, tonal = false)
                }
                AliStageIconButton(Icons.Filled.Close, "收起筛选", { expanded = false })
            }
            FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                itemVerticalAlignment = Alignment.CenterVertically) {
                Length.entries.forEach { length ->
                    BiliFilterChip(filter.length == length, { update(filter.copy(length = length)) }, { Text(length.label) })
                }
                BiliFilterChip(filter.unique, { update(filter.copy(unique = !filter.unique)) }, { Text("每位 UP 一条") })
                if (!wide) Text("$count / $loaded", style = MaterialTheme.typography.labelMedium)
                moreAction()
                if (filter.filtered) BiliAssistChip("重置", { update(RegionFilter(sort = filter.sort)) })
            }
        }
    } else if (filter.filtered) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(listOfNotNull(filter.query.trim().ifEmpty { null }, filter.length.takeUnless { it == Length.Any }?.label,
                "每位 UP 一条".takeIf { filter.unique }).joinToString(" · "),
                Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            moreAction()
            Spacer(Modifier.width(4.dp))
            BiliAssistChip("$count 个结果 · 清除", { update(RegionFilter(sort = filter.sort)) })
        }
    } else if (filter.manual || !wide && sources > 1) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val label = if (filter.manual) "仅对已加载的 $loaded 个视频排序" else "$sources 个分区 · $loaded 个视频"
            Text(label, Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            moreAction()
        }
    }
}
