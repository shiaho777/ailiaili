package app.ailiaili.core.player

import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

internal fun isSeekSettled(newTimeMs: Long, targetMs: Long): Boolean =
    targetMs < 0 || newTimeMs >= 0 && abs(newTimeMs - targetMs) <= 1_500

internal fun isCrediblePlaybackEnd(positionMs: Long, durationMs: Long): Boolean =
    durationMs <= 0 || positionMs >= durationMs - minOf(3_500L, durationMs / 10)

internal class SeekLanding(val needsVideoFrame: Boolean) {
    private data class Landing(val timeMs: Long, val frame: Int)
    private val acknowledged = AtomicReference<Landing?>()

    fun confirms(timeMs: Long, targetMs: Long, frame: Int, playing: Boolean): Boolean {
        if (!isSeekSettled(timeMs, targetMs)) return false
        if (!needsVideoFrame || !playing) return true
        acknowledged.compareAndSet(null, Landing(timeMs, frame))
        return renderedTime(frame) != null
    }

    fun renderedTime(frame: Int): Long? = acknowledged.get()?.takeIf { frame > it.frame }?.timeMs

    fun missingFrame(frame: Int): Boolean = acknowledged.get()?.let { frame <= it.frame } == true
}
