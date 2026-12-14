package app.ailiaili.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun BiliSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: (() -> Unit)?,
    placeholder: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    accessibilityLabel: String = "搜索关键词或链接",
    submitLabel: String = "搜索",
    onPaste: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val inputInteraction = remember { MutableInteractionSource() }
    val canSubmit = value.isNotBlank()
    var focused by remember { mutableStateOf(false) }
    if (autoFocus) {
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
    val highlight by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "searchFieldFocus",
    )
    val submit = {
        if (canSubmit && onSearch != null) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onSearch()
        }
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .focusRequester(focus)
            .semantics { contentDescription = accessibilityLabel },
        singleLine = true,
        interactionSource = inputInteraction,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = if (onSearch == null) ImeAction.Done else ImeAction.Search),
        keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }, onSearch = { submit() }),
        decorationBox = { inner ->
            Row(
                Modifier
                    .heightIn(min = BiliToolbarControlHeight)
                    .graphicsLayer {
                        val scale = 1f + 0.012f * highlight
                        scaleX = scale
                        scaleY = scale
                    }
                    .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium)
                    .then(
                        if (highlight > 0f) {
                            Modifier.border(
                                1.5.dp * highlight,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f * highlight),
                                MaterialTheme.shapes.medium,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .aliControlFeedback(inputInteraction, leadingMark = true, surfaceFeedback = false)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
                if (value.isNotEmpty()) {
                    AliStageIconButton(Icons.Filled.Close, "清空", {
                        focus.requestFocus()
                        onValueChange("")
                    })
                }
                if (value.isEmpty() && onPaste != null) {
                    AliStageIconButton(Icons.Filled.ContentPaste, "粘贴", onClick = {
                        focus.requestFocus()
                        onPaste()
                    })
                } else if (onSearch != null && canSubmit) {
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .heightIn(min = BiliToolbarControlHeight)
                            .clip(MaterialTheme.shapes.small)
                            .aliControlFeedback(interaction)
                            .clickable(interaction, indication = null, role = Role.Button, onClick = submit)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            submitLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        },
    )
}
