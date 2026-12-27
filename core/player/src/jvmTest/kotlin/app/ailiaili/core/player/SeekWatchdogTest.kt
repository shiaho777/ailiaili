package app.ailiaili.core.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeekWatchdogTest {
    @Test
    fun resumesOnlyWhenTheSavedPositionLeavesEnoughToWatch() {
        assertEquals(0L, playbackResumePosition(20_000, 20_000))
        assertEquals(0L, playbackResumePosition(80_000, 60_000))
        assertEquals(0L, playbackResumePosition(50_000, 60_000))
        assertEquals(12_000L, playbackResumePosition(12_000, 60_000))
        assertEquals(0L, playbackResumePosition(12_000, 0))
    }

    @Test
    fun settledWithinTolerance() {
        assertTrue(isSeekSettled(60_000, 60_000))
        assertTrue(isSeekSettled(58_500, 60_000))
        assertTrue(isSeekSettled(61_500, 60_000))
    }

    @Test
    fun overshootCountsAsSettled() {
        assertTrue(isSeekSettled(61_000, 60_000))
    }

    @Test
    fun bouncedBackToStartIsNotSettled() {
        assertFalse(isSeekSettled(2_000, 3_600_000))
        assertFalse(isSeekSettled(0, 60_000))
    }

    @Test
    fun negativeTargetIsSettled() {
        assertTrue(isSeekSettled(0, -1))
    }
    @Test
    fun oldPositionAfterBackwardSeekIsNotConfirmation() {
        assertFalse(isSeekSettled(60_000, 12_000))
        assertTrue(isSeekSettled(12_600, 12_000))
    }

    @Test
    fun earlyEndRequiresRecovery() {
        assertFalse(isCrediblePlaybackEnd(18_000, 120_000))
        assertTrue(isCrediblePlaybackEnd(117_000, 120_000))
        assertTrue(isCrediblePlaybackEnd(1_000, 0))
    }

    @Test
    fun outOfBoundsSeekStaysInsideThePlayableTimeline() {
        assertEquals(44_000L, playbackSeekTarget(46_776, 45_000))
        assertEquals(44_000L, playbackSeekTarget(45_000, 45_000))
        assertEquals(43_700L, playbackSeekTarget(43_700, 45_000))
        assertEquals(0L, playbackSeekTarget(-3_000, 45_000))
        assertEquals(5_000L, playbackSeekTarget(5_000, 0))
        assertEquals(0L, playbackSeekTarget(2, 1))
    }

    @Test
    fun videoSeekWaitsForAFramePublishedAfterTheTimestampArrives() {
        val landing = SeekLanding(needsVideoFrame = true)
        assertFalse(landing.confirms(20_000, 15_000, 70, playing = true))
        assertFalse(landing.missingFrame(70))
        assertFalse(landing.confirms(15_000, 15_000, 71, playing = true))
        assertTrue(landing.missingFrame(71))
        assertNull(landing.renderedTime(71))
        assertEquals(15_000L, landing.renderedTime(72))
        assertFalse(landing.confirms(15_200, 15_000, 71, playing = true))
        assertTrue(landing.confirms(15_400, 15_000, 72, playing = true))
        assertFalse(landing.missingFrame(72))
    }

    @Test
    fun pausedAndAudioOnlySeekCanConfirmWithoutANewFrame() {
        assertTrue(SeekLanding(needsVideoFrame = true).confirms(15_000, 15_000, 0, playing = false))
        assertTrue(SeekLanding(needsVideoFrame = false).confirms(15_000, 15_000, 0, playing = true))
    }

}
