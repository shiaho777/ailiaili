package app.ailiaili.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoLength

internal class FeedDirectoryState {
    var query by mutableStateOf("")
    var duration by mutableStateOf(VideoLength.Any)
    var typing by mutableStateOf(false)
    val filtered get() = query.isNotBlank() || duration != VideoLength.Any
    val scroll = LazyListState()
    private var followed = -1

    fun follow(page: Int) {
        if (page == followed) return
        followed = page
        if (!filtered) scroll.requestScrollToItem((page - 1).coerceAtLeast(0))
    }

    fun locate(page: Int) {
        query = ""
        duration = VideoLength.Any
        scroll.requestScrollToItem((page - 1).coerceAtLeast(0))
    }
}

@Composable
internal fun FeedDirectory(
    items: List<VideoItem>, page: Int, queue: HomeQueue, modifier: Modifier,
    onClose: () -> Unit, state: FeedDirectoryState = remember { FeedDirectoryState() },
    sheet: Boolean = true, onJump: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val live = items.firstOrNull()?.isLive == true
    val shown = remember(items, state.query, state.duration) { items.findInFeed(state.query, state.duration) }
    val positions = remember(items) { items.withIndex().associate { it.value.stableKey to it.index } }
    val selected = remember(queue.items) { queue.items.mapTo(hashSetOf()) { it.bvid } }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(page, state) { state.follow(page) }
    DisposableEffect(state) { onDispose { state.typing = false } }
    fun locate() {
        focus.clearFocus()
        state.locate(page)
    }

    Column(modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large).padding(horizontal = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("片流目录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(if (state.filtered) "匹配 ${shown.size} 条" else "${page + 1} / ${items.size}",
                Modifier.weight(1f).padding(start = 9.dp), maxLines = 1,
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            AliStageIconButton(Icons.Filled.MyLocation, "定位当前视频", ::locate)
            if (sheet) AliStageIconButton(Icons.Filled.Close, "关闭目录", onClose)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BiliSearchField(state.query, {
                state.query = it
                state.scroll.requestScrollToItem(0)
            }, null, if (live) "查找直播间或主播" else "标题、UP 主或 BV 号",
                Modifier.weight(1f).onFocusChanged { state.typing = it.isFocused }, accessibilityLabel = "查找片流目录")
            if (!live) Box {
                AliStageIconButton(Icons.Filled.FilterList, "按时长筛选目录", { menu = true },
                    selected = state.duration != VideoLength.Any)
                AliStageMenu(menu, { menu = false }) {
                    VideoLength.entries.forEach { length ->
                        AliStageMenuOption(length.label, state.duration == length) {
                            menu = false
                            state.duration = length
                            state.scroll.requestScrollToItem(0)
                        }
                    }
                }
            }
        }
        if (state.filtered) {
            val remaining = shown.count { !it.isLive && it.bvid !in selected }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(::locate) { Text("清除筛选") }
                Spacer(Modifier.weight(1f))
                if (!live && shown.isNotEmpty()) TextButton({ queue.append(shown) }, enabled = remaining > 0) {
                    Text(if (remaining == 0) "已全部选中" else "选入 $remaining 条")
                }
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("当前片流没有匹配项", color = colors.onSurfaceVariant)
            }
        } else LazyColumn(Modifier.weight(1f).smoothWheelScroll(state.scroll, LocalWheelSpeed.current), state = state.scroll,
            contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(shown, key = { _, video -> video.stableKey }) { _, video ->
                val index = positions.getValue(video.stableKey)
                MediaPickRow(video, index, page == index, Modifier, "切换到第 ${index + 1} 条", {
                    focus.clearFocus()
                    onJump(index)
                }, directory = true) {
                    if (!video.isLive) {
                        val chosen = video.bvid in selected
                        AliStageIconButton(if (chosen) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
                            if (chosen) "移出队列：${video.title}" else "加入队列：${video.title}",
                            { queue.toggle(video) }, Modifier.size(38.dp), selected = chosen)
                    }
                }
            }
        }
    }
}
