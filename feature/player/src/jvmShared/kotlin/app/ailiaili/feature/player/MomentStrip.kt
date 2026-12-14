package app.ailiaili.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.formatClock

@Composable
internal fun MomentStrip(notes: List<TimeNote>, onJump: (TimeNote) -> Unit, onEdit: (TimeNote) -> Unit) {
    val state = rememberLazyListState()
    LazyRow(
        state = state, modifier = Modifier.fillMaxWidth().smoothWheelScroll(state, LocalWheelSpeed.current),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            val time = formatClock(note.playback.positionMs)
            val source = remember { MutableInteractionSource() }
            Row(Modifier.aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.aliControlFeedback(source, leadingMark = true)
                        .clickable(source, null, role = Role.Button, onClickLabel = "跳到 $time") { onJump(note) }
                        .heightIn(min = 44.dp).padding(start = 12.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (note.text.isNotBlank()) Text(note.text, Modifier.widthIn(max = 155.dp),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AliStageIconButton(Icons.Filled.Edit, "编辑 $time 的笔记", { onEdit(note) })
            }
        }
    }
}
