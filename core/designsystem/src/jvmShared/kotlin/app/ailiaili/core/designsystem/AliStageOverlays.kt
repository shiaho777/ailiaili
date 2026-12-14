package app.ailiaili.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.flow.first

@Composable
fun AliStageDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    keepActionsVisible: Boolean = false,
    material: AliMaterial = AliMaterial.Floating,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraLarge
    val visibility = remember { MutableTransitionState(false) }
    var closing by remember { mutableStateOf(false) }
    val dismiss = rememberUpdatedState(onDismissRequest)
    val scrimInteraction = remember { MutableInteractionSource() }
    LaunchedEffect(Unit) { visibility.targetState = true }
    LaunchedEffect(closing) {
        if (!closing) return@LaunchedEffect
        snapshotFlow { visibility.currentState }.first { !it }
        dismiss.value()
        closing = false
        visibility.targetState = true
    }
    val requestDismiss = {
        if (!closing) {
            closing = true
            visibility.targetState = false
        }
    }
    val scrim by animateFloatAsState(
        targetValue = if (visibility.targetState) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Gentle),
        label = "stage-dialog-scrim",
    )
    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxSize()
                    .background(colors.scrim.copy(alpha = .34f * scrim))
                    .then(
                        if (properties.dismissOnClickOutside) {
                            Modifier.clickable(
                                interactionSource = scrimInteraction,
                                indication = null,
                                onClick = requestDismiss,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp),
                enter = fadeIn(aliSpring(AliSpring.Gentle)) + scaleIn(aliSpring(AliSpring.Bouncy), initialScale = .92f),
                exit = fadeOut(aliSpring(AliSpring.Snappy)) + scaleOut(aliSpring(AliSpring.Spatial), targetScale = .94f),
                label = "stage-dialog",
            ) {
                Column(
                    modifier.fillMaxWidth()
                        .aliMaterial(material, shape, elevated = material == AliMaterial.Floating)
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (title != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides colors.onSurface,
                            LocalTextStyle provides MaterialTheme.typography.titleLarge,
                            content = title,
                        )
                    }
                    if (text != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides colors.onSurfaceVariant,
                            LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                        ) {
                            if (keepActionsVisible) Box(Modifier.weight(1f, fill = false)) { text() }
                            else text()
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}

@Composable
fun AliStageMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = expanded
    if (visibility.currentState || visibility.targetState || !visibility.isIdle) {
        val density = LocalDensity.current
        val provider = remember(density) { AliMenuPositionProvider(with(density) { 6.dp.roundToPx() }) }
        val scroll = rememberScrollState()
        Popup(
            popupPositionProvider = provider,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true),
        ) {
            AnimatedVisibility(
                visibleState = visibility,
                enter = fadeIn(aliSpring(AliSpring.Gentle)) + scaleIn(aliSpring(AliSpring.Bouncy), initialScale = .9f),
                exit = fadeOut(aliSpring(AliSpring.Snappy)) + scaleOut(aliSpring(AliSpring.Spatial), targetScale = .94f),
                label = "stage-menu",
            ) {
                Column(
                    modifier.widthIn(min = 176.dp, max = 264.dp).heightIn(max = 460.dp)
                        .aliMaterial(AliMaterial.Floating, shape, shadowed = false)
                        .verticalScroll(scroll)
                        .padding(vertical = 6.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun AliStageMenuOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryContainer else colors.onSurface,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "stage-menu-option",
    )
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .heightIn(min = 44.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .aliControlFeedback(interaction, leadingMark = true)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            Modifier.weight(1f),
            color = ink,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = ink)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AliStageSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = Color.Transparent,
        contentColor = colors.onSurface,
        scrimColor = Color.Black.copy(alpha = .58f),
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().aliMaterial(AliMaterial.Floating, shape)) {
            Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(width = 40.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(colors.onSurfaceVariant.copy(alpha = .45f)),
                )
            }
            content()
        }
    }
}

private class AliMenuPositionProvider(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val leftAligned = anchorBounds.left
        val rightAligned = anchorBounds.right - popupContentSize.width
        val fitsLeft = leftAligned + popupContentSize.width <= windowSize.width
        val fitsRight = rightAligned >= 0
        val x = if (layoutDirection == LayoutDirection.Ltr) {
            if (fitsLeft) leftAligned else rightAligned.coerceAtLeast(0)
        } else {
            if (fitsRight) rightAligned else leftAligned.coerceAtMost((windowSize.width - popupContentSize.width).coerceAtLeast(0))
        }
        val below = anchorBounds.bottom + gap
        val above = anchorBounds.top - popupContentSize.height - gap
        val y = when {
            below + popupContentSize.height <= windowSize.height -> below
            above >= 0 -> above
            else -> (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        }
        return IntOffset(x, y)
    }
}
