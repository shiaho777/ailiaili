package app.ailiaili.feature.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenuOption
import app.ailiaili.core.designsystem.AliStageSeekBar
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.model.Quality
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.qnLabel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val rateRows = listOf(.25f, .5f, .75f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f, 4f).chunked(4)

internal fun snappedSpeed(rate: Float): Float = (rate * 20).roundToInt().coerceIn(5, 80) / 20f

@Composable
private fun MenuHeading(title: String, detail: String?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun PlayerSpeedMenu(
    expanded: Boolean,
    speed: Float,
    remainingMs: () -> Long,
    onDismiss: () -> Unit,
    onChange: (Float) -> Unit,
) {
    PlayerGlassMenu(expanded, onDismiss, Modifier.width(292.dp), above = true) {
        var draft by remember(speed, expanded) { mutableFloatStateOf(speed) }
        var left by remember { mutableLongStateOf(remainingMs()) }
        LaunchedEffect(expanded) {
            while (expanded) {
                left = remainingMs()
                delay(1000)
            }
        }
        MenuHeading("播放速度  ${speedLabel(draft)}", if (left > 0) "还需 ${formatClock(remainingTime(0, left, draft))}" else null)
        rateRows.forEach { row ->
            AliStageTabs(
                labels = row.map(::speedLabel),
                selected = row.indexOf(draft),
                onSelect = {
                    onChange(row[it])
                    onDismiss()
                },
                modifier = Modifier.padding(horizontal = 6.dp).fillMaxWidth(),
            )
        }
        PlayerGlassDivider()
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            AliStageIconButton(Icons.Rounded.Remove, "减速 0.05 倍", {
                onChange(snappedSpeed(draft - .05f))
            }, enabled = draft > .25f)
            val interaction = remember { MutableInteractionSource() }
            val change = { fraction: Float -> draft = snappedSpeed(.25f + fraction * 3.75f) }
            val finish = { onChange(draft) }
            AliStageSeekBar(
                interactionSource = interaction,
                value = ((draft - .25f) / 3.75f).coerceIn(0f, 1f),
                onValueChange = change,
                onValueChangeFinished = finish,
                onMedia = false,
                modifier = Modifier.weight(1f).height(44.dp).semantics {
                    contentDescription = "微调倍速"
                    stateDescription = speedLabel(draft)
                }.playerSliderMouse(interaction, change, finish),
            )
            AliStageIconButton(Icons.Rounded.Add, "加速 0.05 倍", {
                onChange(snappedSpeed(draft + .05f))
            }, enabled = draft < 4f)
        }
    }
}

@Composable
internal fun PlayerQualityMenu(
    expanded: Boolean,
    choices: List<Quality>,
    current: Int,
    preferred: Int?,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    PlayerGlassMenu(expanded, onDismiss, Modifier.width(248.dp), above = true) {
        val actual = choices.firstOrNull { it.qn == current }?.label ?: qnLabel(current)
        val preference = if (preferred != null && preferred != current) " · 偏好 ${qnLabel(preferred)}" else ""
        MenuHeading("画质", "正在播放 $actual$preference")
        choices.forEach { quality ->
            AliStageMenuOption(quality.label, current == quality.qn) {
                onDismiss()
                if (quality.qn != current || preferred != null && preferred != current) onSelect(quality.qn)
            }
        }
    }
}

@Composable
internal fun PlayerToolGrid(content: @Composable RowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        val width = maxOf(maxWidth, 258.dp * LocalDensity.current.fontScale)
        Row(Modifier.horizontalScroll(rememberScrollState()).width(width), content = content)
    }
}

@Composable
internal fun RowScope.PlayerTool(icon: ImageVector, label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.weight(1f).clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(interaction, null, role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerOptionsGrid(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 6.dp), maxItemsInEachRow = 2) { content() }
}

@Composable
internal fun PlayerOption(
    icon: ImageVector,
    label: String,
    value: String? = null,
    shortcut: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val ink = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = .38f)
    Row(
        Modifier.fillMaxWidth(if (LocalDensity.current.fontScale > 1.25f) 1f else .5f).heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(source, leadingMark = true)
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = ink)
        Column(Modifier.weight(1f)) {
            Text(label, color = ink, style = MaterialTheme.typography.bodyMedium)
            if (value != null) Text(value, style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant)
        }
        if (shortcut != null) Text(
            shortcut,
            Modifier.border(1.dp, colors.outlineVariant, MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 5.dp, vertical = 1.dp),
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1,
        )
    }
}
