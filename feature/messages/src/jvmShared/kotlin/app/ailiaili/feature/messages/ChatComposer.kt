package app.ailiaili.feature.messages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.smoothWheelScroll
import coil3.compose.AsyncImage

@Composable
internal fun ChatInputBar(
    draft: TextFieldValue,
    onDraft: (TextFieldValue) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    emotes: List<Pair<String, String>>,
    emoteOpen: Boolean,
    emotesLoading: Boolean,
    emoteError: String?,
    onRetryEmotes: () -> Unit,
    onToggleEmotes: () -> Unit,
    onPickEmote: (String) -> Unit,
    uploading: Boolean,
    onSendImage: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 380.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.extraLarge)
                    .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val emoteLabel = if (emoteOpen) "收起表情" else "表情"
                if (compact) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        AliStageIconButton(Icons.Filled.Add, "表情与图片", { menuOpen = true }, selected = menuOpen || emoteOpen)
                        AliStageMenu(menuOpen, { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(emoteLabel) }, leadingIcon = { Icon(Icons.Filled.EmojiEmotions, null) },
                                onClick = {
                                    menuOpen = false
                                    onToggleEmotes()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("发送图片") }, leadingIcon = { Icon(Icons.Filled.Image, null) },
                                enabled = !sending && !uploading,
                                onClick = {
                                    menuOpen = false
                                    onSendImage()
                                },
                            )
                        }
                    }
                } else {
                    AliStageIconButton(Icons.Filled.EmojiEmotions, emoteLabel, onToggleEmotes, selected = emoteOpen)
                    AliStageIconButton(Icons.Filled.Image, "发送图片", onSendImage, enabled = !sending && !uploading)
                }
                TextField(
                    value = draft,
                    onValueChange = onDraft,
                    modifier = Modifier.weight(1f).onPreviewKeyEvent { event ->
                        if ((event.key == Key.Enter || event.key == Key.NumPadEnter) && (event.isMetaPressed || event.isCtrlPressed)) {
                            if (event.type == KeyEventType.KeyDown && draft.composition == null && !sending && !uploading) onSend()
                            true
                        } else false
                    },
                    placeholder = { Text("发消息…") },
                    maxLines = 4,
                    shape = MaterialTheme.shapes.extraLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                ChatSendButton(
                    enabled = draft.text.isNotBlank() && !sending && !uploading,
                    busy = sending || uploading,
                    busyLabel = if (uploading) "正在处理图片" else "正在发送",
                    onSend = onSend,
                )
            }
            AnimatedVisibility(
                visible = emoteOpen,
                enter = expandVertically(aliSpring(AliSpring.Spatial), Alignment.Bottom) + fadeIn(aliSpring(AliSpring.Gentle)),
                exit = shrinkVertically(aliSpring(AliSpring.Spatial), Alignment.Bottom) + fadeOut(aliSpring(AliSpring.Gentle)),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp)
                        .aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.large),
                ) {
                    if (emotes.isEmpty()) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
                            when {
                                emotesLoading -> BiliLoadingState(label = "正在加载表情")
                                emoteError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(emoteError, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = onRetryEmotes) { Text("重试") }
                                }
                                else -> Text("暂无可用表情", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        val emoteState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                            columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(52.dp),
                            state = emoteState,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                                .smoothWheelScroll(emoteState, LocalWheelSpeed.current),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            gridItems(emotes, key = { it.first }) { (code, url) ->
                                val interaction = remember { MutableInteractionSource() }
                                Box(
                                    Modifier
                                        .size(52.dp)
                                        .biliPressScale(interaction, .9f)
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .aliControlFeedback(interaction)
                                        .clickable(interaction, indication = null, role = Role.Button) { onPickEmote(code) }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = code,
                                        modifier = Modifier.size(38.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatSendButton(enabled: Boolean, busy: Boolean, busyLabel: String, onSend: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val scale by animateFloatAsState(
        targetValue = if (enabled) 1f else .9f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "chat-send",
    )
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (enabled || busy) colors.primaryContainer else colors.surfaceContainerHigh)
            .aliControlFeedback(interaction)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onSend),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            BiliBusyIndicator(Modifier.size(20.dp).semantics { stateDescription = busyLabel })
        } else {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "发送",
                modifier = Modifier.size(20.dp),
                tint = if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}
