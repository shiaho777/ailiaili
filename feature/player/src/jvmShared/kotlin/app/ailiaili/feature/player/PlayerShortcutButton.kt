package app.ailiaili.feature.player

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.shortcutLabel

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    if (!isDesktopHost()) {
        AliStageIconButton(icon, label, onClick, modifier, enabled = enabled, selected = selected, overVideo = overVideo)
        return
    }
    val settings by AppGraph.repo.settings.collectAsState()
    val binding = settings.desktopShortcuts.shortcutLabel(shortcut)
    val hint = binding?.let { "$label（$it）" } ?: label
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(hint) } },
        state = rememberTooltipState(),
        focusable = false,
    ) {
        AliStageIconButton(icon, hint, onClick, modifier, enabled = enabled, selected = selected, overVideo = overVideo)
    }
}
