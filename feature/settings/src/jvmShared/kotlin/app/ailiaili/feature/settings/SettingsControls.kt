package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import kotlin.math.roundToInt

internal val qualities = listOf(120, 116, 112, 80, 64, 32, 16)

@Composable
internal fun SettingsCard(
    title: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AliStagePanel(modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 6.dp)) {
        if (title != null) {
            val colors = MaterialTheme.colorScheme
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 46.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = colors.primary)
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                action?.invoke()
            }
            SettingsDivider()
        }
        content()
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .48f))
}

@Composable
internal fun ChoiceLine(
    title: String, labels: List<String>, selected: Int,
    modifier: Modifier = Modifier, hint: String? = null, onSelect: (Int) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        val controls: @Composable () -> Unit = {
            AliStageTabs(labels, selected, onSelect, Modifier.fillMaxWidth().semantics { contentDescription = title })
        }
        val label: @Composable ColumnScope.() -> Unit = {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val width = 92.dp * labels.size
        if (maxWidth >= width + 176.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), content = label)
                Box(Modifier.width(width)) { controls() }
            }
        } else Column(Modifier.padding(top = 5.dp)) { label(); controls() }
    }
}

@Composable
internal fun <T> ChoicePicker(
    title: String, value: T, options: List<T>, label: (T) -> String, modifier: Modifier = Modifier,
    hint: String? = null, choose: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    BiliSettingsRow(title, modifier, supporting = hint, onClick = { expanded = true }) {
        Text(label(value), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Icon(Icons.Filled.ExpandMore, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
    }
    if (expanded) AliStageDialog(
        onDismissRequest = { expanded = false },
        title = { Text(title) },
        confirmButton = { TextButton(onClick = { expanded = false }) { Text("取消") } },
        text = {
            LazyColumn(Modifier.heightIn(max = 350.dp)) {
                items(options) { item ->
                    AliStageMenuOption(label(item), item == value) {
                        expanded = false
                        if (item != value) choose(item)
                    }
                }
            }
        },
    )
}

@Composable
internal fun PrecisionSlider(
    title: String, value: Int, range: IntRange, suffix: String, modifier: Modifier = Modifier,
    step: Int = 1, preview: (Int) -> Unit = {}, save: (Int) -> Unit,
) {
    var draft by remember(value) { mutableIntStateOf(value) }
    val source = remember { MutableInteractionSource() }
    val dragging by source.collectIsDraggedAsState()
    val diameter by animateDpAsState(if (dragging) 21.dp else 16.dp, aliSpring(AliSpring.Snappy))
    val colors = MaterialTheme.colorScheme
    fun change(next: Int) {
        draft = next.coerceIn(range)
        preview(draft)
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            AliStageIconButton(Icons.Filled.Remove, "减小$title", { change(draft - step); save(draft) }, enabled = draft > range.first)
            Text("$draft$suffix", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            AliStageIconButton(Icons.Filled.Add, "增大$title", { change(draft + step); save(draft) }, enabled = draft < range.last)
        }
        Slider(
            value = draft.toFloat(),
            onValueChange = { change(range.first + ((it - range.first) / step).roundToInt() * step) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = if (step > 1) (range.last - range.first) / step - 1 else 0,
            onValueChangeFinished = { save(draft) },
            interactionSource = source,
            thumb = {
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(diameter).background(colors.primary, CircleShape)
                        .border(2.dp, colors.surface, CircleShape))
                }
            },
            track = {
                val fraction = (draft - range.first).toFloat() / (range.last - range.first)
                Box(Modifier.fillMaxWidth().height(6.dp).background(colors.surfaceContainerHighest, CircleShape)) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(colors.primary, CircleShape))
                }
            },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
        )
    }
}

@Composable
internal fun ConfirmSetting(
    title: String, message: String, action: String, dismiss: () -> Unit, confirm: () -> Unit,
) {
    AliStageDialog(
        onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
        confirmButton = { BiliPrimaryButton({ dismiss(); confirm() }) { Text(action) } },
    )
}

@Composable
internal fun EditSetting(
    title: String, current: String, summary: String, hint: String, modifier: Modifier = Modifier,
    multiline: Boolean = false, validate: (String) -> String? = { null }, save: (String) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    BiliSettingsRow(title, modifier, supporting = summary, onClick = { editing = true }) {
        Icon(Icons.Filled.Edit, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
    }
    if (editing) {
        var draft by remember { mutableStateOf(current) }
        val error = remember(draft) { validate(draft.trim()) }
        AliStageDialog(
            onDismissRequest = { editing = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(hint)
                    OutlinedTextField(
                        draft, { draft = it }, Modifier.fillMaxWidth().semantics { contentDescription = title },
                        singleLine = !multiline, minLines = if (multiline) 4 else 1, maxLines = if (multiline) 7 else 1,
                        isError = error != null,
                        trailingIcon = if (draft.isEmpty()) null else {
                            { AliStageIconButton(Icons.Filled.Clear, "清空", { draft = "" }) }
                        },
                    )
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("取消") } },
            confirmButton = {
                BiliPrimaryButton(
                    { save(draft.trim()); editing = false; QuickActions.showToast("已保存$title") },
                    enabled = error == null && draft.trim() != current,
                ) { Text("保存") }
            },
        )
    }
}
