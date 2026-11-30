package app.ailiaili.core.player

import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

internal fun isSeekSettled(newTimeMs: Long, targetMs: Long): Boolean =
    targetMs < 0 || newTimeMs >= 0 && abs(newTimeMs - targetMs) <= 1_500

internal fun isCrediblePlaybackEnd(positionMs: Long, durationMs: Long): Boolean =
    durationMs <= 0 || positionMs >= durationMs - minOf(3_500L, durationMs / 10)

internal class SeekLanding(val needsVideoFrame: Boolean) {
    private val acknowledgedFrame = AtomicInteger(-1)

    fun confirms(timeMs: Long, targetMs: Long, frame: Int, playing: Boolean): Boolean {
        if (!isSeekSettled(timeMs, targetMs)) return false
        if (!needsVideoFrame || !playing) return true
        acknowledgedFrame.compareAndSet(-1, frame)
        return frame > acknowledgedFrame.get()
    }

    fun missingFrame(frame: Int): Boolean = acknowledgedFrame.get().let { it >= 0 && frame <= it }
}
