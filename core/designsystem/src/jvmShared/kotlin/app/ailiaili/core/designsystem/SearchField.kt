package app.ailiaili.core.designsystem

import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.PaddingValues
import ui.feice.mochi.basic.MochiSearchBar
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    SearchControls(value, onValueChange, onSearch, placeholder, modifier, autoFocus, accessibilityLabel, submitLabel, onPaste)
}

@Composable
fun BiliFindField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier,
    accessibilityLabel: String,
    closeLabel: String,
    onClose: () -> Unit,
) {
    SearchControls(value, onValueChange, null, placeholder, modifier, true, accessibilityLabel,
        closeLabel = closeLabel, onClose = onClose)
}

@Composable
private fun SearchControls(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: (() -> Unit)?,
    placeholder: String,
    modifier: Modifier,
    autoFocus: Boolean,
    accessibilityLabel: String,
    submitLabel: String = "搜索",
    onPaste: (() -> Unit)? = null,
    closeLabel: String = "取消查找",
    onClose: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    if (autoFocus) {
        LaunchedEffect(focus) { runCatching { focus.requestFocus() } }
    }
    val submit = {
        if (onSearch == null) keyboard?.hide()
        else if (value.isNotBlank()) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onSearch()
        }
        Unit
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        MochiSearchBar(
            query = value,
            onQueryChange = onValueChange,
            modifier = Modifier.weight(1f).focusRequester(focus)
                .onFocusChanged { focused = it.hasFocus }
                .semantics { contentDescription = accessibilityLabel },
            placeholder = placeholder,
            cancelText = closeLabel,
            onCancel = { onClose?.invoke() },
            onSearch = { submit() },
            height = BiliToolbarControlHeight,
        )
        if (onClose != null && !focused) {
            AliStageIconButton(Icons.Filled.Close, closeLabel, onClose)
        } else if (value.isEmpty() && onPaste != null) {
            AliStageIconButton(Icons.Filled.ContentPaste, "粘贴", {
                focus.requestFocus()
                onPaste()
            }, Modifier.size(40.dp), iconSize = 18.dp)
        } else if (onSearch != null && value.isNotBlank()) {
            BiliTextButton(submit, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(submitLabel, maxLines = 1)
            }
        }
    }
}
