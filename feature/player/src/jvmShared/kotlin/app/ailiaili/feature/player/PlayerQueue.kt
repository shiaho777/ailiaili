package app.ailiaili.feature.player

import app.ailiaili.core.designsystem.StageLazyColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliSectionTitle
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.StageValue
import app.ailiaili.core.designsystem.VideoListRow
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.stageIcon
import app.ailiaili.core.model.Episode
import app.ailiaili.core.model.QueueItem
import app.ailiaili.core.model.formatSeconds
import kotlinx.coroutines.launch

@Composable
internal fun PlayerQueue(
    queue: List<QueueItem>,
    current: Int,
    season: Boolean,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState((current - 1).coerceAtLeast(0))
    LaunchedEffect(current) {
        if (list.layoutInfo.visibleItemsInfo.none { it.index == current }) {
            list.scrollToItem((current - 1).coerceAtLeast(0))
        }
    }
    val title = if (season) "选集" else "播放队列"
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            StageValue("${current + 1} / ${queue.size}", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            AliStageIconButton(stageIcon("x"), "关闭$title", onClose, Modifier.size(52.dp), emphasized = true, iconSize = 22.dp)
        }
        StageLazyColumn(Modifier.weight(1f).smoothWheelScroll(list, LocalWheelSpeed.current), state = list) {
            itemsIndexed(queue, key = { index, item -> "${item.bvid}:${item.cid}:$index" }) { index, item ->
                val active = index == current
                VideoListRow(
                    title = item.title.ifBlank { item.bvid }, cover = item.cover, coverWidth = 72.dp,
                    coverPlaceholder = false, videoActions = false, selected = active,
                    badge = if (item.durationSec > 0) formatSeconds(item.durationSec) else "",
                    onClick = { onSelect(index) },
                    meta = {
                        val label = if (active) "当前条目" else "${index + 1} / ${queue.size}"
                        Text(item.author.takeIf(String::isNotBlank)?.let { "$label · $it" } ?: label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                )
            }
        }
    }
}

@Composable
internal fun CollectionEpisodes(
    title: String,
    episodes: List<Episode>,
    current: Int,
    state: LazyListState,
    progress: CollectionProgress,
    onSelect: (Episode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title.ifBlank { "合集" }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (current >= 0) {
                BiliTextButton(onClick = { scope.launch { state.scrollToItem(current) } }) {
                    Text("定位当前  ${current + 1}/${episodes.size}", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Text("共 ${episodes.size} 集", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        progress.suggestion?.let { suggestion ->
            BiliTextButton(onClick = { onSelect(episodes[suggestion.index]) }, modifier = Modifier.fillMaxWidth()) {
                Text(suggestion.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        StageLazyColumn(Modifier.weight(1f).smoothWheelScroll(state, LocalWheelSpeed.current), state = state) {
            itemsIndexed(episodes, key = { index, episode -> "${episode.bvid}:${episode.cid}:$index" }) { index, episode ->
                Column {
                    val playing = index == current
                    val label = if (playing) "正在播放" else progress.label(index)
                    if (episode.section.isNotBlank() && episode.section != episodes.getOrNull(index - 1)?.section) {
                        BiliSectionTitle(episode.section, Modifier.padding(horizontal = 16.dp))
                    }
                    VideoListRow(
                        title = episode.title,
                        cover = episode.cover,
                        selected = playing,
                        onClick = { if (!playing) onSelect(episode) },
                        coverWidth = 88.dp,
                        coverPlaceholder = false,
                        leading = {
                            Text(
                                (episode.index.takeIf { it > 0 } ?: (index + 1)).toString(),
                                Modifier.width(32.dp), style = MaterialTheme.typography.bodySmall,
                                color = if (playing) colors.primary else colors.onSurfaceVariant,
                            )
                        },
                        meta = if (label == null) null else {
                            {
                                Text(label, style = MaterialTheme.typography.labelMedium,
                                    color = if (playing) colors.primary else colors.onSurfaceVariant,
                                    fontWeight = if (playing) FontWeight.Bold else FontWeight.Normal)
                            }
                        },
                    )
                }
            }
        }
    }
}
