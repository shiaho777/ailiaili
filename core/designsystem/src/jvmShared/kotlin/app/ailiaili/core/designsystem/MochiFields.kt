package app.ailiaili.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape

@Composable
fun BiliInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    error: String? = null,
    clearButton: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    leading: (@Composable () -> Unit)? = null,
    onFocusChange: (Boolean) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = rememberMochiAnimatedCornerShape(if (focused) 12.dp else 20.dp)
    MochiTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = if (focused && error == null) modifier.border(2.dp, colors.primary, shape) else modifier,
        placeholder = placeholder,
        enabled = enabled,
        singleLine = singleLine,
        maxLines = maxLines,
        clearButton = clearButton,
        error = error,
        leading = leading,
        shape = shape,
        textStyle = textStyle,
        colors = MochiTextFieldDefaults.colors(
            container = if (focused) colors.surface else colors.surfaceContainerHighest,
            placeholder = colors.onSurfaceVariant,
        ),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        onFocusChange = {
            focused = it
            onFocusChange(it)
        },
    )
}

@Composable
private fun fieldColors(compact: Boolean = false) = with(MaterialTheme.colorScheme) {
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = surface,
        unfocusedContainerColor = if (compact) surfaceContainerHigh else surfaceContainer,
        unfocusedBorderColor = if (compact) Color.Transparent else outlineVariant,
        errorContainerColor = errorContainer.copy(alpha = .32f),
        errorSupportingTextColor = error,
    )
}

@Composable
fun BiliFormField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = modifier,
        enabled = enabled, textStyle = textStyle, label = label, placeholder = placeholder,
        prefix = prefix, trailingIcon = trailingIcon, supportingText = supportingText,
        isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        singleLine = singleLine, minLines = minLines, maxLines = maxLines,
        interactionSource = source, colors = fieldColors(),
        shape = rememberMochiAnimatedCornerShape(if (focused || isError) 12.dp else 20.dp),
    )
}

@Composable
fun BiliFormField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = modifier,
        label = label, placeholder = placeholder, supportingText = supportingText,
        isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        singleLine = singleLine, maxLines = maxLines, interactionSource = source,
        textStyle = MaterialTheme.typography.bodyLarge, colors = fieldColors(compact = label == null),
        shape = rememberMochiAnimatedCornerShape(if (focused || isError) 12.dp else if (label == null) 26.dp else 20.dp),
    )
}

@Composable
fun Modifier.biliSearchSurface(focused: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = rememberMochiAnimatedCornerShape(if (focused) 16.dp else 28.dp)
    val focus by animateFloatAsState(if (focused) 1f else 0f, aliSpring(AliSpring.Snappy))
    val fill by animateColorAsState(
        if (focused) colors.surface else colors.surfaceContainerHigh, aliSpring(AliSpring.Snappy),
    )
    return clip(shape).background(fill)
        .then(if (focus > 0f) Modifier.border(2.dp * focus, colors.primary.copy(alpha = focus), shape) else Modifier)
}
