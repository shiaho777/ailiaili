package app.ailiaili.feature.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStageTabs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliSearchEntry
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser

@Composable
internal fun HomeDiscovery(
    onSearch: () -> Unit,
    onOpenLink: (UrlHit) -> Unit,
    onHistory: () -> Unit,
    onOffline: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < (500 * fontScale).dp
        val searchHint = if (compact) "搜索视频或链接" else "搜索视频、直播、番剧或 UP 主"
        val openClipboard = {
            when (val hit = UrlParser.parse(clipboard.getText()?.text.orEmpty().trim())) {
                is UrlHit.Keyword -> QuickActions.showToast("请先复制 B 站链接或分享文案")
                else -> onOpenLink(hit)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BiliSearchEntry(searchHint, onSearch, Modifier.weight(1f))
            if (compact) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    BiliHeaderAction(Icons.Filled.MoreHoriz, "更多首页操作", { menu = true })
                    AliStageMenu(menu, { menu = false }) {
                        HomeMenuEntry("粘贴链接", Icons.Filled.Link) { menu = false; openClipboard() }
                        HomeMenuEntry("历史", Icons.Filled.History) { menu = false; onHistory() }
                        HomeMenuEntry("离线缓存", Icons.Filled.Download) { menu = false; onOffline() }
                    }
                }
            } else {
                BiliHeaderAction(Icons.Filled.Link, "粘贴链接", openClipboard)
                BiliHeaderAction(Icons.Filled.History, "历史", onHistory)
                BiliHeaderAction(Icons.Filled.Download, "离线缓存", onOffline)
            }
        }
    }
}

@Composable
internal fun HomeChannelTabs(vm: HomeViewModel, modifier: Modifier, floating: Boolean = false) {
    val scroll = rememberScrollState()
    val selected = vm.tab.ordinal
    BoxWithConstraints(modifier) {
        AliStageTabs(
            labels = HomeTab.entries.map { it.label },
            selected = selected,
            onSelect = { vm.select(HomeTab.entries[it]) },
            modifier = Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).width(IntrinsicSize.Max),
            floating = floating,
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
internal fun HomeMenuEntry(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
    )
}
