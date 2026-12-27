package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    content: @Composable () -> Unit,
) {
    SettingsGroup(modifier, title, icon = icon, action = action, content = content)
}

@Composable
internal fun ChoiceLine(
    title: String, labels: List<String>, selected: Int,
    modifier: Modifier = Modifier, hint: String? = null, onSelect: (Int) -> Unit,
) {
    AppearanceChoice(title, labels, selected, modifier, hint, onSelect)
}

@Composable
internal fun <T> ChoicePicker(
    title: String, value: T, options: List<T>, label: (T) -> String, modifier: Modifier = Modifier,
    hint: String? = null, choose: (T) -> Unit,
) {
    SettingsPicker(title, options.map(label), options.indexOf(value), label(value), modifier, hint) { choose(options[it]) }
}

@Composable
internal fun PrecisionSlider(
    title: String, value: Int, range: IntRange, suffix: String, modifier: Modifier = Modifier,
    step: Int = 1, preview: (Int) -> Unit = {}, save: (Int) -> Unit,
) {
    var draft by remember(value) { mutableIntStateOf(value) }
    fun change(next: Int) {
        draft = next.coerceIn(range)
        preview(draft)
    }
    SettingsSlider(title, draft, suffix, range, step, modifier,
        change = { change(range.first + ((it - range.first).toFloat() / step).roundToInt() * step) },
        commit = { save(draft) },
    )
}

@Composable
internal fun ConfirmSetting(
    title: String, message: String, action: String, dismiss: () -> Unit, confirm: () -> Unit,
) {
    AliStageDialog(
        onDismissRequest = dismiss, heading = title, text = { Text(message) },
        secondary = StageAction("取消", onClick = dismiss),
        primary = StageAction(action) { dismiss(); confirm() },
    )
}

@Composable
internal fun EditSetting(
    title: String, current: String, summary: String, hint: String, modifier: Modifier = Modifier,
    multiline: Boolean = false, validate: (String) -> String? = { null }, save: (String) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(current) }
    BiliSettingsRow(title, modifier, supporting = summary, onClick = { draft = current; editing = true }) {
        Icon(Icons.Filled.Edit, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
    }
    val error = remember(editing, draft) { if (editing) validate(draft.trim()) else null }
    AliStageDialog(
        visible = editing,
        onDismissRequest = { editing = false },
        heading = title,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = appearanceFlingBehavior()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hint)
                BiliInput(
                    draft, { draft = it },
                    Modifier.fillMaxWidth().semantics { contentDescription = title },
                    placeholder = title, singleLine = !multiline, maxLines = if (multiline) 7 else 1,
                    clearButton = true, error = error,
                )
            }
        },
        secondary = StageAction("取消") { editing = false },
        primary = StageAction("保存", enabled = error == null && draft.trim() != current) {
            save(draft.trim())
            editing = false
            QuickActions.showToast("已保存$title")
        },
    )
}
