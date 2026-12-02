package app.ailiaili.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton

@Composable
internal fun FavoritePageNavigation(page: Int, total: Int, hasNext: Boolean, enabled: Boolean, onPage: (Int) -> Unit) {
    var jump by remember { mutableStateOf(false) }
    val label = if (total > 0) "$page / $total" else "第 $page 页"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        AliStageIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "上一页", { onPage(page - 1) }, enabled = enabled && page > 1)
        if (total > 1) TextButton(onClick = { jump = true }, enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "第 $page 页，共 $total 页，跳至指定页" }) {
            Text(label)
            Icon(Icons.Filled.ExpandMore, null)
        } else Text(label, style = MaterialTheme.typography.labelLarge)
        AliStageIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "下一页", { onPage(page + 1) }, enabled = enabled && hasNext)
    }
    if (!jump) return
    var input by remember(page) {
        val text = page.toString()
        mutableStateOf(TextFieldValue(text, TextRange(0, text.length)))
    }
    val focus = remember { FocusRequester() }
    val target = input.text.toIntOrNull()?.takeIf { it in 1..total }
    fun choose(value: Int) {
        jump = false
        if (value != page && enabled) onPage(value)
    }
    AliStageDialog(
        onDismissRequest = { jump = false },
        title = { Text("跳至指定页") },
        text = {
            LaunchedEffect(focus) { focus.requestFocus() }
            Column {
                OutlinedTextField(input, { if (it.text.all(Char::isDigit)) input = it }, Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text("页码") }, supportingText = { Text("1 到 $total 页") },
                    singleLine = true, isError = input.text.isNotEmpty() && target == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { target?.let(::choose) }),
                )
                Row {
                    TextButton(onClick = { choose(1) }, enabled = enabled && page != 1) { Text("首页") }
                    TextButton(onClick = { choose(total) }, enabled = enabled && page != total) { Text("末页") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { target?.let(::choose) }, enabled = enabled && target != null) { Text("跳转") } },
        dismissButton = { TextButton(onClick = { jump = false }) { Text("取消") } },
    )
}
