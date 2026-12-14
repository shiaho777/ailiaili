package app.ailiaili.core.designsystem

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.COMMENT_MAX_LENGTH
import app.ailiaili.core.model.formatClock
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
    quote: String? = null,
    limit: Int = COMMENT_MAX_LENGTH,
    currentTime: (() -> Long?)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    var emotes by remember { mutableStateOf(false) }
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(draft, TextRange(draft.length))) }
    val field = if (input.text == draft) input else TextFieldValue(draft, TextRange(draft.length))
    if (input != field) SideEffect { input = field }
    var usingTool by remember { mutableStateOf(false) }
    val tool = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            usingTool = true
            try {
                waitForUpOrCancellation()
            } finally {
                usingTool = false
            }
        }
    }
    fun edit(value: TextFieldValue) {
        if (usingTool && value.text == field.text && value.selection.collapsed && !field.selection.collapsed) return
        input = value
        if (value.text != draft) onDraft(value.text)
    }
    fun insert(text: String) {
        edit(field.insertAtSelection(text))
        emotes = false
        focus.request()
    }
    val length = draft.trim().length
    val tooLong = length > limit
    val sendEnabled = length > 0 && !sending && !tooLong
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val send = {
        if (sendEnabled) {
            emotes = false
            onSend()
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().bringIntoViewRequester(focus.viewport)
            .onFocusChanged { onFocus(it.hasFocus) }.focusGroup()
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Escape && field.composition == null && (emotes || expanded)) {
                    if (emotes) emotes = false else expanded = false
                    focus.request()
                    true
                } else false
            },
    ) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val compact = maxWidth < 260.dp * scale
        val short = maxHeight < (if (replyingTo == null) 114.dp else 166.dp) * scale
        val separateTools = !short && (expanded || compact || length >= limit * 9 / 10)
        val minLines = if (expanded && !emotes && maxHeight > 215.dp * scale) 3 else 1
        val maxLines = when {
            short -> 1
            emotes -> 2
            expanded && maxHeight > 350.dp * scale -> 7
            expanded -> 4
            else -> 3
        }
        val smile: @Composable () -> Unit = {
            AliStageIconButton(Icons.Outlined.SentimentSatisfiedAlt, if (emotes) "收起表情" else "插入表情", {
                emotes = !emotes
                if (emotes) keyboard?.hide() else focus.request()
            }, modifier = tool, selected = emotes, iconSize = 21.dp)
        }
        val tools: @Composable () -> Unit = {
            AliStageIconButton(
                if (expanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                if (expanded) "收起输入框" else "展开输入框",
                {
                    expanded = !expanded
                    emotes = false
                    focus.request()
                },
                modifier = tool, iconSize = 17.dp,
            )
            CommentSendButton(sendEnabled, sending, send)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            HorizontalDivider(Modifier.padding(horizontal = 5.dp), color = when {
                tooLong -> colors.error
                focused -> colors.primary.copy(alpha = .65f)
                else -> colors.outlineVariant.copy(alpha = .62f)
            })
            if (replyingTo != null && !short) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Reply, null, Modifier.size(16.dp), tint = colors.primary)
                    Column(Modifier.weight(1f)) {
                        Text("回复 @$replyingTo", color = colors.primary, style = MaterialTheme.typography.labelLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!quote.isNullOrBlank()) Text(quote, color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    AliStageIconButton(Icons.Filled.Close, "取消回复", { onCancelReply(); focus.request() }, iconSize = 18.dp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = if (separateTools) 0.dp else 4.dp),
                verticalAlignment = Alignment.Bottom) {
                if (short && replyingTo != null) {
                    AliStageIconButton(Icons.Filled.Close, "取消回复", { onCancelReply(); focus.request() }, iconSize = 18.dp)
                } else if (!separateTools) smile()
                BasicTextField(
                    value = field,
                    onValueChange = ::edit,
                    modifier = Modifier.weight(1f).focusRequester(focus.field)
                        .semantics { contentDescription = if (replyingTo == null) "评论内容" else "回复 @$replyingTo" }
                        .onPreviewKeyEvent {
                            val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
                            val shortcut = enter && (it.isCtrlPressed || it.isMetaPressed) && field.composition == null
                            if (shortcut && it.type == KeyEventType.KeyDown) send()
                            shortcut
                        },
                    interactionSource = interaction,
                    minLines = minLines, maxLines = maxLines,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .padding(horizontal = if (separateTools) 10.dp else 3.dp, vertical = 10.dp),
                            contentAlignment = if (expanded) Alignment.TopStart else Alignment.CenterStart) {
                            if (field.text.isEmpty()) Text(
                                if (replyingTo == null) "写评论…" else "写回复…", color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            inner()
                        }
                    },
                )
                if (short) CommentSendButton(sendEnabled, sending, send)
                else if (!separateTools) tools()
            }
            if (separateTools) {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        smile()
                        if (currentTime != null && !tooLong) {
                            BiliHeaderAction(Icons.Outlined.Schedule, "插入时间点", {
                                val time = currentTime()
                                if (time == null) QuickActions.showToast("播放位置还未确定，请稍后重试")
                                else insert(field.momentText(time))
                            }, modifier = tool, showLabel = this@BoxWithConstraints.maxWidth >= 372.dp * scale, tonal = false)
                        }
                        val count = when {
                            tooLong -> "超出 ${length - limit} 字"
                            compact && currentTime != null -> "$length"
                            else -> "$length / $limit"
                        }
                        Text(count,
                            style = MaterialTheme.typography.labelMedium, maxLines = 1,
                            color = if (tooLong) colors.error else colors.onSurfaceVariant)
                    }
                    tools()
                }
            }
            if (emotes) {
                CommentEmotePicker(onInsert = ::insert, onDismiss = { emotes = false; focus.request() }, modifier = tool)
            }
        }
    }
}

internal fun TextFieldValue.momentText(time: Long): String {
    val before = text.getOrNull(selection.min - 1)
    val after = text.getOrNull(selection.max)
    return buildString {
        if (before != null && !before.isWhitespace()) append(' ')
        append(formatClock(time))
        if (after == null || !after.isWhitespace()) append(' ')
    }
}

@Composable
private fun CommentSendButton(enabled: Boolean, sending: Boolean, send: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.size(44.dp).clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = send)
        .semantics { contentDescription = if (sending) "正在发送" else "发送" },
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(32.dp).biliPressScale(interaction, .93f).clip(CircleShape)
            .background(if (enabled) colors.primary else colors.onSurface.copy(alpha = .075f))
            .aliControlFeedback(interaction, focusColor = colors.onPrimary, surfaceFeedback = enabled),
            contentAlignment = Alignment.Center) {
            if (sending) BiliBusyIndicator(Modifier.size(17.dp))
            else Icon(Icons.Filled.ArrowUpward, null, Modifier.size(19.dp),
                tint = if (enabled) colors.onPrimary else colors.onSurfaceVariant.copy(alpha = .62f))
        }
    }
}
