package app.ailiaili.feature.player

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime

internal enum class RelatedOrder(val label: String) {
    Default("综合"), Plays("最多播放"), Recent("最新")
}

internal enum class RelatedLength(val label: String) {
    All("全部"), Short("≤ 3 分钟"), Medium("3–10 分钟"), LongVideo("> 10 分钟");

    fun accepts(seconds: Int) = when (this) {
        All -> true
        Short -> seconds in 1..180
        Medium -> seconds in 181..600
        LongVideo -> seconds > 600
    }
}

internal class RelatedBrowser {
    var order by mutableStateOf(RelatedOrder.Default)
    var length by mutableStateOf(RelatedLength.All)
    var query by mutableStateOf("")
    var searching by mutableStateOf(false)
    val scroll = LazyListState()
    val searchScroll = LazyListState()

    fun closeSearch() {
        searching = false
        length = RelatedLength.All
        query = ""
    }

    fun results(items: List<VideoItem>): List<VideoItem> {
        val words = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
        val matches = items.filter { video ->
            length.accepts(video.durationSec) && words.all {
                video.title.contains(it, true) || video.author.contains(it, true) || video.bvid.contains(it, true)
            }
        }
        return when (order) {
            RelatedOrder.Default -> matches
            RelatedOrder.Plays -> matches.sortedByDescending { it.viewCount }
            RelatedOrder.Recent -> matches.sortedByDescending { it.pubdate }
        }
    }
}

@Composable
internal fun SideSearch(
    title: String,
    placeholder: String,
    query: String,
    onChange: (String) -> Unit,
    onFocus: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    DisposableEffect(Unit) { onDispose { onFocus(false) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BiliSearchField(query, onChange, null, placeholder,
            Modifier.weight(1f).onFocusChanged { onFocus(it.hasFocus) }.focusGroup(),
            accessibilityLabel = "搜索$title", autoFocus = true)
        AliStageIconButton(Icons.Filled.Close, "退出${title}搜索", onClose)
    }
}

@Composable
internal fun PlayerRelated(
    browser: RelatedBrowser,
    items: List<VideoItem>,
    busy: Boolean,
    failed: Boolean,
    retry: () -> Unit,
    onOpen: (VideoItem) -> Unit,
    onSpace: (Long) -> Unit,
    onCopy: (VideoItem) -> Unit,
    onFocus: (Boolean) -> Unit,
    progress: (VideoItem) -> Float?,
    modifier: Modifier = Modifier,
    introduction: (@Composable () -> Unit)? = null,
) {
    val allowed = rememberFilteredVideos(items)
    val results = remember(allowed, browser.order, browser.query, browser.length) { browser.results(allowed) }
    val list = if (browser.searching) browser.searchScroll else browser.scroll
    val first = if (introduction == null) 0 else 1
    val colors = MaterialTheme.colorScheme
    @Composable
    fun Tools() {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
            if (browser.searching) {
                SideSearch("推荐", "标题、UP 主或 BV 号", browser.query, {
                    browser.query = it
                    list.requestScrollToItem(0)
                }, onFocus, browser::closeSearch)
                AliStageTabs(RelatedLength.entries.map { it.label }, browser.length.ordinal, {
                    browser.length = RelatedLength.entries[it]
                    list.requestScrollToItem(0)
                }, Modifier.fillMaxWidth().padding(top = 5.dp))
                Text("匹配 ${results.size} / ${allowed.size} 条", style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 6.dp))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AliStageTabs(RelatedOrder.entries.map { it.label }, browser.order.ordinal, {
                        browser.order = RelatedOrder.entries[it]
                        list.requestScrollToItem(first)
                    }, Modifier.weight(1f))
                    AliStageIconButton(Icons.Filled.Search, "查找和筛选推荐", {
                        browser.searchScroll.requestScrollToItem(0)
                        browser.searching = true
                    })
                }
            }
        }
    }
    Column(modifier) {
        if (introduction == null || browser.searching) Tools()
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val cover = (maxWidth * .30f).coerceIn(84.dp, 132.dp)
            LazyColumn(Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current), state = list,
                contentPadding = PaddingValues(bottom = 10.dp)) {
                if (introduction != null && !browser.searching) {
                    item("intro") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            introduction()
                            BiliSectionTitle("相关推荐")
                        }
                    }
                    item("sort") { Tools() }
                }
                if (results.isEmpty()) item("notice") {
                    val placeholder = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 24.dp)
                    when {
                        busy -> BiliLoadingState(placeholder, "加载推荐中…")
                        failed -> BiliErrorState("推荐加载失败", retry, placeholder)
                        allowed.isEmpty() -> BiliEmptyState(if (items.isEmpty()) "暂无相关推荐" else "推荐已被内容规则过滤",
                            modifier = placeholder)
                        else -> Column(placeholder, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("没有符合条件的推荐", color = colors.onSurfaceVariant)
                            TextButton({ browser.closeSearch() }) { Text("查看全部推荐") }
                        }
                    }
                }
                items(results, key = { it.stableKey }) { video ->
                    VideoListRow(
                        title = video.title, cover = video.cover, badge = video.durationText,
                        onClick = { onOpen(video) }, aid = video.aid, ownerMid = video.ownerMid,
                        author = video.author, coverWidth = cover, coverProgress = progress(video),
                        menuButtonLabel = "推荐视频操作", compact = true,
                        meta = {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (video.author.isNotBlank()) Text(video.author, Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val metric = if (browser.order == RelatedOrder.Recent && video.pubdate > 0)
                                    formatRelativeTime(video.pubdate) else formatCount(video.viewCount).let { if (it.isBlank()) "" else "$it 播放" }
                                if (metric.isNotEmpty()) Text(if (video.author.isBlank()) metric else "·  $metric", style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant, maxLines = 1)
                            }
                        },
                        extraMenuItems = { close ->
                            if (video.ownerMid > 0) DropdownMenuItem(
                                text = { Text("查看 UP 主主页") },
                                onClick = { close(); onSpace(video.ownerMid) },
                            )
                            DropdownMenuItem(text = { Text("复制视频链接") }, onClick = { close(); onCopy(video) })
                        },
                    )
                }
                if (results.isNotEmpty()) item("end") {
                    Text("共 ${results.size} 条推荐", Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
