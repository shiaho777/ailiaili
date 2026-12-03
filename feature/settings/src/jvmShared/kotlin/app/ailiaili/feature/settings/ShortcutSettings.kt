package app.ailiaili.feature.settings

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.BiliSettingsLabel
import app.ailiaili.core.designsystem.BiliSettingsRow
import app.ailiaili.core.designsystem.shortcutChord
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.isDesktopShortcutBinding
import app.ailiaili.core.model.shortcutBinding
import app.ailiaili.core.model.shortcutLabel
import app.ailiaili.core.model.shortcutBindingLabel
import app.ailiaili.core.model.shortcutConflict

@Composable
internal fun ShortcutSettings(
    bindings: Map<DesktopShortcut, String>,
    onUpdate: (Map<DesktopShortcut, String>) -> Unit,
) {
    var editing by remember { mutableStateOf<DesktopShortcut?>(null) }
    SettingsCard {
        BiliSettingsLabel("窗口内快捷键", supporting = "点击一项录入按键。Esc 可返回或还原小窗，Ctrl / ⌘ + K 打开搜索。")
        BiliSettingsRow(
            title = "恢复全部默认",
            onClick = if (bindings.isEmpty()) null else { { onUpdate(emptyMap()) } },
        )
    }
    SettingsCard {
        DesktopShortcut.entries.forEach { action ->
            BiliSettingsRow(
                title = action.title,
                onClick = { editing = action },
                trailing = {
                    Text(
                        bindings.shortcutLabel(action) ?: "未设置",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
        }
    }
    editing?.let { action ->
        CaptureShortcut(
            action = action,
            bindings = bindings,
            onDismiss = { editing = null },
            onSave = { binding ->
                onUpdate(if (binding == action.defaultBinding) bindings - action else bindings + (action to binding))
                editing = null
            },
        )
    }
}

@Composable
private fun CaptureShortcut(
    action: DesktopShortcut,
    bindings: Map<DesktopShortcut, String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var candidate by remember(action) { mutableStateOf(bindings.shortcutBinding(action)) }
    var invalid by remember(action) { mutableStateOf(false) }
    val conflict = bindings.shortcutConflict(action, candidate)
    val focus = remember { FocusRequester() }
    AliStageDialog(
        onDismissRequest = onDismiss,
        title = { Text(action.title) },
        properties = DialogProperties(dismissOnBackPress = false),
        text = {
            LaunchedEffect(action) { focus.requestFocus() }
            Column(
                Modifier.focusRequester(focus).onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> onDismiss()
                        Key.Tab, Key.Enter -> return@onPreviewKeyEvent false
                        Key.Backspace, Key.Delete -> {
                            candidate = ""
                            invalid = false
                        }
                        else -> event.shortcutChord()?.let { binding ->
                            invalid = !isDesktopShortcutBinding(binding)
                            if (!invalid) candidate = binding
                        }
                    }
                    true
                }.focusable(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("按下要使用的键或组合键，按 Delete 或退格清空。")
                Text(shortcutBindingLabel(candidate), style = MaterialTheme.typography.titleLarge)
                when {
                    invalid -> Text("这个组合键已保留", color = MaterialTheme.colorScheme.error)
                    conflict != null -> Text("已用于「${conflict.title}」", color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { candidate = ""; invalid = false }) { Text("清空") }
                    TextButton(onClick = { candidate = action.defaultBinding; invalid = false }) { Text("恢复默认") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        confirmButton = {
            TextButton(enabled = !invalid && conflict == null, onClick = { onSave(candidate) }) { Text("保存") }
        },
    )
}
