package app.ailiaili.feature.messages

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliFloatButton
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpringTo
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.MsgItem
import app.ailiaili.core.model.UrlHit
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun ConversationHistory(
    vm: ChatViewModel,
    emotes: Map<String, String>,
    searching: Boolean,
    active: Boolean,
    onRead: () -> Unit,
    onOpenLink: (UrlHit) -> Unit,
    onPreview: (String) -> Unit,
) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val messages = vm.items
    val latest = messages.first().seqno
    val atBottom by remember { derivedStateOf { !list.canScrollBackward && !list.isScrollInProgress } }
    var lastVisible by remember { mutableLongStateOf(latest) }
    val newestVisible by remember(latest) {
        derivedStateOf { list.layoutInfo.visibleItemsInfo.firstOrNull()?.key == latest && atBottom }
    }
    val currentRead by rememberUpdatedState(onRead)
    LaunchedEffect(latest, active, newestVisible, searching) {
        if (!active || !newestVisible || searching) return@LaunchedEffect
        delay(450)
        lastVisible = latest
        if (vm.acknowledge(latest)) currentRead()
    }
    var previousLatest by remember { mutableLongStateOf(latest) }
    LaunchedEffect(latest) {
        if (latest != previousLatest && !searching && (atBottom || messages.first().mine)) list.requestScrollToItem(0)
        previousLatest = latest
    }
    var query by remember(searching) { mutableStateOf("") }
    val term = query.trim()
    val matches = remember(messages, term) {
        if (term.isEmpty()) emptyList() else messages.filter { it.text.contains(term, true) || it.sharedVideo?.bvid?.contains(term, true) == true }.map { it.seqno }
    }
    var selected by remember(term) { mutableStateOf<Long?>(null) }
    val match = selected?.takeIf { it in matches } ?: matches.firstOrNull()
    val position = matches.indexOf(match)
    LaunchedEffect(match) {
        if (match != null) {
            val index = messages.indexOfFirst { it.seqno == match }
            if (index >= 0) list.scrollToItem(index)
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (searching) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BiliSearchField(
                    query, { query = it }, null, "查找已加载的消息", Modifier.weight(1f),
                    autoFocus = true, accessibilityLabel = "查找聊天记录",
                )
                if (term.isNotEmpty()) {
                    Text("${position + 1}/${matches.size}", style = MaterialTheme.typography.labelMedium)
                    AliStageIconButton(Icons.Filled.KeyboardArrowUp, "更早一条", {
                        selected = matches[(position + 1) % matches.size]
                    }, enabled = matches.size > 1)
                    AliStageIconButton(Icons.Filled.KeyboardArrowDown, "更新一条", {
                        selected = matches[(position + matches.size - 1) % matches.size]
                    }, enabled = matches.size > 1)
                }
            }
            if (term.isNotEmpty() && vm.history.next != null) {
                TextButton(vm.history::more, Modifier.align(Alignment.CenterHorizontally), enabled = !vm.history.paging) {
                    Text(when {
                        vm.history.paging -> "正在查找…"
                        vm.history.pageError != null -> "加载失败，重试查找"
                        else -> "加载更早的记录并查找"
                    })
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val bubbleWidth = (maxWidth * .78f).coerceAtMost(420.dp)
            LazyColumn(
                state = list, reverseLayout = true,
                modifier = Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current, reverseLayout = true),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
            ) {
                itemsIndexed(messages, key = { _, msg -> msg.seqno }) { index, msg ->
                    val previous = messages.getOrNull(index + 1)
                    val newTime = msg.timeText.isNotBlank() && when {
                        previous == null -> true
                        msg.timestampSec <= 0 || previous.timestampSec <= 0 -> msg.timeText != previous.timeText
                        else -> msg.timestampSec - previous.timestampSec >= 300 || msg.timeText.substringBefore(' ') != previous.timeText.substringBefore(' ')
                    }
                    val link = remember(msg) { msg.sharedVideo?.let { UrlHit.Video(it.bvid) } ?: msg.text.messageLink() }
                    val highlight = if (msg.seqno == match) Modifier.background(
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .65f), MaterialTheme.shapes.medium,
                    ) else Modifier
                    Column(Modifier.fillMaxWidth().then(highlight)) {
                        if (newTime) TimeSeparator(msg.timeText)
                        val cover = msg.sharedVideo?.cover.orEmpty()
                        if (link != null && cover.isNotBlank()) {
                            val interaction = remember { MutableInteractionSource() }
                            Column(
                                Modifier.align(if (msg.mine) Alignment.End else Alignment.Start)
                                    .width(minOf(bubbleWidth, 248.dp)).aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
                                    .aliControlFeedback(interaction)
                                    .clickable(interaction, indication = null, role = Role.Button, onClickLabel = "播放视频") { onOpenLink(link) },
                            ) {
                                AsyncImage(
                                    model = app.ailiaili.core.model.cdnThumb(cover, 500, 280),
                                    contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                                )
                                Text(msg.text, Modifier.padding(10.dp), maxLines = 2, style = MaterialTheme.typography.titleSmall)
                            }
                        } else MessageBubble(
                            msg, groupedWithPrev = !newTime && previous?.mine == msg.mine,
                            maxWidth = bubbleWidth, emoteMap = emotes, onPreview = onPreview,
                            appear = msg.seqno > previousLatest,
                        )
                        if (link != null && cover.isBlank()) {
                            TextButton({ onOpenLink(link) }, Modifier.align(if (msg.mine) Alignment.End else Alignment.Start)) {
                                Text(link.actionLabel)
                            }
                        }
                    }
                }
                if (vm.history.next != null) item("older") {
                    if (vm.history.pageError != null || vm.history.paging) {
                        BiliPaginationFooter(vm.history.paging, vm.history.pageError, vm.history::more, retryLabel = "重试加载聊天记录")
                    } else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(vm.history::more) { Text("加载更早的消息") }
                    }
                }
            }
            if (!atBottom && !searching) {
                val pending = messages.takeWhile { it.seqno > lastVisible }.count { !it.mine }
                val modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                val jump: () -> Unit = { scope.launch { list.animateScrollToItem(0) } }
                if (pending > 0) FilledTonalButton(jump, modifier) { Text("$pending 条新消息") }
                else BiliFloatButton(Icons.Filled.KeyboardArrowDown, "回到最新消息", modifier, onClick = jump)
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
    appear: Boolean,
    emoteMap: Map<String, String> = emptyMap(),
    onPreview: (String) -> Unit = {},
) {
    val big = MaterialTheme.shapes.medium.topStart
    val small = MaterialTheme.shapes.extraSmall.topStart
    val shape = if (msg.mine) {
        RoundedCornerShape(topStart = big, topEnd = if (groupedWithPrev) small else big, bottomEnd = small, bottomStart = big)
    } else {
        RoundedCornerShape(topStart = if (groupedWithPrev) small else big, topEnd = big, bottomEnd = big, bottomStart = small)
    }
    val entry = remember { Animatable(if (appear) 0f else 1f) }
    LaunchedEffect(Unit) { if (appear) entry.aliSpringTo(1f, kind = AliSpring.Bouncy) }
    val motion = Modifier.graphicsLayer {
        val progress = entry.value
        alpha = progress.coerceIn(0f, 1f)
        val scale = .88f + .12f * progress
        scaleX = scale
        scaleY = scale
        translationY = (1f - progress) * 14.dp.toPx()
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
            val interaction = remember { MutableInteractionSource() }
            AsyncImage(
                model = app.ailiaili.core.model.cdnThumb(msg.imageUrl, 440),
                contentDescription = "图片消息",
                modifier = motion
                    .width(width).aspectRatio(ratio)
                    .biliPressScale(interaction, .97f)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .aliControlFeedback(interaction)
                    .clickable(interaction, indication = null, role = Role.Button) { onPreview(msg.imageUrl) },
                contentScale = ContentScale.Fit,
            )
        } else {
            Box(
                motion
                    .widthIn(max = maxWidth)
                    .aliMaterial(if (msg.mine) AliMaterial.Accent else AliMaterial.Panel, shape),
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
    val ink = MaterialTheme.colorScheme.onSurface
    if (emoteMap.isEmpty() || !text.contains('[')) {
        Text(text, modifier = modifier, style = MaterialTheme.typography.bodyMedium, color = ink)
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
    CompositionLocalProvider(LocalContentColor provides ink) {
        androidx.compose.foundation.text.BasicText(
            text = annotated,
            modifier = modifier,
            style = MaterialTheme.typography.bodyMedium.merge(
                androidx.compose.ui.text.TextStyle(color = androidx.compose.material3.LocalContentColor.current),
            ),
            inlineContent = inline,
        )
    }
}
