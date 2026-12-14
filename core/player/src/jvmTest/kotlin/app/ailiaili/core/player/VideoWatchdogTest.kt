package app.ailiaili.core.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VideoWatchdogTest {
    @Test
    fun detectsMissingFirstFrameAndFrozenPlayback() {
        for (frame in listOf(0, 124)) {
            val watch = VideoWatchdog(frame)
            for (second in 0..4) assertNull(watch.sample(second, frames = frame))
            assertEquals(VideoStall.NoFrames, watch.sample(5, frames = frame))
        }
    }

    @Test
    fun distinguishesStalledStartupFromLateFrames() {
        val watch = VideoWatchdog(0)
        for (second in 0..14) assertNull(watch.sample(second, position = 0, rendering = false))
        assertEquals(VideoStall.NoProgress, watch.sample(15, position = 0, rendering = false))
    }

    @Test
    fun pauseSeekBufferingAndSleepDoNotCountAsFrozenVideo() {
        val watch = VideoWatchdog(0)
        for (second in 0..40) {
            assertNull(watch.sample(second, paused = second < 18, seeking = second in 18..34, rendering = second > 36))
        }
        assertNull(watch.sample(50))
        assertNull(watch.sample(51, position = 100))
    }

    @Test
    fun freshFramesAndSlowButProgressingStreamsResetObservation() {
        val watch = VideoWatchdog(0)
        for (second in 0..45) {
            assertNull(watch.sample(second, position = second * 250L, frames = second / 4))
        }
    }

    @Test
    fun pausedSeekOnlyReopensIfPlaybackDoesNotResume() {
        val watch = VideoWatchdog(40)
        watch.seek(paused = true)
        for (second in 0..20) assertNull(watch.sample(second, position = 58000, paused = true))
        for (second in 21..23) assertNull(watch.sample(second, position = 58000, frames = second))
        assertEquals(VideoStall.StalledResume, watch.sample(24, position = 58000, frames = 24))
        watch.seek(paused = true)
        for (second in 25..32) assertNull(watch.sample(second, position = 58000L + second * 250, frames = second))
    }

    @Test
    fun duplicateFrameCallbacksCannotHideAStoppedClock() {
        val watch = VideoWatchdog(0)
        for (second in 0..14) assertNull(watch.sample(second, position = 58000, frames = second))
        assertEquals(VideoStall.NoProgress, watch.sample(15, position = 58000, frames = 15))
    }

    private fun VideoWatchdog.sample(
        second: Int,
        position: Long = second * 1000L,
        frames: Int = 0,
        paused: Boolean = false,
        seeking: Boolean = false,
        rendering: Boolean = true,
    ) = observe(second * 1000L, position, frames, paused, seeking, rendering)
}
