package app.ailiaili.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.designsystem.BiliFloatButton
import app.ailiaili.core.designsystem.LocalAliReducedMotion
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.MsgItem
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
internal fun ConversationHistory(messages: List<MsgItem>, emotes: Map<String, String>, onPreview: (String) -> Unit) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalAliReducedMotion.current
    var displayed by remember { mutableStateOf(messages) }
    LaunchedEffect(messages) {
        if (displayed.lastOrNull()?.seqno != messages.lastOrNull()?.seqno && !list.canScrollBackward && !list.isScrollInProgress) {
            list.requestScrollToItem(0)
        }
        displayed = messages
    }
    val newestFirst = remember(displayed) { displayed.asReversed() }
    val awayFromLatest by remember { derivedStateOf { list.canScrollBackward } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bubbleWidth = (maxWidth * .78f).coerceAtMost(420.dp)
        LazyColumn(
            state = list, reverseLayout = true,
            modifier = Modifier.fillMaxSize().smoothWheelScroll(list, app.ailiaili.core.designsystem.LocalWheelSpeed.current, reverseLayout = true),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
        ) {
            itemsIndexed(newestFirst, key = { _, msg -> msg.seqno }) { index, msg ->
                val previous = newestFirst.getOrNull(index + 1)
                val newTime = msg.timeText.isNotBlank() && when {
                    previous == null -> true
                    msg.timestampSec <= 0 || previous.timestampSec <= 0 -> msg.timeText != previous.timeText
                    else -> msg.timestampSec - previous.timestampSec >= 300 || msg.timeText.substringBefore(' ') != previous.timeText.substringBefore(' ')
                }
                Column(Modifier.fillMaxWidth()) {
                    if (newTime) TimeSeparator(msg.timeText)
                    MessageBubble(
                        msg, groupedWithPrev = !newTime && previous?.mine == msg.mine,
                        maxWidth = bubbleWidth, emoteMap = emotes, onPreview = onPreview,
                    )
                }
            }
        }
        if (awayFromLatest) {
            BiliFloatButton(Icons.Filled.KeyboardArrowDown, "回到最新消息", Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                scope.launch {
                    if (reducedMotion) list.scrollToItem(0) else list.animateScrollToItem(0)
                }
            }
        }
    }
}

@Composable
private fun TimeSeparator(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MessageBubble(
    msg: MsgItem,
    groupedWithPrev: Boolean,
    maxWidth: Dp,
    emoteMap: Map<String, String> = emptyMap(),
    onPreview: (String) -> Unit = {},
) {
    val big = 18.dp
    val small = 4.dp
    val shape = if (msg.mine) {
        RoundedCornerShape(topStart = big, topEnd = if (groupedWithPrev) small else big, bottomEnd = small, bottomStart = big)
    } else {
        RoundedCornerShape(topStart = if (groupedWithPrev) small else big, topEnd = big, bottomEnd = big, bottomStart = small)
    }
    Row(
        Modifier.fillMaxWidth().padding(top = if (groupedWithPrev) 0.dp else 4.dp),
        horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start,
    ) {
        if (msg.imageUrl.isNotBlank() && (msg.text.isBlank() || msg.text == "[图片]")) {
            val ratio = if (msg.imageWidth > 0 && msg.imageHeight > 0) {
                (msg.imageWidth.toFloat() / msg.imageHeight).coerceIn(.5f, 2.5f)
            } else 4f / 3f
            val width = minOf(maxWidth, 220.dp, 280.dp * ratio)
            AsyncImage(
                model = app.ailiaili.core.model.cdnThumb(msg.imageUrl, 440),
                contentDescription = "图片消息",
                modifier = Modifier
                    .width(width).aspectRatio(ratio)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onPreview(msg.imageUrl) },
                contentScale = ContentScale.Fit,
            )
        } else {
            Surface(
                modifier = Modifier.widthIn(max = maxWidth),
                color = if (msg.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = if (msg.mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                shape = shape,
            ) {
                SelectionContainer {
                    EmoteText(
                        text = msg.text.ifBlank { "[消息]" },
                        emoteMap = emoteMap,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmoteText(text: String, emoteMap: Map<String, String>, modifier: Modifier = Modifier) {
    if (emoteMap.isEmpty() || !text.contains('[')) {
        Text(text, modifier = modifier, style = MaterialTheme.typography.bodyMedium)
        return
    }
    val keys = remember(emoteMap) { emoteMap.keys.sortedByDescending { it.length } }
    val (annotated, inline) = remember(text, emoteMap) {
        val inlineMap = mutableMapOf<String, androidx.compose.foundation.text.InlineTextContent>()
        val built = androidx.compose.ui.text.buildAnnotatedString {
            var i = 0
            var start = 0
            var n = 0
            while (i < text.length) {
                i = text.indexOf('[', i)
                if (i < 0) break
                val key = keys.firstOrNull { text.startsWith(it, i) }
                if (key == null) {
                    i++
                    continue
                }
                if (i > start) append(text.substring(start, i))
                val id = "e${n++}"
                appendInlineContent(id, key)
                inlineMap[id] = androidx.compose.foundation.text.InlineTextContent(
                    androidx.compose.ui.text.Placeholder(
                        20.sp, 20.sp,
                        androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter,
                    ),
                ) {
                    AsyncImage(model = emoteMap.getValue(key), contentDescription = key, modifier = Modifier.size(20.dp))
                }
                i += key.length
                start = i
            }
            if (start < text.length) append(text.substring(start))
        }
        built to inlineMap
    }
    androidx.compose.foundation.text.BasicText(
        text = annotated,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.merge(
            androidx.compose.ui.text.TextStyle(color = androidx.compose.material3.LocalContentColor.current),
        ),
        inlineContent = inline,
    )
}
