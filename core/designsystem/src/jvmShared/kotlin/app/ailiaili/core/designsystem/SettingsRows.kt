package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.mochi.M3Switch
import ui.feice.mochi.list.*

private val LocalSettingsGroup = staticCompositionLocalOf { false }

@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MochiListDefaults.colors(container = scheme.surfaceContainerLow)
    CompositionLocalProvider(LocalSettingsGroup provides true) {
        if (title == null || (action == null && icon == null)) {
            MochiListSection(modifier, header = title, footer = footer, colors = colors, content = content)
        } else {
            Column(modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp).heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) StageGlyph(icon, 20.dp, scheme.primary)
                    MochiListSectionHeader(title, Modifier.weight(1f).padding(top = MochiListDefaults.HeaderGap), color = scheme.primary)
                    action?.invoke()
                }
                MochiListCard(colors = colors, content = content)
                if (footer != null) MochiListSectionFooter(footer)
            }
        }
    }
}

@Composable
internal fun SettingsChevron() {
    Icon(stageIcon("chevron-right"), null, Modifier.size(18.dp), tint = MochiListDefaults.colors().chevron)
}

@Composable
private fun SettingsEntry(
    title: String,
    modifier: Modifier,
    supporting: String?,
    icon: ImageVector?,
    tone: MetricTone,
    onClick: (() -> Unit)?,
    enabled: Boolean = true,
    checked: Boolean? = null,
    loading: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    val row: @Composable () -> Unit = {
        MochiListRow(
            title = title,
            subtitle = supporting?.takeIf { it.isNotBlank() },
            onClick = onClick,
            enabled = enabled,
            loading = loading,
            role = when {
                checked != null -> Role.Switch
                onClick != null -> Role.Button
                else -> null
            },
            toggleableState = checked?.let { ToggleableState(it) },
            leadingStyle = MochiListLeadingStyle.Tile,
            leadingSize = 36.dp,
            leading = icon?.let { glyph ->
                {
                    MochiListIconTile(MaterialTheme.colorScheme.selectionSurface, size = 36.dp) {
                        StageGlyph(glyph, 20.dp, metricToneColor(tone))
                    }
                }
            },
            trailing = when {
                trailing != null -> ({ Row(verticalAlignment = Alignment.CenterVertically, content = trailing) })
                onClick != null && !loading -> ({ SettingsChevron() })
                else -> null
            },
            modifier = if (LocalSettingsGroup.current) modifier else Modifier,
        )
    }
    if (LocalSettingsGroup.current) row()
    else MochiListCard(modifier.fillMaxWidth().padding(vertical = 2.dp), content = row)
}

@Composable
fun BiliSettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    tone: MetricTone = MetricTone.Neutral,
    onClick: (() -> Unit)? = null,
    loading: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) = SettingsEntry(title, modifier, supporting, icon, tone, onClick, loading = loading, trailing = trailing)

@Composable
fun BiliSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    tone: MetricTone = MetricTone.Neutral,
    enabled: Boolean = true,
) {
    SettingsEntry(title, modifier, supporting, icon, tone, { onCheckedChange(!checked) }, enabled, checked) {
        M3Switch(checked, onCheckedChange, Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {}, enabled = enabled) {
            Icon(stageIcon("check"), null, Modifier.size(16.dp))
        }
    }
}

@Composable
fun BiliSettingsLabel(title: String, modifier: Modifier = Modifier, supporting: String? = null) {
    Column(modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
        MochiListSectionHeader(title, color = MaterialTheme.colorScheme.onSurface)
        if (!supporting.isNullOrBlank()) MochiListSectionFooter(supporting)
    }
}

@Composable
fun BiliSettingsNote(text: String, modifier: Modifier = Modifier) {
    MochiListSectionFooter(text, modifier.fillMaxWidth().padding(bottom = 10.dp))
}
