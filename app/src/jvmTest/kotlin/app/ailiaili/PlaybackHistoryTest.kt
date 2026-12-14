package app.ailiaili

import androidx.lifecycle.SavedStateHandle
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.QueueItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackHistoryTest {
    @Test
    fun restoresPlannedQueueStartPositionsIncludingAnExplicitRestart() {
        val state = SavedStateHandle()
        val queue = listOf(QueueItem("BV1", 1, plannedStartMs = 0L), QueueItem("BV2", 2, plannedStartMs = 97000L),
            QueueItem("BV3", 3))
        ShellViewModel(state).push(Dest.Play("BV1", cid = 1, queue = queue, stopAfterQueue = true))
        val restored = ShellViewModel(state).current as Dest.Play
        assertEquals(queue, restored.queue)
        assertTrue(restored.stopAfterQueue)
    }

    @Test
    fun localPlaylistRestoresPartOrderSkippingMissingFilesAndDuplicates() {
        val first = CacheEntry("BV1", "One", "", "/one", null, 80, cid = 1)
        val second = first.copy(cid = 2, videoPath = "/two")
        val route = Dest.Local("BV1", 2, listOf(second.key, "gone/7", first.key, second.key))
        val state = SavedStateHandle()
        ShellViewModel(state).push(route)
        assertEquals(route.copy(keys = listOf(second.key, "gone/7", first.key)), ShellViewModel(state).current)
        assertEquals(listOf(second, first), route.resolveLocal(listOf(first, second)))
        assertEquals(listOf(first), Dest.Local("BV1", 1).resolveLocal(listOf(second, first)))
    }

    @Test
    fun closingThePlayerPreservesSessionNavigationAcrossMediaTypes() {
        val shell = ShellViewModel(SavedStateHandle())
        val video = Dest.Play("BV1", cid = 17)
        val live = Dest.Live(72, "直播")
        val local = Dest.Local("BV1", cid = 17)
        for (media in listOf(video, live, local)) {
            shell.push(media)
            shell.recordPlayback(media, media)
            shell.pop()
        }

        shell.push(local)
        shell.recordPlayback(local, local)
        assertTrue(shell.movePlayback(local, -1))
        assertEquals(live, shell.current)
        shell.recordPlayback(live, live)
        assertTrue(shell.movePlayback(live, -1))
        assertEquals(video, shell.current)
        shell.recordPlayback(video, video)
        assertFalse(shell.canMovePlayback(video, -1))
        assertTrue(shell.movePlayback(video, 1))
        assertEquals(listOf(Dest.Home, live), shell.stack)
    }

    @Test
    fun revisitingAVideoReopensTheLastPartAndKeepsForwardHistory() {
        val shell = ShellViewModel(SavedStateHandle())
        val video = Dest.Play("BV1", startPage = 1, startAtMs = 1200)
        val lastPart = Dest.Play("BV1", cid = 42)
        val next = Dest.Play("BV2", cid = 100)
        shell.push(video)
        shell.recordPlayback(video, video.copy(cid = 41))
        shell.recordPlayback(video, lastPart)
        assertFalse(shell.canMovePlayback(video, -1))
        shell.push(next)
        shell.recordPlayback(next, next)

        assertTrue(shell.movePlayback(next, -1))
        assertEquals(lastPart, shell.current)
        shell.recordPlayback(lastPart, lastPart)
        assertTrue(shell.movePlayback(lastPart, 1))
        assertEquals(next, shell.current)
    }

    @Test
    fun failedAndAbandonedLoadsLeaveBothDirectionsIntact() {
        val shell = ShellViewModel(SavedStateHandle())
        val first = Dest.Play("BV1")
        val missing = Dest.Local("BV2", cid = 31)
        val last = Dest.Live(43, "直播")
        for (media in listOf(first, missing, last)) {
            shell.push(media)
            shell.recordPlayback(media, media)
        }
        assertTrue(shell.movePlayback(last, -1))
        assertEquals(missing, shell.current)
        assertTrue(shell.movePlayback(missing, 1))
        shell.recordPlayback(missing, missing)
        shell.recordPlayback(last, last)

        val failed = Dest.Play("BV3")
        shell.push(failed)
        assertTrue(shell.movePlayback(failed, -1))
        assertEquals(last, shell.current)
        shell.recordPlayback(last, last)
        assertFalse(shell.canMovePlayback(last, 1))
        assertTrue(shell.movePlayback(last, -1))
        assertEquals(missing, shell.current)
    }

    @Test
    fun newPlaybackAfterMovingBackReplacesTheForwardBranch() {
        val history = PlaybackHistory()
        val first = Dest.Play("BV1")
        val second = Dest.Play("BV2")
        val third = Dest.Play("BV3")
        history.record(first, first)
        history.record(second, second)
        assertEquals(first, history.move(second, -1))
        history.record(first, first)
        assertTrue(history.canMove(first, 1))
        history.record(third, third)
        assertEquals(first, history.move(third, -1))
        history.record(first, first)
        assertEquals(third, history.move(first, 1))
    }
}
