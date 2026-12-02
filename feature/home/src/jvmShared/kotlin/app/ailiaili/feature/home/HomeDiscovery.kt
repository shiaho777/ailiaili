package app.ailiaili.feature.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.searchShortcutHint
import app.ailiaili.core.designsystem.AliStageHeader
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliSearchEntry
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser

@Composable
internal fun HomeDiscovery(
    vm: HomeViewModel,
    unread: Int,
    onSearch: () -> Unit,
    onOpenLink: (UrlHit) -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
    onMessages: () -> Unit,
    onFeed: () -> Unit,
    onFilters: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val colors = MaterialTheme.colorScheme
    val filtering = ContentFilter.active
    val filterLabel = if (filtering) "屏蔽已开启" else "内容屏蔽"
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 660.dp * scale
        val expanded = maxWidth >= 840.dp * scale
        val searchIconOnly = maxWidth < 300.dp * scale
        val inset = 12.dp
        var menu by remember(wide) { mutableStateOf(false) }
        AliStageHeader {
            Row(
                Modifier.fillMaxWidth().padding(start = inset + 4.dp, end = inset, top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("首页", Modifier.semantics { heading() }.padding(end = if (wide) 14.dp else 4.dp),
                    color = colors.onSurface, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, maxLines = 1)
                Box(Modifier.weight(1f), contentAlignment = if (searchIconOnly) Alignment.CenterEnd else Alignment.CenterStart) {
                    if (searchIconOnly) BiliHeaderAction(Icons.Outlined.Search, "搜索", onSearch)
                    else BiliSearchEntry(
                        if (wide) "搜索视频、直播、番剧或 UP 主" else "搜索视频或链接", onSearch,
                        Modifier.widthIn(max = 420.dp * scale).fillMaxWidth(),
                        shortcutHint = if (wide) searchShortcutHint else null,
                    )
                }
                if (wide) BiliHeaderAction(Icons.Outlined.History, "观看历史", onHistory, showLabel = expanded, tonal = false)
                BadgedBox(badge = { if (unread > 0) Badge { Text(if (unread > 99) "99+" else unread.toString()) } }) {
                    BiliHeaderAction(Icons.Outlined.MailOutline, "消息", onMessages, showLabel = expanded, tonal = false)
                }
                Box {
                    BiliHeaderAction(Icons.Outlined.MoreHoriz, "更多首页操作", { menu = true })
                    AliStageMenu(menu, { menu = false }) {
                        HomeMenuEntry("粘贴链接", Icons.Outlined.Link) {
                            menu = false
                            when (val hit = UrlParser.parse(clipboard.getText()?.text.orEmpty().trim())) {
                                is UrlHit.Keyword -> QuickActions.showToast("请先复制 B 站链接或分享文案")
                                else -> onOpenLink(hit)
                            }
                        }
                        if (!wide) HomeMenuEntry("观看历史", Icons.Outlined.History) { menu = false; onHistory() }
                        HomeMenuEntry("离线缓存", Icons.Outlined.Download) { menu = false; onOffline() }
                        if (!wide) {
                            HorizontalDivider()
                            HomeMenuEntry("刷新", Icons.Outlined.Refresh, enabled = !vm.feed.loading) { menu = false; vm.refresh() }
                            HomeMenuEntry(filterLabel, Icons.Outlined.FilterList) { menu = false; onFilters() }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = inset),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeChannelTabs(vm, Modifier.weight(1f).wrapContentWidth(Alignment.Start).widthIn(max = 284.dp * scale),
                    underline = true)
                if (wide) {
                    BiliHeaderAction(Icons.Outlined.Refresh, "刷新", vm::refresh, enabled = !vm.feed.loading)
                    BiliHeaderAction(Icons.Outlined.FilterList, filterLabel, onFilters,
                        Modifier.semantics { stateDescription = if (filtering) "已开启" else "未开启" },
                        showLabel = true, tonal = filtering)
                    VerticalDivider(Modifier.padding(horizontal = 6.dp).height(18.dp), color = colors.outlineVariant)
                }
                BiliHeaderAction(Icons.Outlined.Slideshow, "片流", onFeed, showLabel = !searchIconOnly, tonal = false)
            }
            HorizontalDivider(Modifier.padding(horizontal = inset), color = colors.outlineVariant.copy(alpha = .65f))
        }
    }
}

@Composable
internal fun HomeChannelTabs(vm: HomeViewModel, modifier: Modifier, floating: Boolean = false, underline: Boolean = false) {
    val scroll = rememberScrollState()
    val selected = vm.tab.ordinal
    BoxWithConstraints(modifier) {
        AliStageTabs(
            labels = HomeTab.entries.map { it.label },
            selected = selected,
            onSelect = { vm.select(HomeTab.entries[it]) },
            modifier = Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).width(IntrinsicSize.Max),
            floating = floating,
            underline = underline,
        )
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
