package app.ailiaili.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.VideoListRow
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.QueueItem
import app.ailiaili.core.model.formatSeconds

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
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${current + 1} / ${queue.size}", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            AliStageIconButton(Icons.Filled.Close, "关闭$title", onClose)
        }
        LazyColumn(Modifier.weight(1f).smoothWheelScroll(list, LocalWheelSpeed.current), state = list) {
            itemsIndexed(queue) { index, item ->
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
