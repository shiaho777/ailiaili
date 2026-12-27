package app.ailiaili.feature.settings

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.BiliSettingsNote
import app.ailiaili.core.designsystem.BiliSettingsRow
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.designsystem.SettingsKeycap
import app.ailiaili.core.designsystem.StageOverlay
import app.ailiaili.core.designsystem.StageOverlayWhen
import app.ailiaili.core.designsystem.StageSegments
import app.ailiaili.core.designsystem.StageSwap
import app.ailiaili.core.designsystem.shortcutChord
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.isDesktopShortcutBinding
import app.ailiaili.core.model.shortcutBinding
import app.ailiaili.core.model.shortcutBindingLabel
import app.ailiaili.core.model.shortcutConflict
import app.ailiaili.core.model.shortcutLabel

@Composable
internal fun ShortcutSettings(
    bindings: Map<DesktopShortcut, String>,
    onUpdate: (Map<DesktopShortcut, String>) -> Unit,
) {
    var editing by remember { mutableStateOf<DesktopShortcut?>(null) }
    var query by remember { mutableStateOf("") }
    var changedOnly by remember { mutableStateOf(false) }
    var reset by remember { mutableStateOf(false) }
    val results = DesktopShortcut.entries.filter { action ->
        (!changedOnly || action in bindings) && listOf(
            action.title, bindings.shortcutBinding(action), bindings.shortcutLabel(action) ?: "未设置",
        ).any { it.contains(query.trim(), ignoreCase = true) }
    }
    SettingsCard("窗口内快捷键", Icons.Filled.Keyboard, action = {
        BiliTextButton(onClick = { reset = true }, enabled = bindings.isNotEmpty()) { Text("全部还原") }
    }) {
        BiliSearchField(query, { query = it }, null, "搜索操作或按键", Modifier.fillMaxWidth().padding(12.dp),
            accessibilityLabel = "搜索快捷键")
        StageSegments(listOf("全部", "已修改（${bindings.size}）"), if (changedOnly) 1 else 0,
            { changedOnly = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = 12.dp))
        BiliSettingsNote("点击操作录入按键，Esc 取消。Ctrl / ⌘ + K 打开全站搜索。")
    }
    SettingsCard {
        if (results.isEmpty()) BiliSettingsNote(if (query.isBlank()) "所有快捷键均为默认值" else "没有匹配的操作或按键")
        results.forEach { action ->
            key(action) {
                BiliSettingsRow(
                    title = action.title,
                    supporting = if (action in bindings) "默认  ${shortcutBindingLabel(action.defaultBinding)}" else null,
                    onClick = { editing = action },
                    trailing = { SettingsKeycap(bindings.shortcutLabel(action)) },
                )
            }
        }
    }
    StageOverlayWhen(reset) {
        ConfirmSetting("还原全部快捷键？", "将还原 ${bindings.size} 项自定义按键。", "还原", { reset = false }) {
            onUpdate(emptyMap())
            changedOnly = false
        }
    }
    StageOverlay(editing) { action ->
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
private fun ShortcutDialogAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    BiliTextButton(onClick, enabled = enabled) { Text(label) }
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
                val warning = when {
                    invalid -> "这个组合键已保留"
                    conflict != null -> "已用于「${conflict.title}」"
                    else -> null
                }
                StageSwap(candidate to warning) { (binding, message) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsKeycap(shortcutBindingLabel(binding).takeIf { binding.isNotEmpty() })
                        if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortcutDialogAction("清空") { candidate = ""; invalid = false }
                    ShortcutDialogAction("恢复默认") { candidate = action.defaultBinding; invalid = false }
                }
            }
        },
        dismissButton = { ShortcutDialogAction("取消", onClick = onDismiss) },
        confirmButton = {
            ShortcutDialogAction("保存", enabled = !invalid && conflict == null) { onSave(candidate) }
        },
    )
}
