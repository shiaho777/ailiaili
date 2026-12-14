package app.ailiaili.feature.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*

@Composable
internal fun CreatorRow(row: ShelfCreator, active: Boolean, choose: (String) -> Unit, onSpace: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
        .clip(MaterialTheme.shapes.medium).background(if (active) colors.primaryContainer else Color.Transparent)
        .semantics { selected = active }.mineButton("筛选${row.name}的视频") { choose(row.key) }
        .padding(start = 9.dp, end = 3.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(36.dp).background(if (active) colors.primary else colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center) {
            Text(row.name.take(row.name.offsetByCodePoints(0, 1)), style = MaterialTheme.typography.titleSmall,
                color = if (active) colors.onPrimary else colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            Text("${row.videos} 个视频" + if (row.notes > 0) " · ${row.notes} 条笔记" else "",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (row.mid > 0) AliStageIconButton(Icons.Filled.OpenInNew, "进入${row.name}的空间", { onSpace(row.mid) })
    }
}

@Composable
internal fun CreatorPicker(
    creators: List<ShelfCreator>, current: ShelfCreator?, choose: (String) -> Unit, onSpace: (Long) -> Unit, close: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val rows = remember(creators, query) { creators.filter { it.name.contains(query.trim(), ignoreCase = true) } }
    AliStageDialog(
        onDismissRequest = close,
        title = { Text("按 UP 主回看") },
        text = {
            BoxWithConstraints {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = (maxHeight - 64.dp).coerceIn(80.dp, 440.dp))) {
                    if (creators.size > 6) item {
                        BiliSearchField(query, { query = it }, null, "输入 UP 主名称", accessibilityLabel = "查找 UP 主")
                    }
                    if (rows.isEmpty()) item { Text("没有匹配的 UP 主", Modifier.padding(16.dp)) }
                    items(rows, key = { it.key }) { row -> CreatorRow(row, current == row, choose, { close(); onSpace(it) }) }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("关闭") } },
    )
}
