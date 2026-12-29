package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.ThemePalette
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.picker.MochiSeedPaletteDefaults
import ui.feice.mochi.utils.MochiHapticProfile

@Composable
fun AppearanceGroup(title: String, modifier: Modifier = Modifier, footer: String? = null, content: @Composable () -> Unit) {
    SettingsGroup(modifier, title, footer, content = content)
}

@Composable
fun AppearanceSwitch(title: String, checked: Boolean, change: (Boolean) -> Unit, supporting: String) {
    BiliSwitchRow(title, checked, change, supporting = supporting)
}

@Composable
fun AppearancePicker(title: String, labels: List<String>, selected: Int, choose: (Int) -> Unit) {
    SettingsPicker(title, labels, selected, labels[selected], choose = choose)
}

@Composable
fun AppearanceChoice(
    title: String,
    labels: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    hint: String? = null,
    choose: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val fixed = LocalAppearance.current.nothingPalette
    val items = remember(labels) { labels.toImmutableList() }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val desired = 92.dp * labels.size * scale
    val caption = @Composable { labelModifier: Modifier ->
        Column(labelModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
            if (!hint.isNullOrBlank()) Text(hint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
    val control = @Composable { modifier: Modifier ->
        MochiSegmentedControl(
            selectedIndex = selected,
            onSelect = choose,
            items = items,
            modifier = modifier.semantics { contentDescription = title },
            colors = MochiSegmentedDefaults.colors(
                track = scheme.surfaceContainerHighest,
                thumb = if (fixed) scheme.primary else scheme.secondaryContainer,
                selectedContent = if (fixed) scheme.onPrimary else scheme.onSecondaryContainer,
                content = scheme.onSurfaceVariant,
            ),
            behavior = MochiSegmentedDefaults.behavior(
                height = 40.dp * scale, segmentPadding = 10.dp, pressScale = 1.05f, hapticProfile = MochiHapticProfile.Rich,
            ),
        )
    }
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (maxWidth >= desired + (if (hint == null) 116.dp else 180.dp) * scale) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                caption(Modifier.weight(1f).padding(end = 12.dp))
                control(Modifier.width(desired))
            }
        } else {
            val segment = if (labels.any { it.length > 7 }) 88.dp else 74.dp
            val width = maxOf(maxWidth, segment * labels.size * scale)
            val scroll = rememberScrollState()
            val offset = with(LocalDensity.current) { (width * ((selected + .5f) / labels.size) - maxWidth / 2).roundToPx() }
            val reduced = reduceAppearanceMotion()
            LaunchedEffect(offset, scroll.maxValue, reduced) {
                if (scroll.maxValue == Int.MAX_VALUE) return@LaunchedEffect
                val target = offset.coerceIn(0, scroll.maxValue)
                if (reduced) scroll.scrollTo(target) else scroll.animateScrollTo(target, aliSpring(AliSpring.Gentle))
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                caption(Modifier)
                Box(Modifier.horizontalScroll(scroll, flingBehavior = appearanceFlingBehavior())) { control(Modifier.width(width)) }
            }
        }
    }
}

fun isThemeSeed(hex: String): Boolean = MochiSeedPaletteDefaults.Seeds.any { it.accentHex().equals(hex, true) }

@Composable
fun ThemeSeedPicker(seed: Color?, palette: ThemePalette, wallpaper: Boolean, select: (Color?) -> Unit) {
    val fixed = seed == null && !wallpaper
    MochiListRow(
        title = "玄武黑 · 风雪灰 · 雪浪白",
        selected = fixed,
        checked = fixed,
        role = Role.RadioButton,
        onClick = { if (!fixed) select(null) },
        leadingSize = 48.dp,
        leading = {
            Row(Modifier.size(48.dp, 26.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)) {
                Spacer(Modifier.weight(1f).fillMaxHeight().background(AccentPalette.Default.deep))
                Spacer(Modifier.weight(1f).fillMaxHeight().background(DefaultThemeSeed))
                Spacer(Modifier.weight(1f).fillMaxHeight().background(AccentPalette.Default.pale))
            }
        },
    )
    MochiSeedPalette(
        selected = if (wallpaper) null else seed,
        onSelect = select,
        style = palette.style,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
fun reduceAppearanceMotion() = ui.feice.mochi.anim.mochiReduceMotion()

@Composable
fun appearanceFlingBehavior() = MochiScrollDefaults.flingBehavior()

@Composable
fun AppearanceGuideRow(open: () -> Unit) {
    MochiListRow("重新打开外观引导", onClick = open, trailing = { SettingsChevron() })
}

@Composable
fun SmallestWidthRow(value: Int, apply: (Int) -> Unit) {
    val system = LocalSystemWidth.current
    val range = appearanceWidthRange(system)
    val current = if (value == 0 || system !in 320..1920) system else value.coerceIn(range)
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    MochiListRow(
        "最小宽度",
        value = when {
            value == 0 -> "自动 · $current dp"
            value == current -> "$current dp"
            else -> "$value dp · 当前 $current dp"
        },
        onClick = { draft = current.toString(); editing = true },
        trailing = { SettingsChevron() },
    )
    val width = draft.toIntOrNull()?.takeIf { it in range && system in 320..1920 }
    val limits = "${range.first}–${range.last} dp"
    MochiDialog(
        visible = editing,
        onDismissRequest = { editing = false },
        title = "最小宽度",
        message = if (system in 320..1920) "系统 $system dp，可设 $limits。数值越大，界面越小，仅本应用生效。" else "当前窗口仅支持自动缩放。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("恢复自动") { apply(0) },
            MochiDialogAction("应用", MochiDialogActionRole.Primary, enabled = width != null) { width?.let(apply) },
        ),
    ) {
        MochiDialogTextField(
            draft, { if (it.length <= 4 && it.all(Char::isDigit)) draft = it },
            placeholder = limits,
            error = if (width == null && system in 320..1920) "请输入 $limits 范围内的整数" else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}
