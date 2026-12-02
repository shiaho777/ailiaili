package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
fun rememberContentFilterEditor(): () -> Unit {
    var open by remember { mutableStateOf(false) }
    if (open) ContentFilterDialog(onDismiss = { open = false })
    return remember { { open = true } }
}

@Composable
private fun ContentFilterDialog(onDismiss: () -> Unit) {
    val session by AppGraph.repo.session.collectAsState()
    key(session.dedeUserId, session.loggedIn) {
        FilterEditor(session.loggedIn, onDismiss)
    }
}

@Composable
private fun FilterEditor(loggedIn: Boolean, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(ContentFilter.rules) }
    var showUps by remember { mutableStateOf(false) }
    var showTitles by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val state = rememberLazyListState()
    AliStageDialog(
        onDismissRequest = onDismiss,
        title = { Text("内容屏蔽") },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 460.dp).smoothWheelScroll(state, LocalWheelSpeed.current),
                state = state,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "keywords") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("多个关键词用空格或逗号隔开，匹配任意一个就隐藏。", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            draft.title, { draft = draft.copy(title = it) }, Modifier.fillMaxWidth(),
                            label = { Text("标题关键词") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )
                        OutlinedTextField(
                            draft.up, { draft = draft.copy(up = it) }, Modifier.fillMaxWidth(),
                            label = { Text("UP 主名称关键词") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        )
                    }
                }
                if (draft.blockedUps.isNotEmpty()) {
                    item(key = "authors") {
                        RuleSection("已屏蔽的 UP 主", draft.blockedUps.size, showUps) { showUps = !showUps }
                    }
                    if (showUps) items(draft.blockedUps) { rule ->
                        RuleRow(rule.name.ifBlank { "UID ${rule.mid}" }) {
                            draft = draft.copy(blockedUps = draft.blockedUps - rule)
                        }
                    }
                }
                if (draft.blockedTitles.isNotEmpty()) {
                    item(key = "titles") {
                        RuleSection("已屏蔽的标题", draft.blockedTitles.size, showTitles) { showTitles = !showTitles }
                    }
                    if (showTitles) items(draft.blockedTitles, key = { "title-$it" }) { title ->
                        RuleRow(title) { draft = draft.copy(blockedTitles = draft.blockedTitles - title) }
                    }
                }
                if (loggedIn) item(key = "import") {
                    Column {
                        TextButton(enabled = !importing, onClick = {
                            importing = true
                            importMessage = null
                            scope.launch {
                                val result = AppGraph.repo.blockedUsers()
                                ensureActive()
                                result.onSuccess { incoming ->
                                    val updated = draft.withImportedUps(incoming)
                                    val count = updated.blockedUps.size - draft.blockedUps.size
                                    draft = updated
                                    importMessage = when {
                                        count > 0 -> "已添加 $count 位 UP 主，应用后生效"
                                        updated.blockedUps.size >= 200 -> "已达到 200 位 UP 主上限"
                                        else -> "没有新的屏蔽项"
                                    }
                                }.onFailure { importMessage = it.message ?: "导入失败，请重试" }
                                importing = false
                            }
                        }) { Text(if (importing) "正在导入…" else "导入 B 站黑名单") }
                        importMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                if (draft != ContentRules()) item(key = "clear") {
                    TextButton(onClick = {
                        draft = ContentRules()
                        importMessage = null
                    }, enabled = !importing) {
                        Text("清空全部规则", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !importing && draft != ContentFilter.rules, onClick = {
                ContentFilter.applyRules(draft)
                onDismiss()
            }) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun RuleSection(title: String, count: Int, expanded: Boolean, onToggle: () -> Unit) {
    TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
        Text("$title · $count", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (expanded) "收起" else "展开")
    }
}

@Composable
private fun RuleRow(label: String, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        AliStageIconButton(Icons.Filled.Close, "移除屏蔽：$label", onRemove)
    }
}
