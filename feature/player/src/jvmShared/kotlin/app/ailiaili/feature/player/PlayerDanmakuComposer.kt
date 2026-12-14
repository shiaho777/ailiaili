package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.biliPressScale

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
) {
    val focus = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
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
                onDismiss()
                true
            } else false
        }.aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.large, elevated = true),
    ) {
        LaunchedEffect(focus) { focus.requestFocus() }
        val short = maxHeight < DanmakuEditorHeight
        val narrow = maxWidth < 496.dp
        val tiny = maxWidth < 342.dp
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (short) StyleSelector(mode, selectMode, color, selectColor, includeMode = true)
                BasicTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 100) onDraft(it) },
                    modifier = Modifier.weight(1f).focusRequester(focus)
                        .onFocusChanged { onFocus(it.isFocused) }
                        .semantics { contentDescription = "弹幕内容" },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    readOnly = sending,
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSubmit() }),
                    decorationBox = { field ->
                        Box(
                            Modifier.heightIn(min = 46.dp).padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draft.isEmpty()) Text(
                                if (tiny) "输入弹幕" else "发一条弹幕…",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            field()
                        }
                    },
                )
                if (!short || draft.isNotEmpty()) Text(
                    "${draft.length}/100",
                    color = if (draft.length == 100) colors.error else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                )
                if (short) SendAction(sending, canSend, true, onSubmit)
                AliStageIconButton(Icons.Filled.Close, "收起弹幕输入", onDismiss)
            }
            if (!short) {
                HorizontalDivider(Modifier.padding(horizontal = 8.dp), color = colors.outlineVariant)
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
    }
}

@Composable
private fun SendAction(sending: Boolean, canSend: Boolean, compact: Boolean, onSubmit: () -> Unit) {
    if (sending) {
        Box(Modifier.size(if (compact) 44.dp else 90.dp, 44.dp)
            .semantics { contentDescription = "弹幕发送中" }, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    } else if (compact) {
        AliStageIconButton(Icons.AutoMirrored.Filled.Send, "发送弹幕", onSubmit, enabled = canSend, emphasized = canSend)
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
    AliStageTabs(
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
    val source = remember { MutableInteractionSource() }
    val label = if (includeMode) "弹幕样式" else "弹幕颜色"
    val colorName = palette.firstOrNull { it.first == color }?.second.orEmpty()
    val modeName = modes.first { it.first == mode }.second
    Box {
        PlayerControlHint(label) {
            Row(
                Modifier.height(44.dp).widthIn(min = 44.dp)
                    .clip(MaterialTheme.shapes.small).aliControlFeedback(source)
                    .semantics {
                        contentDescription = label
                        stateDescription = if (includeMode) "$modeName · ${colorName}色" else "${colorName}色"
                    }
                    .clickable(source, null, role = Role.Button) { open = true }
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorDot(color, false)
                if (includeMode) Text(modeName, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
            }
        }
        PlayerGlassMenu(open, { open = false }, Modifier.width(320.dp), above = true, alignStart = includeMode) {
            if (includeMode) ModeSelector(mode, onMode, Modifier.padding(horizontal = 6.dp).fillMaxWidth())
            ColorSelector(color, { open = false; onColor(it) }, Modifier.fillMaxWidth().padding(horizontal = 6.dp))
        }
    }
}

@Composable
private fun ColorSelector(color: Int, onColor: (Int) -> Unit, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        palette.forEach { (rgb, name) ->
            val source = remember { MutableInteractionSource() }
            val active = color == rgb
            Box(
                Modifier.weight(1f).height(44.dp).clip(MaterialTheme.shapes.small)
                    .aliControlFeedback(source)
                    .semantics { contentDescription = "${name}色弹幕"; selected = active }
                    .clickable(source, null, role = Role.RadioButton) { onColor(rgb) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.biliPressScale(source)) { ColorDot(rgb, active) }
            }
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
        if (active) Icon(Icons.Rounded.Check, null, Modifier.size(15.dp),
            tint = if (fill.luminance() > .18f) Color.Black else Color.White)
    }
}
