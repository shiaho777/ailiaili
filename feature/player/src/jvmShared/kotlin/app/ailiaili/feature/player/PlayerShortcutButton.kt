package app.ailiaili.feature.player

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.LocalDesktopShortcuts
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.shortcutLabel

@Composable
internal fun PlayerShortcutButton(
    icon: ImageVector,
    label: String,
    shortcut: DesktopShortcut,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean? = null,
    overVideo: Boolean = true,
    topControl: Boolean = false,
) {
    PlayerControlHint(label, shortcut) {
        val size = when (shortcut) {
            DesktopShortcut.PlayPause -> 26.dp
            DesktopShortcut.Fullscreen -> 24.dp
            else -> 22.dp
        }
        val button = if (topControl) modifier.playerTopContrast(icon, size, enabled) else modifier
        AliStageIconButton(icon, label, onClick, button, enabled = enabled, selected = selected,
            overVideo = overVideo, iconSize = size)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerControlHint(label: String, shortcut: DesktopShortcut? = null, content: @Composable () -> Unit) {
    if (!isDesktopHost()) {
        content()
        return
    }
    val binding = shortcut?.let { LocalDesktopShortcuts.current.shortcutLabel(it) }
    val hint = binding?.let { "$label（$it）" } ?: label
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(hint) } },
        state = rememberTooltipState(),
        focusable = false,
        content = content,
    )
}
