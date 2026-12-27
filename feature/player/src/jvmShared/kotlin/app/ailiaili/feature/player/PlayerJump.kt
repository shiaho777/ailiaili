package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.BiliFormField
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.model.formatClock
import kotlin.math.roundToLong

internal data class JumpOrigin(val position: Long, val duration: Long, val tag: String)

internal fun jumpTarget(input: String, position: Long, duration: Long): Long? {
    val text = input.trim().replace('：', ':').replace('％', '%').replace('−', '-')
    if (duration <= 0 || text.isEmpty()) return null
    if (text.endsWith('%')) {
        val percent = text.dropLast(1).takeIf { it.all(Char::isDigit) }?.toIntOrNull() ?: return null
        return if (percent in 0..99) (duration * (percent / 100.0)).toLong() else null
    }
    val relative = text.first() == '+' || text.first() == '-'
    val parts = text.drop(if (relative) 1 else 0).split(':')
    if (parts.size > 3) return null
    var seconds = 0L
    for ((i, part) in parts.withIndex()) {
        if (!part.all(Char::isDigit)) return null
        val value = part.toIntOrNull() ?: return null
        if (i > 0 && (part.length > 2 || value >= 60)) return null
        seconds = seconds * 60 + value
    }
    val ms = seconds * 1000
    val target = when (text.first()) {
        '+' -> position + ms
        '-' -> position - ms
        else -> ms
    }
    return target.takeIf { it in 0 until duration }
}

internal fun remainingTime(position: Long, duration: Long, speed: Float): Long =
    ((duration - position).coerceAtLeast(0L) / speed.toDouble().coerceIn(.25, 4.0)).roundToLong()

@Composable
internal fun PlayerJumpDialog(
    origin: JumpOrigin,
    notes: List<TimeNote>,
    speed: Float,
    onSeek: (Long) -> Unit,
    onEdit: (TimeNote) -> Unit,
    close: () -> Unit,
) {
    var input by remember(origin) { mutableStateOf("") }
    val target = jumpTarget(input, origin.position, origin.duration)
    val focus = remember { FocusRequester() }
    val submit = { if (target != null) onSeek(target) }
    AliStageDialog(
        spacious = true,
        onDismissRequest = close,
        title = { Text("跳转到时间") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("当前位置  ${formatClock(origin.position)}  /  ${formatClock(origin.duration)}")
                BiliFormField(
                    value = input,
                    onValueChange = { if (it.length <= 18) input = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && (it.key == Key.Enter || it.key == Key.NumPadEnter)) {
                            submit()
                            true
                        } else false
                    },
                    singleLine = true,
                    label = { Text("时间、秒数或百分比") },
                    placeholder = { Text("1:23、90、+30、-1:00 或 50%") },
                    isError = input.isNotBlank() && target == null,
                    supportingText = {
                        Text(when {
                            input.isBlank() -> "输入 + 或 − 可从上面的位置前进或后退"
                            target == null -> "请检查时间格式，跳转位置需在视频时长内"
                            else -> "跳到 ${formatClock(target)}  ·  按当前倍速还剩 ${formatClock(remainingTime(target, origin.duration, speed))}"
                        })
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
                if (notes.isNotEmpty()) {
                    Text("本集笔记", style = MaterialTheme.typography.titleSmall)
                    MomentStrip(notes, { onSeek(it.playback.positionMs) }, onEdit)
                }
            }
        },
        confirmButton = { BiliPrimaryButton(onClick = submit, enabled = target != null) { Text("跳转") } },
        dismissButton = { BiliTextButton(onClick = close) { Text("取消") } },
    )
}
