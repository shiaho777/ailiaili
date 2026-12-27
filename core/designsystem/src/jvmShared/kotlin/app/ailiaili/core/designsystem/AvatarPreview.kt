package app.ailiaili.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.ailiaili.core.data.saveImageBytes
import app.ailiaili.core.model.USER_AGENT
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.network.SharedHttp
import app.ailiaili.core.network.get
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiLightboxDefaults
import ui.feice.mochi.basic.rememberMochiLightboxState

/**
 * 全屏图片预览：双指/滚轮缩放、拖动平移、双击在 1x / 2x 之间切换。
 *
 * 头像、评论图片、封面都可以复用。图片按 Fit 完整显示，不再出现
 * “只看到中间一小块”的问题。
 *
 * [urls] 提供多图时支持左右切换：触屏横滑、桌面左右箭头按钮与 ←/→ 键；
 * 放大状态下横滑先平移图片，缩回 1x 才翻页，两套手势不打架。
 */
@Composable
fun AvatarPreviewDialog(
    url: String,
    name: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
    urls: List<String> = emptyList(),
    onPageChange: (Int) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val pages = remember(urls, url) { urls.ifEmpty { listOf(url) } }
    var index by remember(pages) {
        mutableStateOf(pages.indexOf(url).coerceAtLeast(0))
    }
    val current = pages.getOrElse(index) { url }
    val scale = remember { Animatable(1f) }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var container by remember { mutableStateOf(IntSize.Zero) }
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(current) {
        scale.aliSpringTo(1f, kind = AliSpring.Gentle)
        offset.animateTo(Offset.Zero, aliSpring(AliSpring.Gentle))
        swipeAccum = 0f
    }

    fun turn(delta: Int) {
        val next = (index + delta).coerceIn(0, pages.lastIndex)
        if (next != index) {
            index = next
            onPageChange(next)
        }
    }

    fun bounds(at: Float): Offset = Offset(
        ((at - 1f) * container.width / 2f).coerceAtLeast(0f),
        ((at - 1f) * container.height / 2f).coerceAtLeast(0f),
    )

    fun settle() {
        scope.launch {
            val limit = bounds(scale.value)
            offset.animateTo(
                Offset(offset.value.x.coerceIn(-limit.x, limit.x), offset.value.y.coerceIn(-limit.y, limit.y)),
                aliSpring(AliSpring.Spatial),
            )
            if (scale.value < 1f) scale.aliSpringTo(1f, kind = AliSpring.Spatial)
        }
    }

    fun applyScale(nextRaw: Float, kind: AliSpring = AliSpring.Spatial) {
        val next = nextRaw.coerceIn(1f, 5f)
        scope.launch {
            scale.aliSpringTo(next, kind = kind)
            val limit = bounds(next)
            offset.animateTo(
                Offset(offset.value.x.coerceIn(-limit.x, limit.x), offset.value.y.coerceIn(-limit.y, limit.y)),
                aliSpring(kind),
            )
        }
    }

    val transformable = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale.value * zoomChange).coerceIn(1f, 5f)
        val limit = bounds(next)
        val raw = offset.value + panChange
        scope.launch {
            scale.snapTo(next)
            offset.snapTo(Offset(rubberBand(raw.x, limit.x), rubberBand(raw.y, limit.y)))
        }
    }

    val lightbox = rememberMochiLightboxState()
    val close by rememberUpdatedState(onDismiss)
    LaunchedEffect(lightbox) {
        lightbox.open(Unit)
        snapshotFlow { lightbox.isItemHidden(Unit) }.first { !it }
        close()
    }
    Dialog(
        onDismissRequest = lightbox::dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> { lightbox.dismiss(); true }
                        Key.DirectionLeft -> { turn(-1); true }
                        Key.DirectionRight -> { turn(1); true }
                        else -> false
                    }
                },
        ) {
            MochiLightbox(
                state = lightbox,
                backdrop = null,
                blurRadius = 0.dp,
                targetAspectRatio = maxWidth.value / maxHeight.value.coerceAtLeast(1f),
                colors = MochiLightboxDefaults.colors(fallbackScrimColor = AliColors.StageMedia),
                caption = {
                    Text(
                        text = when {
                            scale.value > 1f -> "双击还原 · 拖动平移"
                            pages.size > 1 -> "左右滑动切换 · 双击放大 · 双指/滚轮缩放"
                            else -> "双击放大 · 双指/滚轮缩放"
                        },
                        color = AliColors.StageMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
            ) {
                AsyncImage(
                    model = current,
                    contentDescription = name,
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { container = it }
                        .graphicsLayer(
                            scaleX = scale.value,
                            scaleY = scale.value,
                            translationX = offset.value.x,
                            translationY = offset.value.y,
                        )
                        .pointerInput(pages.size, index) {
                            detectTapGestures(
                                onDoubleTap = {
                                    applyScale(if (scale.value > 1f) 1f else 2f)
                                },
                            )
                        }
                        .pointerInput(pages.size, scale.value > 1.01f, index) {
                            // 1x 时横滑翻页；放大后让位给平移手势。
                            if (pages.size < 2 || scale.value > 1.01f) return@pointerInput
                            detectHorizontalDragGestures(
                                onDragEnd = { swipeAccum = 0f; settle() },
                                onDragCancel = { swipeAccum = 0f; settle() },
                            ) { change, drag ->
                                change.consume()
                                swipeAccum += drag
                                if (abs(swipeAccum) > 96f) {
                                    turn(if (swipeAccum < 0f) 1 else -1)
                                    swipeAccum = 0f
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                var wasDown = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    val down = event.changes.any { it.pressed }
                                    if (wasDown && !down) settle()
                                    wasDown = down
                                }
                            }
                        }
                        .zoomOnScroll { dy ->
                            applyScale(scale.value * if (dy < 0f) 1.12f else 0.89f, AliSpring.Snappy)
                        }
                        .transformable(state = transformable, canPan = { scale.value > 1.01f }),
                    contentScale = ContentScale.Fit,
                )
            }
            if (lightbox.activeKey == null) return@BoxWithConstraints
            if (pages.size > 1) {
                if (index > 0) {
                    AliStageIconButton(
                        Icons.AutoMirrored.Filled.ArrowBack, "上一张", { turn(-1) },
                        modifier = Modifier.align(Alignment.CenterStart).padding(8.dp), onMedia = true,
                    )
                }
                if (index < pages.lastIndex) {
                    AliStageIconButton(
                        Icons.AutoMirrored.Filled.ArrowForward, "下一张", { turn(1) },
                        modifier = Modifier.align(Alignment.CenterEnd).padding(8.dp), onMedia = true,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .aliVideoScrim(top = true)
                    .systemBarsPadding()
                    .padding(start = 8.dp, end = 68.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        append(name.ifBlank { "图片预览" })
                        if (pages.size > 1) append(" · ${index + 1}/${pages.size}")
                    },
                    color = AliColors.StageInk,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
                AliStageIconButton(Icons.Filled.Download, "保存图片", onClick = {
                    scope.launch {
                        val message = saveImage(current, name)
                        onSaved(message)
                        lightbox.dismiss()
                    }
                }, onMedia = true)
            }
            StageReveal(scale.value > 1.01f, modifier = Modifier.align(Alignment.BottomEnd).systemBarsPadding().padding(16.dp)) {
                Text(
                    text = "${(scale.value * 10f).roundToInt() / 10f}×",
                    color = AliColors.StageInk,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .aliMaterial(AliMaterial.Playback, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private fun rubberBand(value: Float, limit: Float): Float = when {
    value > limit -> limit + (value - limit) * .32f
    value < -limit -> -limit + (value + limit) * .32f
    else -> value
}

private suspend fun saveImage(url: String, name: String): String = withContext(ioDispatcher) {
    runCatching {
        val bytes = SharedHttp.default.get(
            url,
            mapOf(
                "User-Agent" to USER_AGENT,
                "Referer" to "https://www.bilibili.com/",
            ),
        ).body
        saveImageBytes(bytes, name.ifBlank { "image" })
    }.getOrElse { "保存失败：${it.message}" }
}
