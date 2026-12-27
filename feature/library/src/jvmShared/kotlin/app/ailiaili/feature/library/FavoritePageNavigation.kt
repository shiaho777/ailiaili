package app.ailiaili.feature.library

import app.ailiaili.core.designsystem.StageOverlayWhen
import app.ailiaili.core.designsystem.StageAction
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliFormField
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial

@Composable
internal fun FavoritePageNavigation(page: Int, total: Int, hasNext: Boolean, enabled: Boolean, onPage: (Int) -> Unit) {
    var jump by remember { mutableStateOf(false) }
    val label = if (total > 0) "$page / $total" else "第 $page 页"
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.aliMaterial(AliMaterial.Floating, CircleShape).padding(horizontal = 3.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AliStageIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "上一页", { onPage(page - 1) }, enabled = enabled && page > 1)
            if (total > 1) {
                Row(
                    Modifier
                        .heightIn(min = 38.dp)
                        .clip(CircleShape)
                        .aliControlFeedback(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = { jump = true },
                        )
                        .semantics { contentDescription = "第 $page 页，共 $total 页，跳至指定页" }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        label,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                    Icon(
                        Icons.Filled.ExpandMore,
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
            AliStageIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "下一页", { onPage(page + 1) }, enabled = enabled && hasNext)
        }
    }
    StageOverlayWhen(jump) {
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
            heading = "跳至指定页",
            text = {
                LaunchedEffect(focus) { focus.requestFocus() }
                Column {
                    BiliFormField(input, { if (it.text.all(Char::isDigit)) input = it }, Modifier.fillMaxWidth().focusRequester(focus),
                        label = { Text("页码") }, supportingText = { Text("1 到 $total 页") },
                        singleLine = true, isError = input.text.isNotEmpty() && target == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { target?.let(::choose) }),
                    )
                    Row {
                        BiliTextButton(onClick = { choose(1) }, enabled = enabled && page != 1) { Text("首页") }
                        BiliTextButton(onClick = { choose(total) }, enabled = enabled && page != total) { Text("末页") }
                    }
                }
            },
            primary = StageAction("跳转", enabled = enabled && target != null) { target?.let(::choose) },
            secondary = StageAction("取消") { jump = false },
        )
    }
}
