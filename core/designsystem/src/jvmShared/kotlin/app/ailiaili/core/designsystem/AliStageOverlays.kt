package app.ailiaili.core.designsystem

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.ailiaili.core.data.isDesktopHost
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.*

@Composable
private fun Modifier.overlayKeys(dismiss: () -> Unit, arrowNavigation: Boolean = false): Modifier {
    val focus = LocalFocusManager.current
    return onKeyEvent {
        if (it.type != KeyEventType.KeyDown) false else when (it.key) {
            Key.Escape -> { dismiss(); true }
            Key.DirectionDown -> arrowNavigation && focus.moveFocus(FocusDirection.Next)
            Key.DirectionUp -> arrowNavigation && focus.moveFocus(FocusDirection.Previous)
            else -> false
        }
    }
}

private class OverlayLifetime {
    var mounted by mutableStateOf(false)
        private set

    @Composable
    fun track() {
        DisposableEffect(this) {
            mounted = true
            onDispose { mounted = false }
        }
    }
}

private val LocalOverlayLifetime = compositionLocalOf<OverlayLifetime?> { null }
private val LocalOverlayOpen = compositionLocalOf { true }

@Composable
fun <T : Any> StageOverlay(item: T?, content: @Composable (T) -> Unit) {
    val lifetime = remember { OverlayLifetime() }
    var previous by remember { mutableStateOf<T?>(null) }
    val open = item != null
    val current = item ?: previous?.takeIf { lifetime.mounted }
    SideEffect { previous = current }
    if (current != null) {
        CompositionLocalProvider(
            LocalOverlayLifetime provides lifetime,
            LocalOverlayOpen provides open,
        ) { content(current) }
    }
}

@Composable
fun StageOverlayWhen(open: Boolean, content: @Composable () -> Unit) {
    StageOverlay(if (open) Unit else null) { content() }
}

@Composable
private fun OverlayContent(content: @Composable () -> Unit) {
    LocalOverlayLifetime.current?.track()
    CompositionLocalProvider(LocalOverlayLifetime provides null, LocalOverlayOpen provides true, content = content)
}

class StageAction(
    val label: String,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun AliStageDialog(
    onDismissRequest: () -> Unit,
    confirmButton: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    visible: Boolean = true,
    heading: String = "",
    primary: StageAction? = null,
    secondary: StageAction? = null,
    material: AliMaterial = AliMaterial.Floating,
    spacious: Boolean = false,
    centeredMaxHeight: Dp = MochiSheetDefaults.CenteredMaxHeight,
) {
    val colors = MaterialTheme.colorScheme
    val body: @Composable () -> Unit = {
        Column(
            modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (title != null) CompositionLocalProvider(
                LocalContentColor provides colors.onSurface,
                LocalTextStyle provides MaterialTheme.typography.titleLarge,
                content = title,
            )
            if (text != null) CompositionLocalProvider(
                LocalContentColor provides colors.onSurfaceVariant,
                LocalTextStyle provides MaterialTheme.typography.bodyMedium,
            ) {
                Box(Modifier.weight(1f, fill = false)) { text() }
            }
            if (confirmButton != null || dismissButton != null) FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                dismissButton?.invoke()
                confirmButton?.invoke()
            }
        }
    }
    val surface = if (material == AliMaterial.Panel) colors.surfaceContainer else colors.surfaceContainerHigh
    if (spacious) {
        AliStageSheet(onDismissRequest, expanded = visible, large = true, centeredMaxHeight = centeredMaxHeight) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) { body() }
        }
    } else {
        val open = visible && LocalOverlayOpen.current
        val lifetime = remember { OverlayLifetime() }
        if (!open && !lifetime.mounted) return
        val actionHandled = remember { mutableStateOf(false) }
        fun StageAction.button(role: MochiDialogActionRole) = MochiDialogAction(
            label,
            if (destructive) MochiDialogActionRole.Destructive else role,
            enabled = enabled,
        ) {
            actionHandled.value = true
            onClick()
        }
        val actions = listOfNotNull(
            secondary?.button(MochiDialogActionRole.Cancel),
            primary?.button(MochiDialogActionRole.Primary),
        )
        MochiDialog(
            visible = open,
            onDismissRequest = {
                if (open && !actionHandled.value) onDismissRequest()
                actionHandled.value = false
            },
            title = heading,
            actions = actions.toImmutableList(),
            colors = MochiDialogDefaults.colors(container = surface),
            dismissOnOutsideTap = properties.dismissOnClickOutside,
            dismissOnBack = properties.dismissOnBackPress,
            modifier = Modifier.stageActive(open).semantics { dialog() }
                .overlayKeys(dismiss = { if (open && properties.dismissOnBackPress) onDismissRequest() }),
        ) {
            lifetime.track()
            OverlayContent(body)
        }
    }
}

@Composable
fun BoxScope.AliStageMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 242.dp,
    alignStart: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val lifetime = remember { OverlayLifetime() }
    if (!expanded && !lifetime.mounted) return
    val scheme = MaterialTheme.colorScheme
    MochiPopoverBox(
        expanded = expanded,
        onExpandedChange = { if (!it) onDismissRequest() },
        modifier = Modifier.matchParentSize(),
        motion = expressiveMotion.menu,
        width = width,
        align = if (alignStart) MochiAlign.Start else MochiAlign.End,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        colors = MochiPopoverDefaults.colors(panel = scheme.surfaceContainerHigh, content = scheme.onSurface),
        anchor = {},
        popover = {
            lifetime.track()
            val focus = remember { FocusRequester() }
            if (expanded && isDesktopHost()) LaunchedEffect(Unit) { focus.requestFocus() }
            CompositionLocalProvider(
                LocalContentColor provides scheme.onSurface,
                LocalTextStyle provides MaterialTheme.typography.labelLarge,
            ) {
                Column(
                    modifier.fillMaxWidth().stageActive(expanded).overlayKeys(onDismissRequest, arrowNavigation = true)
                        .focusRequester(focus).focusGroup(),
                    content = content,
                )
            }
        },
    )
}

@Composable
fun AliStageMenuOption(label: String, selected: Boolean, onClick: () -> Unit) {
    BiliMenuItem(label, onClick, selected = selected, showCheck = true)
}

@Composable
fun AliStageSheet(
    onDismissRequest: () -> Unit,
    expanded: Boolean = true,
    large: Boolean = false,
    centeredMaxHeight: Dp = MochiSheetDefaults.CenteredMaxHeight,
    content: @Composable ColumnScope.() -> Unit,
) {
    val open = expanded && LocalOverlayOpen.current
    val lifetime = remember { OverlayLifetime() }
    if (!open && !lifetime.mounted) return
    val state = rememberMochiSheetState(initial = if (large) MochiSheetDetent.Large else MochiSheetDetent.Medium)
    var dismissed by remember { mutableIntStateOf(0) }
    LaunchedEffect(open, state, dismissed) { if (open) state.show() else state.hide() }
    val scheme = MaterialTheme.colorScheme
    MochiSheet(
        state = state,
        presentation = MochiSheetPresentation.Adaptive,
        color = scheme.surfaceContainer,
        onDismiss = {
            if (open) {
                onDismissRequest()
                dismissed++
            }
        },
        centeredMaxWidth = 560.dp,
        centeredMaxHeight = centeredMaxHeight,
        hideNavigationBar = false,
    ) {
        lifetime.track()
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
            Column(
                Modifier.fillMaxWidth().stageActive(open).semantics { dialog() }.overlayKeys(dismiss = state::hide)
                    .navigationBarsPadding().padding(top = 12.dp, bottom = 8.dp),
            ) { OverlayContent { content() } }
        }
    }
}

@Composable
fun StageDropdown(
    label: String,
    options: List<String>,
    selected: Int = -1,
    icon: ImageVector? = null,
    showLabel: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    optionIcons: List<ImageVector> = emptyList(),
    select: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val entries = remember(options, optionIcons) {
        options.mapIndexed { index, title ->
            val glyph = optionIcons.getOrNull(index)
            MochiItem(title, icon = if (glyph == null) null else ({ tint -> Icon(glyph, null, tint = tint) }))
        }.toImmutableList()
    }
    val scheme = MaterialTheme.colorScheme
    val colors = MochiDropdownDefaults.dropdownColors(
        buttonColor = if (active) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        buttonContentColor = if (active) scheme.onSecondaryContainer else scheme.onSurface,
        panelColor = scheme.surfaceContainerHigh,
        selectedColor = scheme.secondaryContainer,
        selectedContentColor = scheme.onSecondaryContainer,
    )
    val trigger = Modifier.semantics { contentDescription = label }
    val choose: (Int) -> Unit = { index -> if (index in options.indices) select(index) }
    if (!showLabel && icon != null) {
        MochiIconDropdown(
            open, { open = it }, entries, choose,
            motion = expressiveMotion.menu,
            modifier = trigger, enabled = enabled, selectedIndex = selected, colors = colors,
            size = 44.dp,
        ) { Icon(icon, null, tint = ui.feice.mochi.theme.LocalContentColor.current) }
    } else {
        MochiDropdown(
            open, { open = it }, entries, choose,
            motion = expressiveMotion.menu,
            modifier = trigger, enabled = enabled, selectedIndex = selected, colors = colors,
            buttonPadding = PaddingValues(horizontal = 12.dp), buttonMinHeight = 42.dp,
        ) {
            val ink = ui.feice.mochi.theme.LocalContentColor.current
            if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = ink)
            Text(options.getOrNull(selected) ?: label, style = MaterialTheme.typography.labelLarge, color = ink)
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp), tint = ink)
        }
    }
}
