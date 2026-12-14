package app.ailiaili.core.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AudioRecoveryTest {
    @Test
    fun audioOutputStallReselectsThenRebuildsOnlyOnce() {
        val recovery = AudioRecovery()
        val actions = (0..25).mapNotNull { second -> recovery.observe(reading(second, played = 50)) }
        assertEquals(listOf(AudioRepair.ReselectTrack, AudioRepair.RebuildInput), actions)

        recovery.reset()
        assertEquals(
            listOf(AudioRepair.ReselectTrack),
            (0..5).mapNotNull { second -> recovery.observe(reading(second, played = 80)) },
        )
    }

    @Test
    fun reportsAccumulatingDropsWhileVideoAndAudioAreStillAdvancing() {
        val recovery = AudioRecovery()
        val actions = (0..4).mapNotNull { second ->
            recovery.observe(reading(second, played = (second + 1) * 30, lost = second * 2))
        }
        assertEquals(listOf(AudioRepair.ReselectTrack), actions)
    }

    @Test
    fun ignoresSteadyPlaybackAndFrozenVideo() {
        val steady = AudioRecovery()
        val frozen = AudioRecovery()
        for (second in 0..20) {
            assertNull(steady.observe(reading(second, played = second * 50)))
            assertNull(frozen.observe(reading(second, played = 50).copy(frames = 7)))
        }
    }

    @Test
    fun missingSplitTrackSkipsReselectionAndReopensOnlyOnce() {
        val recovery = AudioRecovery()
        val actions = (0..25).mapNotNull { second ->
            recovery.observe(reading(second, played = 0), canReselect = false)
        }
        assertEquals(listOf(AudioRepair.RebuildInput), actions)
    }

    @Test
    fun stalledSplitTrackGetsANewRepairBudgetAfterEachExplicitSeek() {
        val recovery = AudioRecovery()
        repeat(3) {
            recovery.reset()
            val actions = (0..20).mapNotNull { second -> recovery.observe(reading(second, played = 0)) }
            assertEquals(listOf(AudioRepair.ReselectTrack, AudioRepair.RebuildInput), actions)
        }
    }

    @Test
    fun lateAudioOutputWithinGracePeriodNeedsNoRepair() {
        val recovery = AudioRecovery()
        for (second in 0..15) {
            assertNull(recovery.observe(reading(second, played = (second - 4).coerceAtLeast(0) * 50)))
        }
    }

    @Test
    fun clearingTheWindowAndCounterResetsDoNotCreateAFalseStall() {
        val recovery = AudioRecovery()
        for (second in 0..4) assertNull(recovery.observe(reading(second, played = 100)))
        recovery.clearWindow()
        for (second in 5..9) assertNull(recovery.observe(reading(second, played = 100)))
        assertNull(recovery.observe(reading(10, played = 1)))
        for (second in 11..14) assertNull(recovery.observe(reading(second, played = 1)))
        assertEquals(AudioRepair.ReselectTrack, recovery.observe(reading(15, played = 1)))
    }

    private fun reading(second: Int, played: Int, lost: Int = 0): AudioReading = AudioReading(
        atMs = second * 1_000L,
        positionMs = second * 1_000L,
        frames = second * 24,
        decoded = played * 2,
        played = played,
        lost = lost,
    )
}
