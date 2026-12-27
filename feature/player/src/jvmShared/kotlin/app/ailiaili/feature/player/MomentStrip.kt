package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.formatClock

@Composable
internal fun MomentStrip(notes: List<TimeNote>, onJump: (TimeNote) -> Unit, onEdit: (TimeNote) -> Unit) {
    val state = rememberLazyListState()
    StageLazyRow(
        state = state, modifier = Modifier.fillMaxWidth().smoothWheelScroll(state, LocalWheelSpeed.current),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            val time = formatClock(note.playback.positionMs)
            Row(Modifier.aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium), verticalAlignment = Alignment.CenterVertically) {
                StageButton(
                    { onJump(note) },
                    Modifier.semantics { onClick(label = "跳到 $time", action = null) },
                    padding = PaddingValues(start = 12.dp, end = 4.dp),
                ) {
                    Text(time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (note.text.isNotBlank()) Text(note.text, Modifier.padding(start = 8.dp).widthIn(max = 155.dp),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AliStageIconButton(Icons.Filled.Edit, "编辑 $time 的笔记", { onEdit(note) })
            }
        }
    }
}
