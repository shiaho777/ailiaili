package app.ailiaili.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.canFollowSystemAccent
import app.ailiaili.core.designsystem.AccentPalette
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.accentHex
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.appIconPainter
import app.ailiaili.core.designsystem.colorScheme
import app.ailiaili.core.designsystem.parseAccentHex
import app.ailiaili.core.designsystem.platformDynamicAccent
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.BackgroundTint

private data class AccentChoice(val label: String, val palette: AccentPalette) {
    val hex = palette.pale.accentHex()
}

private val presets = listOf(
    AccentChoice("米白", AccentPalette.Ivory),
    AccentChoice("浅蓝", AccentPalette.PaleBlue),
    AccentChoice("浅绿", AccentPalette.Mint),
    AccentChoice("浅粉", AccentPalette.Blush),
    AccentChoice("烟紫", AccentPalette.Lavender),
)

private fun String.customHex(): String? = parseAccentHex(this)?.accentHex()
    ?.takeUnless { value -> presets.any { it.hex == value } }

internal fun AppSettings.withAccent(hex: String, system: Boolean, tint: BackgroundTint = backgroundTint) = copy(
    accentHex = hex,
    backgroundTint = tint,
    accentFollowSystem = system,
    customAccentHex = hex.customHex()?.takeIf { !system && hex != accentHex }
        ?: customAccentHex.ifBlank { accentHex.customHex().orEmpty() },
)

@Composable
internal fun ThemeAccentSettings(
    current: String,
    savedCustom: String,
    followSystem: Boolean,
    backgroundTint: BackgroundTint,
    onSelect: (String, Boolean, BackgroundTint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val system = platformDynamicAccent(colors.surface.luminance() < .36f, canFollowSystemAccent())
    val usingSystem = followSystem && system != null
    val seed = parseAccentHex(current) ?: AccentPalette.Default.pale
    val selectedHex = seed.accentHex()
    val isDefault = seed == AccentPalette.Default.pale
    val preset = presets.find { it.hex == selectedHex }
    val custom = preset == null && !usingSystem
    val active = if (usingSystem) system else seed
    val palette = remember(active) { AccentPalette.from(active) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val editor = AccentChoice("自定义", palette)
    val options = presets + editor
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("主题色", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(
                when {
                    usingSystem -> "跟随系统"
                    preset == null -> "#$selectedHex"
                    isDefault -> "${preset.label} · 默认"
                    else -> "${preset.label} · #$selectedHex"
                },
                Modifier.weight(1f).padding(start = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (!isDefault || usingSystem || backgroundTint != BackgroundTint.Standard) {
                TextButton(onClick = { onSelect("", false, BackgroundTint.Standard) }) { Text("恢复默认") }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            val columns = if (maxWidth >= 60.dp * options.size) options.size else 3
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { choice ->
                            val edit = choice == editor
                            val selected = if (edit) custom || usingSystem else !usingSystem && choice == preset
                            AccentSwatch(choice, selected, edit, Modifier.weight(1f)) {
                                if (edit) editing = true
                                else if (!selected) onSelect(choice.hex, false, backgroundTint)
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("底色浓度", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            AliStageTabs(
                labels = listOf("柔和", "标准", "浓郁"),
                selected = backgroundTint.ordinal,
                onSelect = { onSelect(current, followSystem, BackgroundTint.entries[it]) },
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 270.dp),
            )
        }
    }
    if (editing) {
        val start = if (custom) seed else parseAccentHex(savedCustom) ?: active
        fun selectSystem() {
            onSelect(current, true, backgroundTint)
            editing = false
        }
        AccentEditor(
            initial = start,
            backgroundTint = backgroundTint,
            dismiss = { editing = false },
            useSystem = if (system == null) null else ::selectSystem,
            apply = { value ->
                onSelect(value.accentHex(), false, backgroundTint)
                editing = false
            },
        )
    }
}

@Composable
private fun AccentSwatch(choice: AccentChoice, selected: Boolean, edit: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    Column(
        modifier.clip(MaterialTheme.shapes.medium)
            .aliControlFeedback(source)
            .selectable(selected, source, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.size(54.dp)
                .then(if (selected) Modifier.border(2.dp, colors.primary, MaterialTheme.shapes.large) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (edit && !selected) {
                Box(
                    Modifier.size(42.dp).background(colors.surfaceContainerHigh, MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Edit, null,
                        Modifier.size(20.dp),
                        tint = colors.onSurface,
                    )
                }
            } else {
                Image(appIconPainter(choice.palette), null, Modifier.size(42.dp))
            }
            if (selected) {
                Icon(
                    if (edit) Icons.Filled.Edit else Icons.Filled.Check,
                    null,
                    Modifier.align(Alignment.BottomEnd).size(18.dp).background(colors.primary, CircleShape).padding(3.dp),
                    tint = colors.onPrimary,
                )
            }
        }
        Text(
            choice.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ThemePreview(palette: AccentPalette, tint: BackgroundTint, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = maxWidth < 305.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (dark in listOf(false, true)) {
                val scheme = remember(palette, dark, tint) { palette.colorScheme(dark, tint) }
                val ink = scheme.onPrimaryContainer
                val fill = scheme.primaryContainer
                Row(
                    Modifier.weight(1f).background(scheme.background, MaterialTheme.shapes.medium)
                        .padding(if (compact) 6.dp else 10.dp)
                        .background(scheme.surface, MaterialTheme.shapes.small)
                        .padding(horizontal = if (compact) 6.dp else 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(34.dp).background(fill, CircleShape).padding(6.dp), tint = ink)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (dark) "深色" else "浅色", color = scheme.onSurface,
                            style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(ink.copy(alpha = .15f))) {
                            Box(Modifier.fillMaxWidth(.56f).height(4.dp).background(ink, CircleShape))
                        }
                    }
                    if (!compact) Icon(Icons.Filled.Favorite, null, Modifier.size(16.dp), tint = ink)
                }
            }
        }
    }
}
