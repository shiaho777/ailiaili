package app.ailiaili.feature.player

import coil3.compose.AsyncImage
import androidx.compose.ui.layout.layout
import androidx.compose.material.icons.filled.CropLandscape
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.data.isDesktopHost
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.BoxWithConstraints
import kotlin.math.abs
import kotlin.math.sin
import androidx.compose.ui.graphics.Shadow
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.shadow.Shadow as DropShadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.animation.core.Animatable
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.aliAmbient
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.aliSpringTo
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageSeekBar
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.decodeImageBytes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.width
import app.ailiaili.core.designsystem.secondaryClick
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.biliPressScale
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.ShotFrame
import app.ailiaili.core.model.SponsorSegment
import app.ailiaili.core.model.USER_AGENT
import app.ailiaili.core.model.VideoShot
import app.ailiaili.core.model.ViewChapter
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.player.PlayerEngine
import app.ailiaili.core.model.ioDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.ailiaili.core.network.get
import kotlin.math.roundToInt

@Composable
internal fun PlayerGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    above: Boolean = false,
    gap: Dp = 46.dp,
    alignStart: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scroll = rememberScrollState()
    var present by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            scroll.scrollTo(0)
            present = true
            progress.aliSpringTo(1f, kind = AliSpring.Bouncy)
        } else if (present) {
            progress.aliSpringTo(0f, kind = AliSpring.Snappy)
            present = false
        }
    }
    if (!present) return
    val gapPx = with(LocalDensity.current) { gap.roundToPx() }
    Popup(
        alignment = when {
            above && alignStart -> Alignment.BottomStart
            above -> Alignment.BottomEnd
            alignStart -> Alignment.TopStart
            else -> Alignment.TopEnd
        },
        offset = if (above) IntOffset(0, -gapPx) else IntOffset(0, gapPx),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier
                    .graphicsLayer {
                        val value = progress.value
                        alpha = value.coerceIn(0f, 1f)
                        val scale = .9f + .1f * value
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(if (alignStart) 0f else 1f, if (above) 1f else 0f)
                    }
                    .widthIn(min = 176.dp, max = 340.dp)
                    .heightIn(max = 460.dp)
                    .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    .verticalScroll(scroll)
                    .padding(vertical = 6.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun PlayerGlassMenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 6.dp)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction, leadingMark = true, focusColor = colors.primary)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leading != null) leading()
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = when {
                !enabled -> colors.onSurfaceVariant.copy(alpha = .5f)
                selected -> colors.primary
                else -> colors.onSurface
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) trailing()
    }
}

@Composable
internal fun PlayerGlassDivider(modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Spacer(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .height(1.dp)
            .drawWithCache {
                onDrawBehind { drawRect(line) }
            },
    )
}

@Composable
internal fun ListeningPanel(cover: String, title: String, clock: String, playing: Boolean, waiting: Boolean) {
    val status = when {
        waiting -> "正在缓冲"
        playing -> "正在聆听"
        else -> "已暂停"
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().aliAmbient(onMedia = true).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        val compact = maxHeight < 300.dp
        val artwork: @Composable () -> Unit = {
            if (cover.isNotBlank()) AsyncImage(
                model = cover, contentDescription = null,
                modifier = Modifier.size(if (compact) 64.dp else 148.dp).clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.Crop,
            )
        }
        val details: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    color = AliColors.StageInk,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListeningIndicator(playing, waiting)
                    Text("$status $clock", color = AliColors.StageMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (compact) {
            Row(
                Modifier.padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                artwork()
                details()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                artwork()
                details()
            }
        }
    }
}

@Composable
internal fun ListeningIndicator(playing: Boolean, waiting: Boolean, modifier: Modifier = Modifier) {
    val tint = aliPlaybackAccent()
    val bars = remember { List(5) { Animatable(.55f) } }
    LaunchedEffect(playing, waiting) {
        if (!playing || waiting) return@LaunchedEffect
        var step = 0
        while (isActive) {
            step++
            bars.forEachIndexed { index, bar ->
                launch { bar.aliSpringTo(.3f + .62f * abs(sin(step * .9f + index * 1.4f)), kind = AliSpring.Bouncy) }
            }
            delay(300)
        }
    }
    if (waiting || !playing) {
        val icon = when {
            waiting -> Icons.Filled.HourglassEmpty
            playing -> Icons.Filled.Headphones
            else -> Icons.Rounded.Pause
        }
        Icon(icon, null, modifier.size(36.dp, 28.dp), tint = tint)
        return
    }
    Canvas(modifier.size(36.dp, 28.dp)) {
        val stroke = 4.dp.toPx()
        repeat(5) { index ->
            val fraction = bars[index].value.coerceIn(.05f, 1f)
            val x = stroke / 2 + index * (size.width - stroke) / 4
            drawLine(tint, Offset(x, size.height - stroke / 2), Offset(x, size.height * (1 - fraction)), stroke, StrokeCap.Round)
        }
    }
}

@Composable
internal fun PlayerChromeEdge(
    visible: Boolean,
    top: Boolean,
    shadeHeight: Dp = 0.dp,
    feathered: Boolean = false,
    hideImmediately: Boolean,
    modifier: Modifier = Modifier,
    onHidden: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = EnterTransition.None,
        exit = ExitTransition.None,
    ) {
        val opacity by transition.animateFloat(
            transitionSpec = {
                when {
                    targetState == EnterExitState.Visible -> tween(140)
                    hideImmediately -> snap()
                    else -> tween(110)
                }
            },
            label = "player-controls",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val hidden by rememberUpdatedState(onHidden)
        DisposableEffect(Unit) { onDispose { hidden?.invoke() } }
        val alignment = if (top) Alignment.TopCenter else Alignment.BottomCenter
        Box(contentAlignment = alignment) {
            if (shadeHeight > 0.dp) {
                val shade = Modifier.fillMaxWidth().height(shadeHeight)
                if (feathered) {
                    PlayerEdgeShadow(top, shade) { opacity }
                } else {
                    Spacer(shade.drawWithCache {
                        onDrawBehind { drawRect(AliColors.StageMedia, alpha = .56f * opacity) }
                    })
                }
            }
            Box(
                Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = opacity
                },
                contentAlignment = alignment,
                content = content,
            )
        }
    }
}

@Composable
private fun PlayerEdgeShadow(top: Boolean, modifier: Modifier, opacity: () -> Float) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val tile = 64.dp
        val horizontal = maxWidth / tile
        val vertical = maxHeight / tile
        val shadow = DropShadow(
            radius = 29.dp,
            spread = 32.dp,
            offset = DpOffset(0.dp, if (top) (-69).dp else 69.dp),
            color = AliColors.StageMedia.copy(alpha = if (top) .55f else .65f),
        )
        Spacer(
            Modifier.requiredSize(tile).graphicsLayer {
                clip = true
                alpha = opacity()
                scaleX = horizontal
                scaleY = vertical
            }.dropShadow(RectangleShape, shadow)
        )
    }
}

internal fun Modifier.playerTopContrast(icon: ImageVector, iconSize: Dp = 20.dp, enabled: Boolean = true) = drawWithCache {
    val paths = icon.root.filterIsInstance<VectorPath>().map { PathParser().addPathNodes(it.pathData).toPath() }
    val side = iconSize.roundToPx().toFloat()
    val scale = side / icon.viewportWidth
    val mirror = icon.autoMirror && layoutDirection == LayoutDirection.Rtl
    val left = (size.width - side) / 2 + if (mirror) side else 0f
    val top = (size.height - side) / 2
    val edge = Stroke(1.6.dp.toPx() / scale, join = StrokeJoin.Round)
    val soft = Stroke(3.6.dp.toPx() / scale, join = StrokeJoin.Round)
    val opacity = if (enabled) 1f else .5f
    onDrawBehind {
        withTransform({
            translate(left, top)
            scale(if (mirror) -scale else scale, scale, Offset.Zero)
        }) {
            paths.forEach { path ->
                drawPath(path, Color.Black, alpha = .16f * opacity, style = soft)
                drawPath(path, Color.Black, alpha = .52f * opacity, style = edge)
            }
        }
    }
}

@Composable
internal fun PlayerTopControls(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    playbackHistory: PlayerHistoryControls? = null,
    landscape: (@Composable RowScope.() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val back = Icons.AutoMirrored.Filled.ArrowBack
        AliStageIconButton(back, "返回", onBack, Modifier.playerTopContrast(back), overVideo = true)
        if (playbackHistory != null && (playbackHistory.canGoBack || playbackHistory.canGoForward)) {
            PlayerHistoryButtons(playbackHistory, overVideo = true)
        }
        if (landscape != null) landscape() else Spacer(Modifier.weight(1f))
        trailing()
    }
}

internal class PlayerBarLayout(
    width: Dp,
    canSend: Boolean,
    canSelect: Boolean,
    canAdvance: Boolean,
    hasSpeed: Boolean,
    hasQuality: Boolean,
    hasSubtitles: Boolean,
    hasQueue: Boolean,
) {
    private var space = width - 44.dp
    private fun take(amount: Int): Boolean {
        if (space < amount.dp) return false
        space -= amount.dp
        return true
    }
    val danmaku = space >= 0.dp
    val send = canSend && take(44)
    val speed = hasSpeed && take(66)
    val selection = canSelect && take(50)
    val quality = hasQuality && take(88)
    val subtitles = hasSubtitles && take(50)
    val queue = hasQueue && take(50)
    val sendText = send && take(22)
    val advance = selection && canAdvance && take(44)
    val selectionCount = selection && take(62)
    val queueCount = queue && take(62)
}

@Composable
internal fun DanmakuButton(enabled: Boolean, onSettings: (() -> Unit)? = null, onToggle: () -> Unit) {
    val label = if (enabled) "关闭弹幕" else "打开弹幕"
    val interaction = remember { MutableInteractionSource() }
    val ink = if (enabled) aliPlaybackAccent() else AliColors.StageMuted
    PlayerControlHint(if (onSettings != null) "$label · 右键设置" else label, DesktopShortcut.Danmaku) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .aliControlFeedback(interaction, focusColor = ink, surfaceFeedback = false)
                .semantics { contentDescription = label; selected = enabled }
                .then(if (onSettings == null) Modifier else Modifier.secondaryClick(onSettings))
                .combinedClickable(
                    interactionSource = interaction, indication = null, role = Role.Button,
                    onLongClickLabel = "弹幕设置", onLongClick = onSettings, onClick = onToggle,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(24.dp, 20.dp).biliPressScale(interaction, .95f)
                    .border(1.5.dp, ink, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("弹", Modifier.clearAndSetSemantics {}, color = ink, fontSize = 12.sp,
                    lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (!enabled) Canvas(Modifier.fillMaxSize()) {
                    drawLine(ink, Offset(0f, size.height), Offset(size.width, 0f), 1.6.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
internal fun PlayerControlLabel(
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true,
    minWidth: Dp,
    hint: String = label,
    compact: Boolean = false,
    draft: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val accent = aliPlaybackAccent()
    PlayerControlHint(hint) {
        Box(
            Modifier.widthIn(min = minWidth).height(44.dp).clip(MaterialTheme.shapes.small)
                .aliControlFeedback(interaction, focusColor = accent, surfaceFeedback = false)
                .semantics { contentDescription = hint }
                .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
            Text(
                label,
                modifier = Modifier.padding(horizontal = 4.dp).biliPressScale(interaction, .95f),
                color = when {
                    !enabled -> AliColors.StageMuted.copy(alpha = .5f)
                    active -> accent
                    hovered -> Color.White
                    else -> AliColors.StageInk
                },
                style = style.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (active || hovered) Canvas(Modifier.align(Alignment.BottomCenter).width(16.dp).height(10.dp)) {
                drawLine(if (active) accent else Color.White, Offset(0f, center.y), Offset(size.width, center.y),
                    2.dp.toPx(), StrokeCap.Round)
            }
            if (draft) Canvas(Modifier.align(Alignment.TopEnd).size(14.dp)) { drawCircle(accent, 2.5.dp.toPx()) }
        }
    }
}

/**
 * 进度时钟只重组这一行。播放页其余部分不跟着 currentPosition 刷新。
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class TransportProgress {
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var buffered by mutableLongStateOf(-1L)
    var dragging by mutableStateOf(false)
    var drag by mutableFloatStateOf(0f)
    val playhead: Long get() = if (dragging && duration > 0) (drag * duration).toLong() else position
}

@Composable
internal fun rememberTransportProgress(engine: PlayerEngine, mediaKey: String, live: Boolean, playing: Boolean): TransportProgress {
    val progress = remember(engine, mediaKey, live) { TransportProgress() }
    LaunchedEffect(progress, playing) {
        if (live) return@LaunchedEffect
        while (isActive) {
            if (!progress.dragging) {
                runCatching { engine.currentPosition }.onSuccess { progress.position = it.coerceAtLeast(0L) }
            }
            runCatching { engine.duration }.onSuccess { progress.duration = it.coerceAtLeast(0L) }
            progress.buffered = runCatching { engine.bufferedPositionMs }.getOrNull() ?: -1L
            delay(if (playing) 200 else 500)
        }
    }
    return progress
}

@Composable
internal fun PlayerTransport(
    progress: TransportProgress,
    live: Boolean,
    playing: Boolean,
    ended: Boolean,
    onScrubbing: (Boolean) -> Unit,
    onSeek: (Long) -> Unit,
    returnOrigin: JumpOrigin?,
    onReturn: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    volumeControl: @Composable () -> Unit,
    marks: List<SponsorSegment> = emptyList(),
    chapters: List<ViewChapter> = emptyList(),
    chaptersOpen: Boolean = false,
    onChaptersOpen: (Boolean) -> Unit = {},
    shot: VideoShot? = null,
    fullscreen: Boolean,
    compact: Boolean,
    mediaKey: String,
    speed: Float,
    notes: List<TimeNote>,
    onJump: () -> Unit,
    theater: Boolean,
    onTheater: (() -> Unit)?,
    actions: @Composable RowScope.(Dp) -> Unit,
    onToggleFullscreen: () -> Unit,
    /** A-B 循环区间（毫秒）；null 不画。 */
    abRange: Pair<Long, Long>? = null,
    modifier: Modifier = Modifier,
) {
    val duration = progress.duration
    var hover by remember(progress, compact) { mutableFloatStateOf(-1f) }
    val reportScrubbing by rememberUpdatedState(onScrubbing)
    DisposableEffect(compact, progress) {
        onDispose {
            if (progress.dragging) {
                progress.dragging = false
                reportScrubbing(false)
            }
        }
    }
    val submitSeek by rememberUpdatedState(onSeek)
    fun scrub(fraction: Float) {
        if (!progress.dragging) reportScrubbing(true)
        hover = -1f
        progress.dragging = true
        progress.drag = fraction.coerceIn(0f, 1f)
    }
    fun finishScrub() {
        if (!progress.dragging) return
        if (duration > 0) {
            progress.position = progress.playhead.coerceIn(0L, duration)
            submitSeek(progress.position)
        }
        progress.dragging = false
        reportScrubbing(false)
    }
    val timeline: @Composable (Modifier) -> Unit = { lane ->
        Column(lane) {
            val playhead = progress.playhead
            val buffered = progress.buffered
            if (returnOrigin != null && !progress.dragging && duration > 0) {
                SeekReturnPin(returnOrigin, remember(returnOrigin) { MutableInteractionSource() }, onReturn)
            }
            if (duration > 0 && (notes.isNotEmpty() || chapters.isNotEmpty() || marks.isNotEmpty() || abRange != null)) {
                TimelineMarks(chapters, marks, abRange, duration, notes)
            }
            AliStageSeekBar(
                value = if (duration > 0) (playhead.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                onValueChange = ::scrub,
                onValueChangeFinished = ::finishScrub,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .semantics {
                        contentDescription = "播放进度"
                        stateDescription = "${formatClock(playhead)} / ${formatClock(duration)}"
                    }
                    .timelineMouse(mediaKey, duration > 0, { hover = it }, ::scrub, ::finishScrub),
                enabled = duration > 0,
                buffered = if (duration > 0 && buffered >= 0) (buffered.toDouble() / duration).toFloat() else null,
            )
        }
    }
    @Composable
    fun Preview() {
        val preview = if (progress.dragging) progress.drag else hover
        var lastPreview by remember(mediaKey) { mutableFloatStateOf(0f) }
        if (preview >= 0f) SideEffect { lastPreview = preview }
        val fraction = if (preview >= 0f) preview else lastPreview
        AnimatedVisibility(
            visible = !live && preview >= 0f && duration > 0,
            enter = fadeIn(aliSpring(AliSpring.Gentle)),
            exit = fadeOut(aliSpring(AliSpring.Snappy)),
            modifier = Modifier.layout { measurable, constraints ->
                val child = measurable.measure(constraints.copy(minWidth = 0))
                val inset = TimelineInset.roundToPx()
                val center = inset + fraction * (constraints.maxWidth - inset * 2)
                layout(constraints.maxWidth, child.height) {
                    child.place((center - child.width / 2).roundToInt().coerceIn(0, constraints.maxWidth - child.width), 0)
                }
            },
        ) {
            val ms = (fraction * duration).toLong()
            val seconds = (ms / 1000).toInt()
            val chapter = chapters.lastOrNull { seconds >= it.fromSec && (it.toSec <= it.fromSec || seconds < it.toSec) }
            val note = notes.minByOrNull { abs(it.playback.positionMs - ms) }?.takeIf { abs(it.playback.positionMs - ms) <= 1500 }
            val label = note?.text?.ifBlank { "我的笔记" } ?: chapter?.title
            SeekPreview(shot?.frameAt(seconds), formatClock(ms), label)
        }
    }
    Column(
        modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 14.dp, vertical = 6.dp),
    ) {
        if (!live) Preview()
        val clockStyle = MaterialTheme.typography.labelMedium.copy(
            fontFeatureSettings = "tnum",
            shadow = if (!isDesktopHost()) Shadow(Color.Black, Offset(0f, 1f), 4f) else null,
        )
        @Composable
        fun TimeButton() {
            val source = remember { MutableInteractionSource() }
            val elapsed by remember(progress) { derivedStateOf { progress.playhead / 1000 } }
            val remaining by remember(progress, speed) {
                derivedStateOf { remainingTime(progress.playhead, progress.duration, speed) / 1000 }
            }
            val playhead = elapsed * 1000
            val hint = if (duration > 0) "还剩 ${formatClock(remaining * 1000)} · 跳转到时间" else "正在读取时长"
            PlayerControlHint(hint, DesktopShortcut.JumpToTime) {
                Text(
                    if (compact) formatClock(playhead) else "${formatClock(playhead)} / ${formatClock(duration)}",
                    modifier = Modifier.clip(MaterialTheme.shapes.small)
                        .aliControlFeedback(source, focusColor = aliPlaybackAccent())
                        .clickable(source, null, enabled = duration > 0, role = Role.Button, onClickLabel = "跳转到时间", onClick = onJump)
                        .padding(horizontal = 6.dp, vertical = if (compact) 6.dp else 12.dp),
                    color = AliColors.StageInk, style = clockStyle, maxLines = 1,
                )
            }
        }
        if (!live) {
            if (compact) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    TimeButton()
                    timeline(Modifier.weight(1f))
                    Text(formatClock(duration), Modifier.padding(6.dp), color = AliColors.StageInk,
                        style = clockStyle, maxLines = 1)
                }
            } else timeline(Modifier.fillMaxWidth())
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerShortcutButton(
                when {
                    ended -> Icons.Rounded.Replay
                    playing -> Icons.Rounded.Pause
                    else -> Icons.Rounded.PlayArrow
                },
                if (ended) "从头重播" else if (playing) "暂停" else "播放",
                DesktopShortcut.PlayPause,
                onTogglePlay,
            )
            volumeControl()
            if (live) Text("直播", color = AliColors.StageInk, style = clockStyle)
            else if (!compact) TimeButton()
            BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                val hasChapters = !live && duration > 0 && chapters.isNotEmpty()
                val actionWidth = maxWidth - if (hasChapters) 88.dp else 44.dp
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    actions(actionWidth)
                    if (hasChapters) {
                        PlayerChapterMenu(chapters, progress, chaptersOpen, onChaptersOpen, onSeek)
                    }
                }
            }
            if (onTheater != null) {
                PlayerShortcutButton(
                    if (theater) Icons.AutoMirrored.Filled.ViewSidebar else Icons.Filled.CropLandscape,
                    if (theater) "退出影院模式" else "影院模式",
                    DesktopShortcut.Theater, onTheater, selected = theater,
                )
            }
            PlayerShortcutButton(
                if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                if (fullscreen && theater) "返回影院模式" else if (fullscreen) "退出全屏" else "全屏",
                DesktopShortcut.Fullscreen,
                onToggleFullscreen, selected = fullscreen,
            )
        }
    }
}

@Composable
private fun PlayerChapterMenu(
    chapters: List<ViewChapter>,
    progress: TransportProgress,
    expanded: Boolean,
    onExpanded: (Boolean) -> Unit,
    onSeek: (Long) -> Unit,
) {
    val current by remember(chapters, progress, expanded) {
        derivedStateOf {
            val seconds = if (expanded) progress.playhead / 1000 else -1
            chapters.lastOrNull { seconds >= it.fromSec && (it.toSec <= it.fromSec || seconds < it.toSec) }
        }
    }
    Box {
        AliStageIconButton(Icons.AutoMirrored.Filled.ViewList, "章节", { onExpanded(true) }, selected = expanded, overVideo = true)
        PlayerGlassMenu(expanded = expanded, onDismissRequest = { onExpanded(false) }, above = true) {
            chapters.forEach { chapter ->
                PlayerGlassMenuItem(
                    label = chapter.title,
                    selected = chapter == current,
                    onClick = {
                        onExpanded(false)
                        onSeek(chapter.fromSec * 1000L)
                    },
                    trailing = {
                        Text(
                            formatClock(chapter.fromSec * 1000L),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )
            }
        }
    }
}

@Composable
internal fun Modifier.playerSliderMouse(
    interaction: MutableInteractionSource,
    change: (Float) -> Unit,
    finish: () -> Unit = {},
): Modifier {
    val update by rememberUpdatedState(change)
    val commit by rememberUpdatedState(finish)
    val drag = remember(interaction) { mutableStateOf<DragInteraction.Start?>(null) }
    DisposableEffect(interaction) {
        onDispose { drag.value?.let { interaction.tryEmit(DragInteraction.Cancel(it)) } }
    }
    return timelineMouse("slider", true, {}, { fraction ->
        if (drag.value == null) {
            val start = DragInteraction.Start()
            drag.value = start
            interaction.tryEmit(start)
        }
        update(fraction)
    }, {
        drag.value?.let { interaction.tryEmit(DragInteraction.Stop(it)) }
        drag.value = null
        commit()
    })
}

internal fun Modifier.timelineMouse(
    mediaKey: String,
    enabled: Boolean,
    onHover: (Float) -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
): Modifier = pointerInput(mediaKey, enabled) {
    if (!enabled) return@pointerInput
    awaitPointerEventScope {
        val inset = TimelineInset.toPx()
        var tracking = false
        var releasePending = false
        while (true) {
            val event = if (releasePending) {
                withTimeoutOrNull(600L) { awaitPointerEvent(PointerEventPass.Initial) }
            } else awaitPointerEvent(PointerEventPass.Initial)
            if (event == null) {
                tracking = false
                releasePending = false
                onRelease()
                continue
            }
            val mouse = event.changes.firstOrNull { it.type == PointerType.Mouse } ?: continue
            val fraction = ((mouse.position.x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)).coerceIn(0f, 1f)
            if (event.type == PointerEventType.Press && event.buttons.isPrimaryPressed && !mouse.isConsumed) {
                tracking = true
            }
            when {
                tracking -> {
                    mouse.consume()
                    releasePending = !mouse.pressed && event.buttons.isPrimaryPressed
                    onDrag(fraction)
                    if (!mouse.pressed && !releasePending) {
                        tracking = false
                        onRelease()
                    }
                }
                event.type == PointerEventType.Exit -> onHover(-1f)
                event.type == PointerEventType.Move && !mouse.pressed -> onHover(fraction)
            }
        }
    }
}

internal val TimelineInset = 10.dp
internal val StackedTransportClearance = 100.dp
internal val InlineTransportClearance = 68.dp

@Composable
private fun TimelineMarks(
    chapters: List<ViewChapter>,
    marks: List<SponsorSegment>,
    abRange: Pair<Long, Long>?,
    duration: Long,
    notes: List<TimeNote>,
) {
    val tick = AliColors.StageInk
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = TimelineInset)
            .height(7.dp)
            .drawWithCache {
                fun x(ms: Double): Float = ((ms / duration).coerceIn(0.0, 1.0) * size.width).toFloat()
                val sponsorBands = marks.map { Triple(x(it.startSec * 1000), x(it.endSec * 1000), sponsorMarkColor(it.category)) }
                val chapterPositions = chapters.map { x(it.fromSec * 1000.0).coerceAtMost((size.width - 1.dp.toPx()).coerceAtLeast(0f)) }
                val notePositions = notes.map { x(it.playback.positionMs.toDouble()) }
                val loop = abRange?.let { x(it.first.toDouble()) to x(it.second.toDouble()) }
                val laneHeight = 2.dp.toPx()
                val corner = CornerRadius(laneHeight / 2f)
                onDrawBehind {
                    sponsorBands.forEach { (start, end, color) ->
                        if (end > start) {
                            drawRoundRect(color, Offset(start, 0f), Size(end - start, laneHeight), corner)
                        }
                    }
                    loop?.let { (start, end) ->
                        if (end > start) {
                            drawRoundRect(Color(0xFFF4CA8D), Offset(start, size.height - laneHeight), Size(end - start, laneHeight), corner)
                        }
                    }
                    notePositions.forEach { position ->
                        drawCircle(Color(0xFFFFD787), 2.5.dp.toPx(), Offset(position, center.y))
                    }
                    chapterPositions.forEach { position ->
                        drawRect(tick, Offset(position, 0f), Size(1.dp.toPx(), size.height))
                    }
                }
            },
    )
}

@Composable
private fun SeekPreview(frame: ShotFrame?, clock: String, chapter: String?) {
    Column(
        Modifier.widthIn(max = 196.dp).padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (frame != null) ShotStill(frame)
        AliVideoText(clock, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
        if (!chapter.isNullOrBlank()) AliVideoText(chapter, style = MaterialTheme.typography.labelSmall)
    }
}

internal class ShotCache(private val limitBytes: Long = 16L * 1024 * 1024, private val maxSheets: Int = 4) {
    private val sheets = LinkedHashMap<String, ImageBitmap>(8, 0.75f, true)
    private val ImageBitmap.bytes: Long get() = width.toLong() * height * 4
    private var used = 0L

    operator fun get(url: String): ImageBitmap? = sheets[url]

    operator fun set(url: String, image: ImageBitmap) {
        sheets.remove(url)?.let { used -= it.bytes }
        if (image.bytes > limitBytes) return
        sheets[url] = image
        used += image.bytes
        while (used > limitBytes || sheets.size > maxSheets) {
            val oldest = sheets.keys.first()
            used -= sheets.remove(oldest)!!.bytes
        }
    }
}

@Composable
private fun ShotStill(frame: ShotFrame) {
    val cache = remember { ShotCache() }
    var image by remember(frame.url) { mutableStateOf(cache[frame.url]) }
    LaunchedEffect(frame.url) {
        val cached = cache[frame.url]
        if (cached != null) {
            image = cached
            return@LaunchedEffect
        }
        val loaded = withContext(ioDispatcher) { loadShot(frame.url) } ?: return@LaunchedEffect
        cache[frame.url] = loaded
        image = loaded
    }
    val src = image ?: return
    if (src.width <= 0 || src.height <= 0) return
    val columns = frame.columns.coerceAtLeast(1)
    val rows = frame.rows.coerceAtLeast(1)
    val cellW = if (frame.cellWidth > 0) frame.cellWidth else src.width / columns
    val cellH = if (frame.cellHeight > 0) frame.cellHeight else src.height / rows
    val left = (frame.column * cellW).coerceIn(0, src.width - 1)
    val top = (frame.row * cellH).coerceIn(0, src.height - 1)
    val cropW = cellW.coerceAtMost(src.width - left).coerceAtLeast(1)
    val cropH = cellH.coerceAtMost(src.height - top).coerceAtLeast(1)
    Canvas(
        Modifier
            .size(width = 160.dp, height = 90.dp)
            .clip(MaterialTheme.shapes.small),
    ) {
        drawImage(
            src,
            srcOffset = IntOffset(left, top),
            srcSize = IntSize(cropW, cropH),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        )
    }
}

private fun loadShot(url: String): ImageBitmap? = runCatching {
    val maxBytes = 4 * 1024 * 1024
    val resp = AppGraph.http.get(
        url,
        mapOf(
            "Referer" to "https://www.bilibili.com/",
            "User-Agent" to USER_AGENT,
        ),
        maxBytes = maxBytes + 1,
    )
    if (!resp.isSuccessful || resp.body.size > maxBytes) return null
    decodeImageBytes(resp.body)
}.getOrNull()

private fun sponsorMarkColor(category: String): Color = when (category) {
    "sponsor" -> Color(0xFFCBC0E9)
    "selfpromo" -> Color(0xFFFFB74D)
    "intro" -> Color(0xFF4FC3F7)
    "outro" -> Color(0xFF9575CD)
    "preview" -> Color(0xFF4DB6AC)
    "poi_highlight" -> Color(0xFFFFD54F)
    else -> Color(0xFFBDBDBD)
}
