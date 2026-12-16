package app.ailiaili.feature.player

import app.ailiaili.core.model.Danmaku
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackRecoveryTest {
    @Test
    fun successfulUrlLookupDoesNotResetFailureBudget() {
        val recovery = LiveRecovery()
        repeat(3) {
            recovery.starting()
            recovery.observe(true, 0)
            recovery.observe(true, 20_000)
            assertEquals(it + 1, recovery.retry())
        }
        assertNull(recovery.retry())
        recovery.reset()
        assertEquals(1, recovery.retry())
    }

    @Test
    fun onlyUninterruptedPlaybackAfterFirstFrameRestoresBudget() {
        val recovery = LiveRecovery()
        recovery.retry()
        recovery.firstFrame()
        recovery.observe(true, 0)
        recovery.observe(false, 9_000)
        recovery.observe(true, 12_000)
        assertEquals(2, recovery.retry())
        recovery.firstFrame()
        recovery.observe(true, 13_000)
        recovery.observe(true, 23_000)
        assertEquals(1, recovery.retry())
    }

    @Test
    fun samePartAndNeighboringSeeksKeepSegmentsAndLocalEchoes() {
        val window = DanmakuWindow()
        val first = Danmaku(1.0, "first", 1, 1)
        val second = first.copy(timeSec = 361.0, text = "second")
        window.moveTo(0)
        window.loaded(0, listOf(first))
        window.loaded(1, listOf(second))
        assertFalse(window.moveTo(0))
        assertEquals(listOf(first, second), window.merged(listOf(first)))
        window.moveTo(1)
        assertFalse(window.needs(1, 0))
        window.moveTo(0)
        assertFalse(window.needs(0, 0))
        window.moveTo(4)
        assertTrue(window.merged(emptyList()).isEmpty())
    }

    @Test
    fun segmentRetriesBackOffAndStop() {
        val window = DanmakuWindow()
        window.moveTo(0)
        for (now in listOf(0L, 2000L, 6000L, 14000L)) {
            assertTrue(window.needs(0, now))
            window.failed(0, now)
            assertFalse(window.needs(0, now + 500))
        }
        assertFalse(window.needs(0, 60000))
    }
}
