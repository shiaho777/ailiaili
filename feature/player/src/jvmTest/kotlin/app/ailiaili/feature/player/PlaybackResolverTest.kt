package app.ailiaili.feature.player

import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoPage
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackResolverTest {
    private val video = VideoItem("BV1", aid = 17, cid = 12, author = "owner", likeCount = 80, durationSec = 150)
    private val pages = listOf(VideoPage(11, 1, "first", 30), VideoPage(12, 2, "second", 45))
    private val fallback = PlaybackResolver({ Result.failure(IllegalStateException("unavailable")) }, { Result.success(pages) })

    @Test
    fun fallbackResolvesTheRequestedPartAndPreservesKnownMetadata() = runBlocking {
        val selected = fallback.resolve(video, startMs = 0).getOrThrow()
        assertEquals(12L, selected.detail.cid)
        assertEquals("second", selected.detail.title)
        assertEquals(45, selected.detail.durationSec)
        assertEquals("owner", selected.detail.owner)
        assertEquals(80L, selected.detail.likeCount)
        assertFalse(selected.detail.hasFullStats)
        assertEquals(0L, selected.startMs)
    }

    @Test
    fun explicitPageTakesPriorityWithoutReusingAnotherPartsPosition() = runBlocking {
        val detail = fallback.resolve(video).getOrThrow().detail
        val resolver = PlaybackResolver({ Result.success(detail) }, { error("redundant request") })
        val selected = resolver.resolve(video, startPage = 1, startMs = 9000).getOrThrow()
        assertEquals(11L, selected.detail.cid)
        assertNull(selected.startMs)
        assertEquals(9000L, resolver.resolve(video.copy(cid = 0), 1, 9000).getOrThrow().startMs)
    }

    @Test
    fun deletedPartDoesNotTransferItsPositionToTheFirstPart() = runBlocking {
        val selected = fallback.resolve(video.copy(cid = 999), startMs = 1200).getOrThrow()
        assertEquals(11L, selected.detail.cid)
        assertNull(selected.startMs)
        assertNull(fallback.resolve(video.copy(cid = 0), startPage = 99, startMs = 1234).getOrThrow().startMs)
    }

    @Test
    fun queueUsesKnownCidWithoutAnotherRequestButRequiresAPlayablePart() = runBlocking {
        val failure = IllegalStateException("unavailable")
        var reads = 0
        val resolver = PlaybackResolver({ Result.failure(failure) }, { reads++; Result.success(emptyList()) })
        val selected = resolver.resolve(video, startMs = 600L, loadPartsOnFailure = false).getOrThrow()
        assertEquals(12L, selected.detail.pages.single().cid)
        assertEquals(600L, selected.startMs)
        assertEquals(0, reads)
        assertEquals(failure, resolver.resolve(video.copy(cid = 0), loadPartsOnFailure = false).exceptionOrNull())
        assertEquals(1, reads)
    }

    @Test
    fun cancelledSelectionDoesNotStartFallbackOrPublishAResult() = runBlocking {
        var published = false
        val job = launch {
            val resolver = PlaybackResolver({
                cancel()
                Result.failure(IllegalStateException("late response"))
            }, { error("unexpected fallback") })
            resolver.resolve(video)
            published = true
        }
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(published)
    }
}
