package app.ailiaili.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoLength
import kotlinx.coroutines.launch

@Composable
internal fun HomeContext(vm: HomeViewModel, shown: List<VideoItem>, grid: LazyGridState) {
    val feed = vm.feed
    val live = vm.tab == HomeTab.Live
    val inset = discoveryInset()
    if (live) {
        val row = rememberLazyListState()
        LaunchedEffect(vm.liveAreas, vm.liveAreaId) {
            val selected = vm.liveAreas.indexOfFirst { it.id == vm.liveAreaId } + 1
            val layout = row.layoutInfo
            if (layout.visibleItemsInfo.none { it.index == selected && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset }) {
                row.scrollToItem((selected - 1).coerceAtLeast(0))
            }
        }
        LazyRow(
            state = row,
            modifier = Modifier.fillMaxWidth().smoothWheelScroll(row, LocalWheelSpeed.current),
            contentPadding = PaddingValues(horizontal = inset, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = -1) { BiliFilterChip(vm.liveAreaId == -1, { vm.selectLiveArea(-1) }, { Text("热门直播") }) }
            items(vm.liveAreas, key = { it.id }) { area ->
                BiliFilterChip(vm.liveAreaId == area.id, { vm.selectLiveArea(area.id) }, { Text(area.name) })
            }
            if (vm.areaError) item { BiliAssistChip("重试加载直播分区", vm::fetchAreas) }
        }
    }
    if (vm.tab == HomeTab.Popular) {
        val row = rememberLazyListState()
        LazyRow(Modifier.fillMaxWidth().smoothWheelScroll(row, LocalWheelSpeed.current),
            state = row, contentPadding = PaddingValues(horizontal = inset, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(VideoLength.entries) { length ->
                BiliFilterChip(feed.duration == length, {
                    feed.duration = length
                    grid.requestScrollToItem(0)
                }, { Text(length.label) })
            }
            if (feed.duration != VideoLength.Any && !feed.searching && feed.hasMore && !feed.loading &&
                feed.paginationError == null && feed.error == null) {
                item { BiliAssistChip("再加载一批", vm::loadMore) }
            }
        }
    }
    if (feed.searching) {
        key(feed) { HomeFinder(vm, shown.size, grid) }
    } else if (vm.tab == HomeTab.Ranking && shown.isNotEmpty()) {
        RankJumps(feed.items, shown, grid)
    }
}

@Composable
internal fun HomeFindInput(vm: HomeViewModel, reset: () -> Unit, modifier: Modifier = Modifier) {
    val feed = vm.feed
    val live = vm.tab == HomeTab.Live
    var menu by remember { mutableStateOf(false) }
    val placeholder = when (feed.findScope) {
        FindScope.All -> if (live) "查找主播、标题或房间号" else "查找标题、UP 主或 BV 号"
        FindScope.Title -> "输入标题关键词"
        FindScope.Creator -> if (live) "输入主播名称" else "输入 UP 主名称"
        FindScope.Id -> if (live) "输入房间号" else "输入 BV 号"
    }
    Row(modifier.onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
            if (menu) menu = false else feed.closeFind()
            true
        } else false
    }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            BiliFilterChip(feed.findScope != FindScope.All, { menu = true }, {
                Text(feed.findScope.label(live))
                Icon(Icons.Filled.ExpandMore, "选择查找范围", Modifier.size(16.dp))
            })
            AliStageMenu(menu, { menu = false }) {
                FindScope.entries.forEach { scope ->
                    AliStageMenuOption(scope.label(live), feed.findScope == scope) {
                        menu = false
                        feed.findScope = scope
                        reset()
                    }
                }
            }
        }
        BiliSearchField(
            feed.query, { feed.query = it; reset() }, null, placeholder,
            Modifier.weight(1f), autoFocus = true, accessibilityLabel = "查找已加载内容",
        )
        AliStageIconButton(Icons.Filled.Close, "退出本页查找", feed::closeFind)
    }
}

@Composable
private fun HomeFinder(vm: HomeViewModel, count: Int, grid: LazyGridState) {
    val feed = vm.feed
    val candidates = remember(feed.items, feed.query, feed.duration, feed.findScope) { feed.matching(feed.items) }
    val hidden = candidates.size - count
    val unit = if (vm.tab == HomeTab.Live) "间" else "条"
    Column(Modifier.fillMaxWidth().padding(horizontal = discoveryInset(), vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (vm.queue.selecting) HomeFindInput(vm, { grid.requestScrollToItem(0) }, Modifier.fillMaxWidth())
        InlineContentFilters(candidates, vm.repo, onApplied = { grid.requestScrollToItem(0) }) { rules ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                rules()
                val result = if (feed.narrowed) "匹配 $count $unit" else "已加载 $count $unit"
                Text(if (hidden > 0) "$result · 规则隐藏 $hidden $unit" else result,
                    Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (feed.hasMore && !feed.loading && feed.error == null && feed.paginationError == null) {
                    BiliAssistChip("继续找", vm::loadMore)
                }
            }
        }
    }
}

@Composable
private fun RankJumps(all: List<VideoItem>, shown: List<VideoItem>, grid: LazyGridState) {
    val blocks = remember(all, shown) {
        val ranks = all.withIndex().associate { it.value.stableKey to it.index }
        shown.withIndex().distinctBy { (ranks[it.value.stableKey] ?: 0) / 10 }.map {
            ((ranks[it.value.stableKey] ?: 0) / 10 * 10) to it.index
        }
    }
    val row = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val current by remember(blocks, grid) {
        derivedStateOf {
            if (!grid.canScrollForward && grid.canScrollBackward) blocks.lastIndex
            else {
                val visible = grid.layoutInfo.visibleItemsInfo
                val row = visible.firstOrNull { it.index == grid.firstVisibleItemIndex }?.row
                val last = visible.lastOrNull { it.row == row }?.index ?: grid.firstVisibleItemIndex
                blocks.indexOfLast { last >= it.second }
            }
        }
    }
    LaunchedEffect(current) {
        val info = row.layoutInfo
        if (info.visibleItemsInfo.none { it.index == current && it.offset >= 0 && it.offset + it.size <= info.viewportEndOffset }) {
            row.animateScrollToItem((current - 1).coerceAtLeast(0))
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = discoveryInset(), bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Leaderboard, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text("全站榜", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        LazyRow(Modifier.weight(1f).smoothWheelScroll(row, LocalWheelSpeed.current),
            state = row, horizontalArrangement = Arrangement.spacedBy(5.dp),
            contentPadding = PaddingValues(end = discoveryInset())) {
            items(blocks.size) { i ->
                val (start, index) = blocks[i]
                BiliFilterChip(current == i, { scope.launch { grid.animateScrollToItem(index) } },
                    { Text("${start + 1}–${minOf(all.size, start + 10)}") })
            }
        }
    }
}
