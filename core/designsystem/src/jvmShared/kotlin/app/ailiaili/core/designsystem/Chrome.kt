package app.ailiaili.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlinx.coroutines.withTimeoutOrNull

enum class ChannelGroup { Discover, Library, Personal }

data class AliChannel(
    val label: String,
    val icon: ImageVector,
    val inactiveIcon: ImageVector = icon,
    val group: ChannelGroup = ChannelGroup.Discover,
    val inDock: Boolean = true,
    val unread: Int = 0,
)

enum class BiliChrome { None, Axis }

val LocalShellDockClearance = compositionLocalOf<Dp?> { null }
val LocalAliChannelPage = compositionLocalOf { false }
internal val LocalChannelSearch = compositionLocalOf<(() -> Unit)?> { null }

@Composable
fun shellBottomClearance(): Dp =
    LocalShellDockClearance.current ?: WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun BiliShell(
    chrome: BiliChrome,
    channels: List<AliChannel>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onSearch: () -> Unit,
    reserveRail: Boolean = chrome == BiliChrome.Axis,
    overlay: @Composable () -> Unit = {},
    overlayBelowContent: Boolean = false,
    floating: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val form = LocalWindowForm.current
    val width = LocalWindowSize.current.width
    val density = LocalDensity.current
    val visible = chrome == BiliChrome.Axis
    val dock = visible && !form.useRail
    var rulerHeight by remember { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val wide = width >= 840.dp && (expanded ?: (width >= 1000.dp))
    val railWidth = if (wide) 164.dp * density.fontScale.coerceIn(1f, 1.4f) else 80.dp
    val systemBottom = WindowInsets.navigationBars.getBottom(density)
    val clearance = with(density) { maxOf(rulerHeight, systemBottom).toDp() }
    Box(Modifier.fillMaxSize().aliAmbient()) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalShellDockClearance provides if (dock) clearance else null,
            LocalChannelSearch provides if (visible) onSearch else null,
        ) {
            Box(Modifier.fillMaxSize().zIndex(if (overlayBelowContent) 1f else 0f)
                .padding(start = if (form.useRail && reserveRail) railWidth else 0.dp)) {
                content()
            }
            Box(Modifier.fillMaxSize()) { overlay() }
            if (visible && form.useRail) {
                ChannelRail(
                    channels, selected, onSelect, wide,
                    onToggle = if (width >= 840.dp) ({ expanded = !wide }) else null,
                    modifier = Modifier.width(railWidth).fillMaxHeight().zIndex(2f),
                )
            }
            if (dock) {
                AliAxisRuler(
                    channels, selected, onSelect,
                    Modifier.align(Alignment.BottomCenter).zIndex(2f).onSizeChanged { rulerHeight = it.height },
                )
            }
            Box(Modifier.fillMaxSize().zIndex(3f)) { floating() }
        }
    }
}

@Composable
private fun ChannelRail(
    channels: List<AliChannel>,
    selected: Int,
    onSelect: (Int) -> Unit,
    wide: Boolean,
    onToggle: (() -> Unit)?,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.background(colors.surface).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = if (wide) Arrangement.Start else Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onToggle != null) AliStageIconButton(Icons.Outlined.Menu, if (wide) "折叠侧栏" else "展开侧栏", onToggle)
            if (wide || onToggle == null) {
                Image(appIconPainter(), contentDescription = if (wide) null else "ailiaili", modifier = Modifier.size(32.dp))
            }
            if (wide) Text(
                "ailiaili", Modifier.padding(start = 8.dp), color = colors.onSurface, fontWeight = FontWeight.Bold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                fontSize = 18.sp, letterSpacing = (-.5).sp, maxLines = 1,
            )
        }
        ChannelGroup.entries.forEach { group ->
            val entries = channels.indices.filter { channels[it].group == group }
            if (entries.isEmpty()) return@forEach
            if (group != ChannelGroup.Discover) {
                HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 14.dp), color = colors.outlineVariant.copy(alpha = .55f))
            } else Spacer(Modifier.height(12.dp))
            AliLinkedTabs(
                count = entries.size,
                selected = entries.indexOf(selected),
                onSelect = { onSelect(entries[it]) },
                modifier = Modifier.fillMaxWidth(),
                vertical = true,
                drag = AliTabDrag.None,
                itemShape = MaterialTheme.shapes.small,
                indicatorCorner = 12.dp,
                itemSpacing = 4.dp,
                leadingMark = true,
            ) { position, active ->
                val channel = channels[entries[position]]
                RailLabel(channel, wide, active)
            }
        }
    }
}

@Composable
private fun RailLabel(channel: AliChannel, wide: Boolean, active: Boolean) {
    val icon = if (active) channel.icon else channel.inactiveIcon
    val label = channel.label
    val colors = MaterialTheme.colorScheme
    val ink = if (active) colors.onPrimaryContainer else colors.onSurface
    if (wide) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, null, Modifier.size(21.dp), tint = ink)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = ink,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (channel.unread > 0) ChannelBadge(channel.unread)
        }
    } else {
        ChannelIcon(icon, label, ink, channel.unread)
    }
}

@Composable
private fun ChannelBadge(unread: Int, modifier: Modifier = Modifier) {
    Badge(modifier.clearAndSetSemantics { stateDescription = "$unread 条未读" }) {
        Text(if (unread > 99) "99+" else unread.toString(), maxLines = 1)
    }
}

@Composable
private fun ChannelIcon(icon: ImageVector, label: String, ink: androidx.compose.ui.graphics.Color, unread: Int = 0) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(21.dp), tint = ink)
            if (unread > 0) ChannelBadge(unread, Modifier.align(Alignment.TopEnd).offset(y = (-6).dp))
        }
        Text(label, color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AliAxisRuler(
    channels: List<AliChannel>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (channels.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val direct = channels.indices.filter { channels[it].inDock }
    val extra = channels.indices.filterNot { channels[it].inDock }
    val showMore = extra.isNotEmpty()
    var menu by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
        AliLinkedTabs(
            count = direct.size + if (showMore) 1 else 0,
            selected = direct.indexOf(selected).let { if (it < 0 && selected in extra) direct.size else it },
            onSelect = { if (it == direct.size) menu = true else onSelect(direct[it]) },
            modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            drag = AliTabDrag.None,
            indicatorCorner = 14.dp,
            itemShape = MaterialTheme.shapes.small,
            itemSpacing = 4.dp,
        ) { index, active ->
            val channel = direct.getOrNull(index)?.let { channels[it] }
            val ink = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
            if (channel != null) {
                ChannelIcon(if (active) channel.icon else channel.inactiveIcon, channel.label, ink, channel.unread)
            } else {
                ChannelIcon(Icons.Outlined.MoreHoriz, "更多", ink)
                AliStageMenu(menu, { menu = false }) {
                    extra.forEach { entry ->
                        DropdownMenuItem(
                            text = { Text(channels[entry].label) },
                            leadingIcon = { Icon(channels[entry].inactiveIcon, null) },
                            onClick = { menu = false; onSelect(entry) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AliSearchCapsule(
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    placeholder: String = "搜索视频或 UP 主",
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .aliMaterial(AliMaterial.Inset, CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onSearch)
            .aliControlFeedback(interaction)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = "搜索",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Text(
            placeholder,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (hint != null && LocalWindowForm.current.widthClass == WidthClass.Expanded) {
            Text(
                hint,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
fun Modifier.aliAxisPressDrag(onStep: (Int) -> Unit): Modifier {
    val step by rememberUpdatedState(onStep)
    val haptic = LocalHapticFeedback.current
    return pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        val threshold = 84.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            var bailed = false
            withTimeoutOrNull(450L) {
                while (!bailed) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed || change.isConsumed ||
                        (change.position - down.position).getDistance() > slop
                    ) {
                        bailed = true
                    }
                }
            }
            if (bailed) return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            var travel = 0f
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || change.isConsumed) break
                val dx = change.position.x - change.previousPosition.x
                val dy = change.position.y - change.previousPosition.y
                if (abs(dx) < abs(dy)) continue
                travel += dx
                change.consume()
                if (abs(travel) >= threshold) {
                    step(if (travel > 0f) 1 else -1)
                    travel = 0f
                }
            }
        }
    }
}

@Composable
fun BiliPageTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.headlineMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun BiliPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    AliStagePageHeader(title, modifier, subtitle = subtitle, actions = actions)
}

internal val BiliToolbarControlHeight = 44.dp

@Composable
fun BiliHeaderAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showLabel: Boolean = false,
    tonal: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val activate = {
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onClick()
    }
    if (!showLabel) {
        AliStageIconButton(icon, label, activate, modifier, enabled = enabled)
        return
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier.heightIn(min = BiliToolbarControlHeight)
            .biliPressScale(interaction)
            .then(if (tonal) Modifier.aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small) else Modifier.clip(MaterialTheme.shapes.small))
            .aliControlFeedback(interaction)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = activate)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .38f)
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = ink)
        Text(label, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun BiliSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(top = 12.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
fun BiliBackHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    AliStagePageHeader(title, modifier, onBack = onBack, actions = actions)
}

/** 播放器信息区：简介 / 评论是文字页签，合集是紧挨在右边的动作，不进同一组。 */
@Composable
fun BiliContentTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionOn: Boolean = false,
    onAction: (() -> Unit)? = null,
) {
    val hasAction = actionLabel != null && onAction != null
    val action = onAction
    AliStageTabs(
        labels = if (hasAction) labels + requireNotNull(actionLabel) else labels,
        selected = if (hasAction && actionOn) labels.size else selected,
        onSelect = { index -> if (action != null && index == labels.size) action() else onSelect(index) },
        modifier = modifier.fillMaxWidth(),
        underline = true,
    )
}

@Composable
fun BiliFloatButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Gentle),
        label = "float",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .size(52.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 0.dp,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(21.dp))
        }
    }
}
