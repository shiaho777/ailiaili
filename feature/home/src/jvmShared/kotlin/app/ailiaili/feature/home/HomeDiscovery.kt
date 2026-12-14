package app.ailiaili.feature.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.searchShortcutHint
import app.ailiaili.core.designsystem.AliLinkedTabs
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSearchCapsule
import app.ailiaili.core.designsystem.AliStageHeader
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.AliTabDrag
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.LocalWindowForm
import app.ailiaili.core.designsystem.WidthClass
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.model.VideoItem

@Composable
internal fun HomeDiscovery(
    vm: HomeViewModel,
    shown: List<VideoItem>,
    onSearch: () -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    onFeed: () -> Unit,
    onPlayQueue: (List<VideoItem>) -> Unit,
    compact: Boolean,
    onDensityChange: () -> Unit,
    onFindChange: () -> Unit,
    onReselect: () -> Unit,
) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 620.dp * scale
        val labeled = maxWidth >= 720.dp * scale
        val tight = maxWidth < 420.dp * scale
        val queue = vm.queue
        val count = queue.items.size
        val showQueue = vm.tab != HomeTab.Live || count > 0
        val queueLabel = if (count > 0) "队列 $count" else "选片"
        fun openQueue() {
            if (count == 0) queue.selecting = true else queue.editing = true
        }
        val feed = vm.feed
        val recommend = vm.tab == HomeTab.Recommend
        val overflow = tight && !queue.selecting
        val finding = feed.searching && !queue.selecting
        var menu by remember(wide) { mutableStateOf(false) }
        AliStageHeader(Modifier.padding(horizontal = discoveryInset())) {
            if (queue.selecting) QueueBar(queue, shown, onPlayQueue) else Row(
                Modifier.fillMaxWidth().padding(top = if (wide) 10.dp else 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (finding) {
                    key(feed) { HomeFindInput(vm, onFindChange, Modifier.weight(1f)) }
                } else {
                    Row(Modifier.weight(1f).aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.large),
                        verticalAlignment = Alignment.CenterVertically) {
                        AliSearchCapsule(onSearch, Modifier.weight(1f),
                            hint = if (labeled) searchShortcutHint else null,
                            placeholder = if (tight) "搜索" else "搜索视频、UP 主或链接")
                        ToolDivider()
                        FindAction(feed, labeled)
                    }
                }
                if (!finding || wide) Row(
                    Modifier.then(if (wide) Modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BiliHeaderAction(Icons.Outlined.Slideshow, "片流", onFeed, showLabel = labeled, tonal = false)
                    if (showQueue) {
                        if (wide) ToolDivider()
                        BadgedBox(badge = { if (!labeled && count > 0) Badge { Text(count.toString()) } }) {
                            BiliHeaderAction(Icons.AutoMirrored.Outlined.PlaylistPlay, queueLabel, ::openQueue,
                                showLabel = labeled, tonal = count > 0)
                        }
                    }
                }
                if (!wide) Box {
                    BiliHeaderAction(Icons.Outlined.MoreHoriz, "更多首页操作", { menu = true })
                    AliStageMenu(menu, { menu = false }) {
                        if (finding) {
                            HomeMenuEntry("片流", Icons.Outlined.Slideshow) { menu = false; onFeed() }
                            if (showQueue) HomeMenuEntry(queueLabel, Icons.AutoMirrored.Outlined.PlaylistPlay) {
                                menu = false
                                openQueue()
                            }
                        }
                        if (overflow && recommend) {
                            if (feed.hasPrevious) HomeMenuEntry("上一批推荐", Icons.Outlined.ChevronLeft, !feed.loading) {
                                menu = false
                                feed.move(true)
                            }
                            if (feed.hasNext) HomeMenuEntry("下一批推荐", Icons.Outlined.ChevronRight, !feed.loading) {
                                menu = false
                                feed.move(false)
                            }
                        }
                        HomeMenuEntry("观看历史", Icons.Outlined.History) { menu = false; onHistory() }
                        HomeMenuEntry("离线缓存", Icons.Outlined.Download) { menu = false; onOffline() }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (wide) 6.dp else 2.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    HomeChannelTabs(vm, Modifier.widthIn(max = 316.dp * scale).fillMaxWidth(), onReselect = onReselect)
                }
                if (LocalWindowForm.current.widthClass == WidthClass.Expanded && wide) {
                    BiliHeaderAction(
                        if (compact) Icons.Outlined.GridView else Icons.Outlined.Apps,
                        if (compact) "大图" else "紧凑", onDensityChange, showLabel = labeled, tonal = false,
                    )
                }
                if (queue.selecting && !feed.searching) FindAction(feed, false)
                if (recommend && !overflow && feed.hasPrevious) {
                    AliStageIconButton(Icons.Outlined.ChevronLeft, "上一批推荐", { feed.move(true) }, enabled = !feed.loading)
                }
                if (recommend && !overflow && feed.hasNext) {
                    AliStageIconButton(Icons.Outlined.ChevronRight, "下一批推荐", { feed.move(false) }, enabled = !feed.loading)
                }
                BiliHeaderAction(Icons.Outlined.Refresh, if (recommend) "换一批" else "刷新", vm::refresh,
                    modifier = if (wide) Modifier.aliMaterial(AliMaterial.Accent, MaterialTheme.shapes.medium) else Modifier,
                    enabled = !feed.loading, showLabel = wide, tonal = false)
            }
        }
    }
}

@Composable
private fun ToolDivider() {
    VerticalDivider(Modifier.height(18.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
}

@Composable
private fun FindAction(feed: HomeFeed, labeled: Boolean) {
    val filtering = ContentFilter.active
    val label = "在本页查找"
    BadgedBox(badge = {
        if (filtering && !feed.searching) Badge(containerColor = MaterialTheme.colorScheme.primary)
    }) {
        val action = { if (feed.searching) feed.closeFind() else feed.searching = true }
        val modifier = Modifier.semantics {
            if (labeled) contentDescription = label
            if (filtering) stateDescription = ContentFilter.summary()
        }
        if (labeled) BiliHeaderAction(Icons.AutoMirrored.Outlined.ManageSearch, "本页查找", action,
            modifier, showLabel = true, tonal = false)
        else AliStageIconButton(Icons.AutoMirrored.Outlined.ManageSearch, label, action, modifier, selected = feed.searching)
    }
}

@Composable
internal fun discoveryInset() = if (LocalWindowForm.current.useRail) 22.dp else 12.dp

@Composable
internal fun HomeChannelTabs(vm: HomeViewModel, modifier: Modifier, underline: Boolean = false, onReselect: () -> Unit = {}) {
    val scroll = rememberScrollState()
    val selected = vm.tab.ordinal
    BoxWithConstraints(modifier) {
        val strip = Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).width(IntrinsicSize.Max)
        val select = { index: Int -> if (index == selected) onReselect() else vm.select(HomeTab.entries[index]) }
        if (underline) {
            AliStageTabs(HomeTab.entries.map { it.label }, selected, select, Modifier.fillMaxWidth(), underline = true, drag = AliTabDrag.None)
        } else {
            val colors = MaterialTheme.colorScheme
            AliLinkedTabs(HomeTab.entries.size, selected, select,
                Modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large).then(strip),
                drag = AliTabDrag.None, indicatorInset = 3.dp, indicatorCorner = 14.dp,
                itemShape = MaterialTheme.shapes.medium,
            ) { index, active ->
                Text(HomeTab.entries[index].label, Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall, maxLines = 1,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
    LaunchedEffect(selected, scroll.maxValue, scroll.viewportSize) {
        if (scroll.maxValue in 1 until Int.MAX_VALUE && scroll.viewportSize > 0) {
            val width = (scroll.viewportSize + scroll.maxValue).toFloat() / HomeTab.entries.size
            val start = (selected * width).toInt()
            val end = ((selected + 1) * width).toInt()
            scroll.scrollTo(scroll.value.coerceIn((end - scroll.viewportSize).coerceAtMost(start), start))
        }
    }
}

@Composable
internal fun HomeMenuEntry(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick,
    )
}
