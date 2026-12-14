package app.ailiaili.feature.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
    val measurer = rememberDanmakuTextMeasurer(128, danmakuPlatformStyle())
    val delayMs = if (live) 0 else settings.danmakuDelayMs
    val runtime = remember(delayMs, measurer, settings.danmakuColorful, settings.danmakuPillBackground) {
        DanmakuRuntime()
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
    SideEffect {
        runtime.apply(settings)
        val sec = runCatching { (player.currentPosition - delayMs) / 1000.0 }.getOrDefault(0.0)
        runtime.offer(comments, sec)
    }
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
            .then(DanmakuElement(runtime, player, measurer, frozen, live, delayMs)),
    )
}

private class DanmakuElement(
    private val runtime: DanmakuRuntime,
    private val player: PlayerEngine,
    private val measurer: DanmakuTextMeasurer,
    private val frozen: Boolean,
    private val live: Boolean,
    private val delayMs: Int,
) : ModifierNodeElement<DanmakuNode>() {
    override fun create() = DanmakuNode(runtime, player, measurer, frozen, live, delayMs)

    override fun update(node: DanmakuNode) {
        node.runtime = runtime
        node.rebindPlayer(player)
        node.measurer = measurer
        node.frozen = frozen
        node.live = live
        node.delayMs = delayMs
    }

    override fun equals(other: Any?): Boolean {
        if (other !is DanmakuElement) return false
        return runtime === other.runtime &&
            player === other.player &&
            measurer === other.measurer &&
            frozen == other.frozen &&
            live == other.live &&
            delayMs == other.delayMs
    }

    override fun hashCode(): Int {
        var hash = runtime.hashCode()
        hash = 31 * hash + player.hashCode()
        hash = 31 * hash + measurer.hashCode()
        hash = 31 * hash + frozen.hashCode()
        hash = 31 * hash + live.hashCode()
        hash = 31 * hash + delayMs
        return hash
    }
}

private class DanmakuNode(
    var runtime: DanmakuRuntime,
    var player: PlayerEngine,
    var measurer: DanmakuTextMeasurer,
    var frozen: Boolean,
    var live: Boolean,
    var delayMs: Int,
) : Modifier.Node(), DrawModifierNode {
    private var clock: Job? = null
    @Volatile private var frameNanos = 0L
    private val playerEvents = object : PlaybackListener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            invalidateDraw()
        }

        override fun onPositionJump() {
            // 无论暂停还是播放中，seek 后都立即把弹幕钟钉到新位置。
            // 播放中不钉的话，墙钟会从旧位置继续外推，和视频缓存冲突。
            pinNow()
            invalidateDraw()
        }
    }

    override fun onAttach() {
        bindPlayer()
        clock = coroutineScope.launch {
            while (isActive) {
                withFrameNanos { nanos ->
                    frameNanos = nanos
                    if (runtime.wantsFrames && player.isPlaying) invalidateDraw()
                }
            }
        }
    }

    override fun onDetach() {
        unbindPlayer()
        clock?.cancel()
        clock = null
    }

    fun rebindPlayer(next: PlayerEngine) {
        if (player === next) return
        unbindPlayer()
        player = next
        if (isAttached) bindPlayer()
    }

    private fun bindPlayer() {
        runCatching { player.addListener(playerEvents) }
    }

    private fun unbindPlayer() {
        runCatching { player.removeListener(playerEvents) }
    }

    private fun pinNow() {
        val sec = runCatching { (player.currentPosition - delayMs) / 1000.0 }.getOrDefault(Double.NaN)
        runtime.pin(sec)
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val durationMs = runCatching { player.duration }.getOrDefault(0L)
        val sample = if (!live && durationMs <= 0L) {
            Double.NaN
        } else {
            runCatching { (player.currentPosition - delayMs) / 1000.0 }.getOrDefault(0.0)
        }
        // 缓冲中即使 VLC 还报 isPlaying=true，也不能让弹幕按墙钟继续跑。
        val playing = runCatching { player.isPlaying }.getOrDefault(false) &&
            !frozen &&
            !runCatching { player.isBuffering }.getOrDefault(false)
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
