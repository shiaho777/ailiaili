package app.ailiaili.feature.space

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*

@Composable
private fun Picker(label: String, options: List<String>, index: Int, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(options[index])
            Icon(Icons.Filled.ArrowDropDown, label, Modifier.size(18.dp))
        }
        AliStageMenu(open, { open = false }) {
            options.forEachIndexed { i, option ->
                AliStageMenuOption(option, index == i) {
                    open = false
                    select(i)
                }
            }
        }
    }
}

@Composable
internal fun BrowseTools(pane: SpacePane, matches: Int, loaded: Int, top: () -> Unit) {
    val feed = pane.id == "posts"
    val options = when (pane.id) {
        "posts" -> listOf("全部", "视频", "图文", "转发")
        "sets" -> listOf("全部", "合集", "系列")
        else -> listOf("全部", "非空")
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { index, label ->
            BiliFilterChip(pane.filter == index, { pane.filter = index; top() }, { Text(label) })
        }
        Spacer(Modifier.weight(1f))
        if (LocalWindowForm.current.useRail) {
            Text(if (matches == loaded) "已加载 $loaded" else "匹配 $matches / $loaded",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!feed) Picker("排列方式", listOf("默认顺序", "视频最多"), if (pane.byCount) 1 else 0) {
            pane.byCount = it == 1
            top()
        }
    }
}

internal fun balancedColumns(capacity: Int, size: Int): Int {
    if (size <= capacity || size > capacity * 2 || size % capacity != 1) return capacity
    return (size + 1) / 2
}

internal fun playableVideos(videos: List<VideoItem>) = videos.filter { !it.isLive && it.bvid.isNotBlank() }

@Composable
internal fun VideoTools(
    pane: VideoPane, videos: List<VideoItem>, wide: Boolean, top: () -> Unit, play: (List<VideoItem>) -> Unit,
) {
    val queue = remember(videos) { playableVideos(videos) }
    val active = !pane.pending && queue.isNotEmpty()
    val sorts = listOf("pubdate", "click", "stow")
    val names = listOf("最新发布", "最多播放", "最多收藏")
    val lengths = VideoLength.entries
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        val spacious = maxWidth >= 720.dp && wide
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pane.id == "videos") {
                    fun sort(index: Int) {
                        pane.submit(sorts[index])
                        top()
                    }
                    if (spacious) names.forEachIndexed { index, title ->
                        BiliFilterChip(pane.order == sorts[index], { sort(index) }, { Text(title) })
                    } else Picker("投稿排序", names, sorts.indexOf(pane.order), ::sort)
                } else Picker("播放顺序", listOf("默认顺序", "已加载倒序"), if (pane.reverse) 1 else 0) {
                    pane.reverse = it == 1
                    top()
                }
                Picker("筛选时长", lengths.map { it.label }, pane.length.ordinal) {
                    pane.length = lengths[it]
                    top()
                }
            }
            FlowRow(verticalArrangement = Arrangement.Center) {
                val total = pane.pager.total
                if (pane.id != "videos" && pane.pager.more && !pane.pending && pane.pager.rows.isNotEmpty()) {
                    TextButton({
                        if (pane.loadingAll) pane.pager.cancel()
                        else if (pane.pager.error != null) pane.pager.load()
                        pane.loadingAll = !pane.loadingAll
                    }) { Text(if (pane.loadingAll) "停止 · ${pane.pager.rows.size}" else "加载全部") }
                } else if (spacious && total > 0 && !pane.pending) {
                    Text("共 $total 个", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 10.dp))
                }
                BiliHeaderAction(Icons.Filled.PlayArrow, if (pane.pending) "查找中" else "播放当前 ${queue.size} 个",
                    { play(queue) }, showLabel = true, enabled = active)
                AliStageIconButton(Icons.Filled.Shuffle, "随机播放当前结果", { play(queue.shuffled()) }, enabled = active && queue.size > 1)
                AliStageIconButton(if (pane.list) Icons.Filled.GridView else Icons.AutoMirrored.Filled.ViewList,
                    if (pane.list) "切换网格" else "切换列表", { pane.list = !pane.list })
            }
        }
    }
}

internal fun LazyGridScope.videoItems(
    videos: List<VideoItem>, list: Boolean, vm: SpaceViewModel,
    onVideo: (VideoItem) -> Unit, onAuthor: (VideoItem) -> Unit,
) {
    items(videos, key = { it.stableKey }, span = if (list) ({ GridItemSpan(maxLineSpan) }) else null) { video ->
        val item by produceState(video, video) { value = vm.enriched(video) }
        if (!list) VideoCard(item, onVideo, onAuthor, Modifier.animateItem())
        else VideoLine(item, onVideo, panel = true)
    }
}

@Composable
internal fun VideoLine(item: VideoItem, onVideo: (VideoItem) -> Unit, panel: Boolean = false) {
    VideoListRow(
        item.title, item.cover, { onVideo(item) }, badge = item.durationText, panel = panel,
        coverWidth = if (LocalWindowForm.current.useRail) 154.dp else 112.dp,
        author = item.author, ownerMid = item.ownerMid, aid = item.aid,
        meta = {
            if (item.author.isNotBlank()) Text(item.author, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MetaRow(listOfNotNull(
                if (item.viewCount > 0) MetaSpec(Icons.Filled.PlayArrow, formatCount(item.viewCount), MetricTone.Play) else null,
                if (item.pubdate > 0) MetaSpec(Icons.Filled.Schedule, formatRelativeTime(item.pubdate)) else null,
            ))
        },
    )
}
