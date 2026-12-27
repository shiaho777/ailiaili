package app.ailiaili.core.designsystem

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSelectFrame
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.navigation.MochiSidebarDefaults
import ui.feice.mochi.navigation.MochiSidebarItem
import ui.feice.mochi.picker.MochiColorWell
import ui.feice.mochi.utils.MochiHapticProfile

@Composable
fun SettingsDestination(title: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    MochiSidebarItem(
        title, onClick, selected = selected,
        leading = { StageGlyph(icon, 20.dp, ink) },
        colors = MochiSidebarDefaults.colors(selected = scheme.secondaryContainer, content = ink),
    )
}

@Composable
fun SettingsPicker(
    title: String,
    options: List<String>,
    selected: Int,
    current: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    initiallyExpanded: Boolean = false,
    choose: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val items = remember(options) { options.map { MochiItem(it) }.toImmutableList() }
    val scheme = MaterialTheme.colorScheme
    BiliSettingsRow(title, modifier, supporting, onClick = { expanded = true }) {
        MochiDropdown(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            items = items,
            selectedIndex = selected,
            onItemClick = { index -> if (index in options.indices && index != selected) choose(index) },
            colors = MochiDropdownDefaults.dropdownColors(
                buttonColor = scheme.surfaceContainerHighest,
                buttonContentColor = scheme.onSurface,
                panelColor = scheme.surfaceContainerHigh,
                selectedColor = scheme.secondaryContainer,
                selectedContentColor = scheme.onSecondaryContainer,
            ),
            behavior = MochiDropdownDefaults.behavior(align = MochiAlign.End, liquidCover = false),
            motion = expressiveMotion.menu,
            buttonMinHeight = 40.dp,
            buttonPadding = PaddingValues(start = 12.dp, end = 8.dp),
        ) {
            MochiBlurText(current, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(4.dp))
            StageGlyph(Icons.Filled.ExpandMore, 18.dp, scheme.onSurfaceVariant)
        }
    }
}

private class SettingsTrack {
    var row: LayoutCoordinates? = null
    var minus: LayoutCoordinates? = null
    var plus: LayoutCoordinates? = null

    fun fraction(x: Float, y: Float, inset: Float): Float? {
        val parent = row?.takeIf { it.isAttached } ?: return null
        val start = parent.localBoundingBoxOf(minus?.takeIf { it.isAttached } ?: return null, false)
        val end = parent.localBoundingBoxOf(plus?.takeIf { it.isAttached } ?: return null, false)
        if (y !in start.top..start.bottom) return null
        val rtl = start.left > end.left
        val left = minOf(start.right, end.right)
        val right = maxOf(start.left, end.left)
        if (x !in left..right || right - left <= inset * 2) return null
        val position = ((x - left - inset) / (right - left - 2 * inset)).coerceIn(0f, 1f)
        return if (rtl) 1f - position else position
    }
}

@Composable
fun SettingsSlider(
    title: String, value: Int, suffix: String, range: IntRange, step: Int, modifier: Modifier,
    change: (Int) -> Unit, commit: () -> Unit,
) {
    val track = remember { SettingsTrack() }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val applyValue by rememberUpdatedState<(Int) -> Unit> { next ->
        if (next != value) {
            change(next)
            commit()
        }
    }
    MochiListSliderRow(
        title = title, valueText = "$value$suffix",
        value = value.toFloat(), valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        modifier = modifier.semantics { contentDescription = title }
            .onPlaced { track.row = it }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val delta = when (event.key) {
                    Key.DirectionLeft -> -step * direction
                    Key.DirectionRight -> step * direction
                    else -> return@onKeyEvent false
                }
                applyValue((value + delta).coerceIn(range))
                true
            }
            .focusable()
            .pointerInput(track, range, step) {
                val inset = (12.dp + MochiSliderDefaults.ThumbWidth / 2).toPx()
                awaitEachGesture {
                    awaitFirstDown()
                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                    val target = track.fraction(up.position.x, up.position.y, inset) ?: return@awaitEachGesture
                    up.consume()
                    applyValue(range.first + ((range.last - range.first) * target / step).roundToInt() * step)
                }
            },
        onValueChange = { change(kotlin.math.round(it).toInt()) },
        onValueChangeFinished = commit,
        hapticProfile = MochiHapticProfile.Rich,
        leading = {
            AliStageIconButton(Icons.Filled.Remove, "减小$title", { applyValue(value - step) },
                Modifier.onPlaced { track.minus = it }, enabled = value > range.first)
        },
        trailing = {
            AliStageIconButton(Icons.Filled.Add, "增大$title", { applyValue(value + step) },
                Modifier.onPlaced { track.plus = it }, enabled = value < range.last)
        },
    )
}

@Composable
fun SettingsKeycap(binding: String?) {
    val colors = MaterialTheme.colorScheme
    MochiListStatusChip(
        text = binding ?: "未设置",
        containerColor = colors.surfaceContainerHighest,
        contentColor = if (binding == null) colors.onSurfaceVariant else colors.onSurface,
    )
}

@Composable
fun SettingsSeedFrame(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        MochiSelectFrame(selected, onClick, Modifier.size(54.dp).clearAndSetSemantics {}, cornerRadius = 16.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
        }
        StageReveal(selected, Modifier.align(Alignment.BottomEnd)) { MochiSelectionCheck(true) }
    }
}

@Composable
fun SettingsColorWell(color: Color, select: (Color) -> Unit) {
    MochiColorWell(color, select, title = "选取主题色", supportsAlpha = false, size = 44.dp)
}
