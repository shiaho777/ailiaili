package app.ailiaili.feature.messages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.LocalAliReducedMotion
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
    val reducedMotion = LocalAliReducedMotion.current
    BoxWithConstraints(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        val compact = maxWidth < 380.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .64f))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("发消息…") },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                )
                FilledIconButton(
                    onClick = onSend,
                    enabled = draft.text.isNotBlank() && !sending && !uploading,
                    modifier = Modifier.size(48.dp),
                ) {
                    if (sending || uploading) {
                        BiliBusyIndicator(Modifier.size(20.dp).semantics {
                            stateDescription = if (uploading) "正在处理图片" else "正在发送"
                        })
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送")
                    }
                }
            }
            AnimatedVisibility(
                visible = emoteOpen,
                enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160), Alignment.Bottom) + fadeIn(tween(110)),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120), Alignment.Bottom) + fadeOut(tween(90)),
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
                            .smoothWheelScroll(emoteState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        gridItems(emotes, key = { it.first }) { (code, url) ->
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onPickEmote(code) }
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
