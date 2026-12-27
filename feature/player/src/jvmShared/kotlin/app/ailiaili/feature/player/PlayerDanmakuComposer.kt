package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.BiliHorizontalDivider
import app.ailiaili.core.designsystem.BiliInput
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.BiliSendButton
import app.ailiaili.core.designsystem.StageButton
import app.ailiaili.core.designsystem.StageGlyph
import app.ailiaili.core.designsystem.StageReveal
import app.ailiaili.core.designsystem.StageSegments
import app.ailiaili.core.designsystem.aliMaterial

private val modes = listOf(1 to "滚动", 5 to "顶部", 4 to "底部")
private val palette = listOf(
    0xFFFFFF to "白", 0xFE0302 to "红", 0xFF7204 to "橙", 0xFFAA02 to "黄",
    0x00CD00 to "绿", 0x00A0EA to "蓝", 0xCC0273 to "紫",
)

internal val DanmakuEditorHeight = 110.dp

@Composable
internal fun PlayerDanmakuComposer(
    draft: String,
    onDraft: (String) -> Unit,
    mode: Int,
    onMode: (Int) -> Unit,
    color: Int,
    onColor: (Int) -> Unit,
    sending: Boolean,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    docked: Boolean = false,
    notice: String? = null,
) {
    val focus = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
    var styling by remember { mutableStateOf(false) }
    val canSend = !sending && draft.isNotBlank()
    val selectMode = { next: Int ->
        onMode(next)
        focus.requestFocus()
        Unit
    }
    val selectColor = { next: Int ->
        onColor(next)
        focus.requestFocus()
        Unit
    }
    BoxWithConstraints(
        modifier.onPreviewKeyEvent {
            if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                if (styling) styling = false else onDismiss()
                true
            } else false
        }.then(
            if (docked) Modifier.background(colors.surface).windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
            else Modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)
        ),
    ) {
        LaunchedEffect(focus, sending) { if (!sending) focus.requestFocus() }
        val short = docked || maxHeight < DanmakuEditorHeight
        val inlineStyle = docked && styling && maxHeight < 124.dp
        val compact = maxWidth < 380.dp || LocalDensity.current.fontScale > 1.35f
        val narrow = maxWidth < 496.dp
        val tiny = maxWidth < 342.dp
        val showCount = !short || draft.isNotEmpty() && (!compact || draft.length >= 90 && maxWidth >= 320.dp)
        val showNotice = docked && notice != null && maxHeight >= 104.dp
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)
            .then(if (inlineStyle) Modifier.clearAndSetSemantics { } else Modifier)) {
            if (showNotice && !styling) {
                Text(notice, Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(6.dp),
                    style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
            } else if (docked && styling && !inlineStyle) {
                DockedStyles(mode, selectMode, color, selectColor, Modifier.fillMaxWidth())
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (docked) {
                    StageButton(
                        { styling = !styling; focus.requestFocus() },
                        Modifier.height(48.dp).widthIn(min = 48.dp).semantics {
                            contentDescription = "弹幕样式"
                            selected = styling
                            stateDescription = modes.first { it.first == mode }.second + " · " +
                                palette.firstOrNull { it.first == color }?.second.orEmpty() + "色"
                        },
                        padding = PaddingValues(horizontal = 4.dp),
                    ) {
                        ColorDot(color, false)
                        if (!compact) Text(modes.first { it.first == mode }.second,
                            style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                        StageGlyph(if (styling) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp, 16.dp, colors.onSurfaceVariant)
                    }
                } else if (short) StyleSelector(mode, selectMode, color, selectColor, includeMode = true)
                BiliInput(
                    value = draft,
                    onValueChange = {
                        if (inlineStyle) styling = false
                        if (!sending && it.length <= 100) onDraft(it)
                    },
                    modifier = Modifier.weight(1f).focusRequester(focus)
                        .focusProperties { canFocus = false }
                        .semantics { contentDescription = "弹幕内容" },
                    placeholder = if (tiny) "输入弹幕" else "发一条弹幕…",
                    enabled = !sending,
                    onFocusChange = onFocus,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (inlineStyle) styling = false else if (canSend) onSubmit()
                    }),
                )
                if (showCount) Text(
                    "${draft.length}/100",
                    color = if (draft.length == 100) colors.error else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                )
                if (short) SendAction(sending, canSend, true, onSubmit)
                AliStageIconButton(Icons.Filled.Close, "收起弹幕输入", onDismiss, Modifier.size(48.dp))
            }
            if (!short) {
                BiliHorizontalDivider(Modifier.padding(horizontal = 8.dp), color = colors.outlineVariant)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeSelector(mode, selectMode, if (narrow) Modifier.weight(1f) else Modifier.width(168.dp))
                    if (narrow) {
                        StyleSelector(mode, selectMode, color, selectColor, includeMode = false)
                    } else {
                        ColorSelector(color, selectColor, Modifier.weight(1f))
                    }
                    SendAction(sending, canSend, tiny, onSubmit)
                }
            }
        }
        if (inlineStyle) {
            Row(Modifier.matchParentSize().background(colors.surface)
                .pointerInput(Unit) { detectTapGestures { } }.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                DockedStyles(mode, selectMode, color, selectColor, Modifier.weight(1f))
                AliStageIconButton(Icons.Rounded.Check, "完成弹幕样式", { styling = false; focus.requestFocus() },
                    Modifier.size(48.dp), emphasized = true)
            }
        }
    }
}

@Composable
private fun DockedStyles(mode: Int, onMode: (Int) -> Unit, color: Int, onColor: (Int) -> Unit, modifier: Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModeSelector(mode, onMode, Modifier)
        ColorSelector(color, onColor, Modifier.width(336.dp))
    }
}

@Composable
private fun SendAction(sending: Boolean, canSend: Boolean, compact: Boolean, onSubmit: () -> Unit) {
    if (compact) {
        BiliSendButton(canSend, sending, onSubmit, label = "发送弹幕", busyLabel = "弹幕发送中")
    } else if (sending) {
        Box(Modifier.size(90.dp, 44.dp).semantics { contentDescription = "弹幕发送中" }, contentAlignment = Alignment.Center) {
            BiliBusyIndicator(Modifier.size(18.dp))
        }
    } else {
        BiliPrimaryButton(onSubmit, Modifier.semantics { contentDescription = "发送弹幕" }, enabled = canSend) {
            Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("发送", maxLines = 1)
        }
    }
}

@Composable
private fun ModeSelector(mode: Int, onMode: (Int) -> Unit, modifier: Modifier) {
    StageSegments(
        labels = modes.map { it.second },
        selected = modes.indexOfFirst { it.first == mode },
        onSelect = { onMode(modes[it].first) },
        modifier = modifier,
    )
}

@Composable
private fun StyleSelector(
    mode: Int,
    onMode: (Int) -> Unit,
    color: Int,
    onColor: (Int) -> Unit,
    includeMode: Boolean,
) {
    var open by remember { mutableStateOf(false) }
    val label = if (includeMode) "弹幕样式" else "弹幕颜色"
    val colorName = palette.firstOrNull { it.first == color }?.second.orEmpty()
    val modeName = modes.first { it.first == mode }.second
    Box {
        PlayerControlHint(label) {
            StageButton(
                { open = true },
                Modifier.height(48.dp).widthIn(min = 48.dp).semantics {
                    contentDescription = label
                    stateDescription = if (includeMode) "$modeName · ${colorName}色" else "${colorName}色"
                },
            ) {
                ColorDot(color, false)
                if (includeMode) Text(modeName, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
            }
        }
        AliStageMenu(open, { open = false }, width = 320.dp, alignStart = includeMode) {
            if (includeMode) ModeSelector(mode, onMode, Modifier.padding(horizontal = 6.dp).fillMaxWidth())
            ColorSelector(color, { open = false; onColor(it) }, Modifier.fillMaxWidth().padding(horizontal = 6.dp))
        }
    }
}

@Composable
private fun ColorSelector(color: Int, onColor: (Int) -> Unit, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        palette.forEach { (rgb, name) ->
            val active = color == rgb
            StageButton(
                { onColor(rgb) },
                Modifier.weight(1f).height(48.dp).semantics {
                    contentDescription = "${name}色弹幕"
                    selected = active
                    role = Role.RadioButton
                },
                padding = PaddingValues(0.dp),
            ) { ColorDot(rgb, active) }
        }
    }
}

@Composable
private fun ColorDot(rgb: Int, active: Boolean) {
    val fill = danmakuPaint(rgb, colorful = true)
    val outline = if (active) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        Modifier.size(28.dp).border(1.5.dp, outline, CircleShape)
            .padding(4.dp).background(fill, CircleShape)
            .border(1.dp, Color.Black.copy(alpha = .12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        StageReveal(active) {
            Icon(Icons.Rounded.Check, null, Modifier.size(15.dp),
                tint = if (fill.luminance() > .18f) Color.Black else Color.White)
        }
    }
}
