package app.ailiaili.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CommentComposerFocus internal constructor(
    private val scope: CoroutineScope,
    private val keyboard: SoftwareKeyboardController?,
) {
    internal val field = FocusRequester()
    internal val viewport = BringIntoViewRequester()

    fun request() {
        field.requestFocus()
        keyboard?.show()
        scope.launch { viewport.bringIntoView() }
    }
}

@Composable
fun rememberCommentComposerFocus(): CommentComposerFocus {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(scope, keyboard) { CommentComposerFocus(scope, keyboard) }
}

@Composable
fun CommentComposer(
    draft: String,
    onDraft: (String) -> Unit,
    replyingTo: String?,
    sending: Boolean,
    focus: CommentComposerFocus,
    onCancelReply: () -> Unit,
    onSend: () -> Unit,
    onFocus: (Boolean) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val reduced = LocalAliReducedMotion.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var emotes by remember { mutableStateOf(false) }
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(draft, TextRange(draft.length))) }
    val field = if (input.text == draft) input else TextFieldValue(draft, TextRange(draft.length))
    fun edit(value: TextFieldValue) {
        input = value
        if (value.text != draft) onDraft(value.text)
    }
    val sendEnabled = draft.isNotBlank() && !sending
    val interaction = remember { MutableInteractionSource() }
    if (emotes) CommentEmoteDialog(onInsert = { edit(field.insertAtSelection(it)) }, onDismiss = { emotes = false })
    BoxWithConstraints(
        Modifier.fillMaxWidth().bringIntoViewRequester(focus.viewport)
            .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.large)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        val compact = maxWidth < 380.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column {
            AnimatedContent(
                targetState = replyingTo,
                transitionSpec = {
                    if (reduced) (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    else (fadeIn(tween(130)) togetherWith fadeOut(tween(90))).using(SizeTransform { _, _ -> tween(150) })
                },
                label = "reply recipient",
            ) { name ->
                if (name != null) Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Reply, null, Modifier.size(16.dp), tint = colors.primary)
                    Text("回复 @$name", Modifier.weight(1f), color = colors.primary, style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    AliStageIconButton(Icons.Filled.Close, "取消回复", onCancelReply)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                BasicTextField(
                    value = field,
                    onValueChange = ::edit,
                    modifier = Modifier.weight(1f).focusRequester(focus.field).onFocusChanged { onFocus(it.isFocused) }
                        .semantics { contentDescription = if (replyingTo == null) "评论内容" else "回复 @$replyingTo" }
                        .onPreviewKeyEvent {
                            val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
                            val shortcut = enter && (it.isCtrlPressed || it.isMetaPressed)
                            if (shortcut && it.type == KeyEventType.KeyDown && sendEnabled) onSend()
                            shortcut
                        },
                    interactionSource = interaction,
                    minLines = if (expanded) 3 else 1,
                    maxLines = if (expanded) 8 else 3,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                .aliControlFeedback(interaction, leadingMark = true, surfaceFeedback = false)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (field.text.isEmpty()) Text(
                                if (replyingTo == null) "写评论…" else "写回复…", color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            inner()
                        }
                    },
                )
                val expandLabel = if (expanded) "收起输入框" else "展开输入框"
                val expandIcon = if (expanded) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore
                if (compact) Box {
                    AliStageIconButton(Icons.Filled.MoreHoriz, "更多评论操作", { menu = true })
                    AliStageMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("插入表情") },
                            leadingIcon = { Icon(Icons.Filled.EmojiEmotions, null) },
                            onClick = {
                                menu = false
                                emotes = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(expandLabel) },
                            leadingIcon = { Icon(expandIcon, null) },
                            onClick = {
                                menu = false
                                expanded = !expanded
                            },
                        )
                    }
                } else {
                    AliStageIconButton(Icons.Filled.EmojiEmotions, "插入表情", { emotes = true })
                    AliStageIconButton(expandIcon, expandLabel, { expanded = !expanded })
                }
                if (sending) Box(Modifier.size(44.dp).semantics { contentDescription = "正在发送" }, contentAlignment = Alignment.Center) {
                    BiliBusyIndicator(Modifier.size(20.dp))
                } else {
                    AliStageIconButton(Icons.AutoMirrored.Filled.Send, "发送", onSend, enabled = sendEnabled, emphasized = sendEnabled)
                }
            }
        }
    }
}
