package app.ailiaili.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.ailiaili.core.model.NavigationStyle
import kotlin.math.abs
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.basic.MochiBadge
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabBarScrollBehavior
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.navigation.MochiNavigationRailIndicator
import ui.feice.mochi.navigation.MochiNavigationRailStyle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.utils.MochiHapticProfile

enum class ChannelGroup { Discover, Library, Personal }

data class AliChannel(
    val label: String,
    val iconName: String,
    val group: ChannelGroup = ChannelGroup.Discover,
    val inDock: Boolean = true,
    val unread: Int = 0,
)

enum class BiliChrome { None, Axis }

val LocalShellDockClearance = compositionLocalOf<Dp?> { null }
val LocalAliChannelPage = compositionLocalOf { false }
internal val LocalChannelSearch = compositionLocalOf<(() -> Unit)?> { null }
private data class ShellInsets(val rail: Dp, val dock: Dp?, val search: () -> Unit)
private val LocalShellInsets = compositionLocalOf<ShellInsets?> { null }

@Composable
fun BiliShellPage(channel: Boolean, content: @Composable () -> Unit) {
    val insets = LocalShellInsets.current.takeIf { channel }
    CompositionLocalProvider(
        LocalShellDockClearance provides insets?.dock,
        LocalChannelSearch provides insets?.search,
    ) {
        Box(Modifier.fillMaxSize().padding(start = insets?.rail ?: 0.dp)) { content() }
    }
}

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
    insetPerPage: Boolean = false,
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
    val dockScroll = if (dock) rememberMochiTabBarScrollBehavior() else null
    LaunchedEffect(selected, dockScroll) { dockScroll?.expand() }
    var rulerHeight by remember { mutableIntStateOf(0) }
    val navigation = LocalAppearance.current.navigation
    var expanded by rememberSaveable(navigation) { mutableStateOf<Boolean?>(null) }
    val wide = width >= 840.dp && (expanded ?: when (navigation) {
        NavigationStyle.Sidebar -> true
        NavigationStyle.Rail -> false
        else -> width >= 1000.dp
    })
    val railWidth by animateDpAsState(if (wide) 192.dp * density.fontScale.coerceIn(1f, 1.4f) else 88.dp, aliSpring(AliSpring.Spatial))
    val systemBottom = WindowInsets.navigationBars.getBottom(density)
    val clearance = with(density) { maxOf(rulerHeight, systemBottom).toDp() }
    Box(Modifier.fillMaxSize().aliAmbient()) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalShellInsets provides ShellInsets(
                if (form.useRail) railWidth else 0.dp,
                if (form.useRail) null else clearance,
                onSearch,
            ),
        ) {
            Box(Modifier.fillMaxSize().zIndex(if (overlayBelowContent) 1f else 0f)
                .then(if (dockScroll == null) Modifier else Modifier.nestedScroll(dockScroll.nestedScrollConnection))) {
                if (insetPerPage) content() else BiliShellPage(visible, content)
            }
            Box(Modifier.fillMaxSize()) { overlay() }
            val rail = visible && form.useRail
            MochiRoomVisibility(rail, Modifier.align(Alignment.CenterStart).zIndex(2f).stageActive(rail)) {
                ChannelRail(
                    channels, selected, onSelect, wide && railWidth >= 164.dp,
                    onToggle = if (width >= 840.dp) ({ expanded = !wide }) else null,
                    modifier = Modifier.width(railWidth).fillMaxHeight(),
                )
            }
            MochiRoomVisibility(
                dock,
                Modifier.align(Alignment.BottomCenter).zIndex(2f).stageActive(dock),
                axis = MochiRoomAxis.Vertical,
            ) {
                AliAxisRuler(
                    channels, selected, onSelect,
                    Modifier.onSizeChanged { rulerHeight = it.height },
                    scrollBehavior = dockScroll,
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
    if (!wide) {
        val items = remember(channels, selected) {
            channels.mapIndexed { index, channel ->
                MochiTabItem(channel.label, badge = channel.badgeText) { tint ->
                    MochiMorphIcon(
                        stageIcon(channel.iconName, filled = selected == index),
                        modifier = Modifier.semantics {
                            contentDescription = channel.label
                            if (channel.unread > 0) stateDescription = "${channel.unread} 条未读"
                        },
                        tint = tint, size = 24.dp, blur = 0.dp,
                    )
                }
            }.toImmutableList()
        }
        val dividers = remember(channels) {
            channels.indices.filterTo(mutableSetOf()) {
                it < channels.lastIndex && channels[it].group != channels[it + 1].group
            }
        }
        Column(
            modifier.background(colors.surfaceContainerLow).statusBarsPadding().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onToggle != null) AliStageIconButton(stageIcon("menu"), "展开侧栏", onToggle)
            else Image(appIconPainter(), "ailiaili", Modifier.padding(vertical = 8.dp).size(32.dp))
            MochiNavigationRail(
                items = items,
                selectedIndex = selected,
                onSelect = onSelect,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                style = MochiNavigationRailStyle.Docked,
                indicator = MochiNavigationRailIndicator.Pill,
                behavior = MochiTabBarDefaults.behavior(hapticProfile = MochiHapticProfile.Rich),
                colors = MochiNavigationRailDefaults.colors(container = colors.surfaceContainerLow),
                dividersAfter = dividers,
            )
        }
        return
    }
    Column(
        modifier.background(colors.surfaceContainerLow).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onToggle != null) AliStageIconButton(stageIcon("menu"), "折叠侧栏", onToggle)
            Image(appIconPainter(), contentDescription = null, modifier = Modifier.size(32.dp))
            Text(
                "ailiaili", Modifier.padding(start = 8.dp), color = colors.onSurface, fontWeight = FontWeight.Bold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                fontSize = 18.sp, letterSpacing = (-.5).sp, maxLines = 1,
            )
        }
        ChannelGroup.entries.forEach { group ->
            val entries = channels.indices.filter { channels[it].group == group }
            if (entries.isEmpty()) return@forEach
            if (group != ChannelGroup.Discover) {
                MochiHorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), color = colors.outlineVariant)
                Text(if (group == ChannelGroup.Library) "资料库" else "个人", Modifier.fillMaxWidth().padding(start = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            } else Spacer(Modifier.height(12.dp))
            AliLinkedTabs(
                count = entries.size,
                selected = entries.indexOf(selected),
                onSelect = { onSelect(entries[it]) },
                modifier = Modifier.fillMaxWidth(),
                vertical = true,
                drag = AliTabDrag.None,
                itemShape = CircleShape,
                indicatorCorner = 28.dp,
                indicatorColor = colors.secondaryContainer,
                itemMinHeight = 48.dp,
                itemSpacing = 4.dp,
                leadingMark = true,
            ) { position, active ->
                val channel = channels[entries[position]]
                RailLabel(channel, active)
            }
        }
    }
}

@Composable
private fun RailLabel(channel: AliChannel, active: Boolean) {
    val icon = stageIcon(channel.iconName, filled = active)
    val label = channel.label
    val colors = MaterialTheme.colorScheme
    val ink by animateColorAsState(if (active) MochiDefaults.selectedContent() else colors.onSurfaceVariant, aliSpring(AliSpring.Snappy))
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        MochiMorphIcon(icon, tint = ink, size = 24.dp, blur = 0.dp)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = ink,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ChannelBadge(channel)
    }
}

private val AliChannel.badgeText: String?
    get() = when {
        unread <= 0 -> null
        unread > 99 -> "99+"
        else -> unread.toString()
    }

@Composable
private fun ChannelBadge(channel: AliChannel) {
    MochiBadge(
        text = channel.badgeText,
        modifier = Modifier.clearAndSetSemantics {
            if (channel.unread > 0) stateDescription = "${channel.unread} 条未读"
        },
        color = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
    )
}

@Composable
fun AliAxisRuler(
    channels: List<AliChannel>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollBehavior: MochiTabBarScrollBehavior? = null,
) {
    if (channels.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val (direct, extra) = remember(channels) { channels.indices.partition { channels[it].inDock } }
    val items = remember(channels) {
        buildList {
            direct.forEach { index ->
                val channel = channels[index]
                add(MochiTabItem(
                    channel.label,
                    selectedIcon = { tint -> Icon(stageIcon(channel.iconName, filled = true), null, Modifier.size(24.dp), tint) },
                    badge = channel.badgeText,
                ) { tint -> Icon(stageIcon(channel.iconName), null, Modifier.size(24.dp), tint) })
            }
            if (extra.isNotEmpty()) add(MochiTabItem("更多") { tint ->
                Icon(stageIcon("ellipsis"), null, Modifier.size(24.dp), tint)
            })
        }.toImmutableList()
    }
    var menu by remember { mutableStateOf(false) }
    val active = if (menu || selected in extra) direct.size else direct.indexOf(selected)
    val select: (Int) -> Unit = { index ->
        val destination = direct.getOrNull(index)
        menu = destination == null
        if (destination != null) onSelect(destination)
    }
    val height = 64.dp + 16.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
    val unread = channels.sumOf { it.unread }
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.widthIn(max = 92.dp * items.size + 8.dp).fillMaxWidth()) {
            MochiTabBar(
                selectedIndex = active.coerceIn(items.indices),
                onSelect = select,
                onReselect = select,
                scrollBehavior = scrollBehavior,
                items = items,
                modifier = Modifier.semantics {
                    if (unread > 0) stateDescription = "$unread 条未读"
                },
                colors = MochiTabBarDefaults.colors(
                    container = colors.surfaceContainerHigh,
                    indicator = colors.secondaryContainer,
                    selectedContent = MochiDefaults.selectedContent(),
                    content = colors.onSurfaceVariant,
                ),
                behavior = MochiTabBarDefaults.behavior(height = height, hapticProfile = MochiHapticProfile.Rich),
                windowInsets = WindowInsets(0),
                material = null,
            )
            if (extra.isNotEmpty()) Box(Modifier.align(Alignment.CenterEnd).width(1.dp).height(height)) {
                AliStageMenu(menu, { menu = false }) {
                    extra.forEach { entry ->
                        val channel = channels[entry]
                        BiliMenuItem(
                            text = channel.label,
                            leadingIcon = { Icon(stageIcon(channel.iconName), null) },
                            selected = selected == entry,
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
    StageButton(
        onSearch,
        modifier,
        fill = MaterialTheme.colorScheme.surfaceContainer,
        padding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        minHeight = 52.dp,
    ) {
        Icon(
            stageIcon("search"),
            contentDescription = "搜索",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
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
                    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.extraSmall)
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
    subtitle: String? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    AliStagePageHeader(title, modifier, subtitle = subtitle, actions = actions)
}

internal val BiliToolbarControlHeight = 48.dp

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
    ActionButton(
        style = if (tonal) MochiButtonStyle.Tonal else MochiButtonStyle.Text,
        onClick = activate,
        modifier = modifier,
        enabled = enabled,
        padding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val colors = MaterialTheme.colorScheme
    MochiIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.graphicsLayer { this.alpha = alpha },
        size = 56.dp,
        cornerRadius = 16.dp,
        colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
            container = colors.primaryContainer,
            content = colors.onPrimaryContainer,
        ),
        behavior = ControlBehavior,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp), tint = colors.onPrimaryContainer)
    }
}
