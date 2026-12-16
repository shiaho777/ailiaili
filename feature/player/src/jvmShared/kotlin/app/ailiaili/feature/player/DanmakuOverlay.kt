package app.ailiaili.feature.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.DanmakuTextMeasurer
import app.ailiaili.core.designsystem.drawDanmaku
import app.ailiaili.core.designsystem.rememberDanmakuTextMeasurer
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.player.PlaybackListener
import app.ailiaili.core.player.PlayerEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 弹幕画在视频整幅上，控制栏叠在它上面。位置每帧只改绘制，不触发布局或整页重组。
 */
@Composable
internal fun DanmakuOverlay(
    player: PlayerEngine,
    comments: List<Danmaku>,
    settings: AppSettings,
    avoidCorners: Boolean = false,
    frozen: Boolean = false,
    live: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (comments.isEmpty()) return
    val measurer = rememberDanmakuTextMeasurer(128, danmakuPlatformStyle())
    val delayMs = if (live) 0 else settings.danmakuDelayMs
    val runtime = remember(player, live, delayMs, measurer, settings.danmakuColorful, settings.danmakuPillBackground) {
        DanmakuRuntime(live)
    }
    val cornerOffset by animateDpAsState(
        targetValue = if (avoidCorners) 50.dp else 0.dp,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "danmaku-controls",
    )
    val presence by animateFloatAsState(
        targetValue = if (settings.danmakuEnabled) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Gentle),
        label = "danmaku-presence",
    )
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer {
                alpha = presence * (settings.danmakuOpacityPercent.coerceIn(30, 100) / 100f)
                val spare = size.height * (1f - settings.danmakuAreaPercent.coerceIn(25, 100) / 100f)
                translationY = cornerOffset.toPx().coerceIn(0f, (spare - 6.dp.toPx()).coerceAtLeast(0f))
            }
            .clearAndSetSemantics {}
            .then(DanmakuElement(runtime, player, measurer, frozen, live, delayMs, comments, settings)),
    )
}

private class DanmakuElement(
    val runtime: DanmakuRuntime,
    val player: PlayerEngine,
    val measurer: DanmakuTextMeasurer,
    val frozen: Boolean,
    val live: Boolean,
    val delayMs: Int,
    val comments: List<Danmaku>,
    val settings: AppSettings,
) : ModifierNodeElement<DanmakuNode>() {
    override fun create() = DanmakuNode(this)

    override fun update(node: DanmakuNode) = node.update(this)

    override fun equals(other: Any?): Boolean {
        if (other !is DanmakuElement) return false
        return runtime === other.runtime &&
            player === other.player &&
            measurer === other.measurer &&
            frozen == other.frozen &&
            live == other.live &&
            delayMs == other.delayMs &&
            comments === other.comments &&
            settings === other.settings
    }

    override fun hashCode(): Int {
        var hash = runtime.hashCode()
        hash = 31 * hash + player.hashCode()
        hash = 31 * hash + measurer.hashCode()
        hash = 31 * hash + frozen.hashCode()
        hash = 31 * hash + live.hashCode()
        hash = 31 * hash + delayMs
        hash = 31 * hash + System.identityHashCode(comments)
        return 31 * hash + System.identityHashCode(settings)
    }
}

private class DanmakuNode(private var input: DanmakuElement) : Modifier.Node(), DrawModifierNode {
    private val player get() = input.player
    private val runtime get() = input.runtime
    private var clock: Job? = null
    private var frameNanos = 0L
    private val playerEvents = object : PlaybackListener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = refreshClock()
        override fun onEnded(ended: Boolean) = refreshClock()
        override fun onError() = refreshClock()
        override fun onFirstFrame() = refreshClock()

        override fun onPositionJump() {
            if (!isAttached) return
            runtime.pin(position())
            invalidateDraw()
        }
    }

    override fun onAttach() {
        player.addListener(playerEvents)
        syncInputs()
    }

    override fun onDetach() {
        player.removeListener(playerEvents)
        stopClock()
    }

    fun update(next: DanmakuElement) {
        val rebind = isAttached && player !== next.player
        if (rebind) player.removeListener(playerEvents)
        input = next
        if (rebind) player.addListener(playerEvents)
        if (isAttached) syncInputs()
    }

    private fun position() = runCatching { (player.currentPosition - input.delayMs) / 1000.0 }.getOrDefault(Double.NaN)

    private fun syncInputs() {
        runtime.apply(input.settings)
        runtime.offer(input.comments, position())
        refreshClock()
    }

    private fun refreshClock() {
        if (!isAttached) return
        if (input.frozen || !runtime.wantsFrames || !player.isPlaying) {
            stopClock()
        } else if (clock == null) {
            clock = coroutineScope.launch {
                while (isActive) {
                    withFrameNanos { nanos ->
                        frameNanos = nanos
                        invalidateDraw()
                    }
                }
            }
        }
        invalidateDraw()
    }

    private fun stopClock() {
        clock?.cancel()
        clock = null
        frameNanos = 0L
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val live = input.live
        val measurer = input.measurer
        val sample = if (!live && player.duration <= 0L) Double.NaN else position()
        val playing = clock != null && !player.isBuffering
        val speed = runCatching { player.playbackSpeed }.getOrDefault(1f)
        val now = frameNanos.takeIf { it > 0L } ?: System.nanoTime()
        val videoSec = runtime.presentedSec(sample, playing, now, speed, live)
        if (videoSec.isNaN()) return
        runtime.step(
            videoSec = videoSec,
            widthPx = size.width,
            heightPx = size.height,
            laneHeightPx = (if (runtime.pillBackground) 36.dp else 28.dp).toPx(),
            topInsetPx = 6.dp.toPx(),
            gapPx = 12.dp.toPx(),
            measurer = measurer,
        )
        for (shot in runtime.shots) {
            val fade = shot.alpha(videoSec)
            if (fade <= 0f) continue
            drawDanmaku(shot.layout, Offset(shot.x(videoSec), shot.y), runtime.pillBackground, fade)
        }
    }
}
