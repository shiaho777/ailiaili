package app.ailiaili.core.player

internal enum class VideoStall { NoFrames, NoProgress, StalledResume }

internal class VideoWatchdog(val initialFrame: Int) {
    private var lastSample = -1L
    private var lastProgress = 0L
    private var lastFrame = 0L
    private var framePosition = 0L
    private var position = 0L
    private var generation = -1

    private var checkResume = false
    private var resumedAt = 0L
    private var resumePosition = 0L

    fun seek(paused: Boolean) {
        lastSample = -1
        checkResume = paused
    }

    fun observe(
        now: Long,
        positionMs: Long,
        frames: Int,
        paused: Boolean,
        seeking: Boolean,
        rendering: Boolean,
    ): VideoStall? {
        if (paused || seeking) {
            lastSample = -1
            return null
        }
        val reset = lastSample == -1L || now - lastSample !in 1..2_500 || positionMs < position
        if (reset || positionMs != position) lastProgress = now
        if (checkResume) {
            if (reset) {
                resumedAt = now
                resumePosition = positionMs
            }
            if (positionMs - resumePosition >= 400) {
                checkResume = false
            } else if (now - resumedAt >= 3_000) {
                checkResume = false
                return VideoStall.StalledResume
            }
        }
        if (reset || frames != generation || !rendering) {
            lastFrame = now
            framePosition = positionMs
        }
        position = positionMs
        generation = frames
        lastSample = now
        return when {
            now - lastProgress >= 15_000 -> VideoStall.NoProgress
            now - lastFrame >= 5_000 && positionMs - framePosition >= 1_000 && lastProgress == now -> VideoStall.NoFrames
            else -> null
        }
    }
}
