package app.ailiaili.feature.player

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.Quality
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class PlaybackStreamsTest {
    private val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
        _, method, _ -> error(method.name)
    } as BiliRepository
    private val target = StreamTarget("BV1", 1L, 0)
    private fun stream(cid: Long, qn: Int, dash: Boolean = true) = PlayInfo(
        "video-$cid", if (dash) "audio" else null, emptyList(), 5000, listOf(Quality(qn, "quality-$qn")), qn,
    )

    @Test
    fun lateLiveResponseDoesNotReplaceLatestQuality() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun livePlay(roomId: Long, qn: Int): Result<LivePlayInfo> {
                if (qn == 1) withContext(NonCancellable) { release.await() }
                return Result.success(LivePlayInfo("url-$qn", qn))
            }
        }
        val streams = PlaybackStreams(repo, this)
        val started = mutableListOf<Int>()
        streams.live(7, 1, { fail(it.message) }) { started += it.currentQn }
        yield()
        streams.live(7, 2, { fail(it.message) }) { started += it.currentQn }
        yield()
        release.complete(Unit)
        yield()
        assertEquals(2, streams.liveInfo.value?.currentQn)
        assertEquals(listOf(2), started)
        assertFalse(streams.switching)
    }

    @Test
    fun cancelledEpisodeDoesNotStartFallbackOrOverwriteNewPart() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val calls = mutableListOf<Long>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun pgcPlay(epId: Long, aid: Long, cid: Long, qn: Int): Result<PlayInfo> {
                withContext(NonCancellable) { release.await() }
                return Result.failure(IllegalStateException())
            }
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls += cid
                return Result.success(stream(cid, qn))
            }
        }
        val streams = PlaybackStreams(repo, this)
        streams.play(target.copy(episode = 3), 1, 80, false, { fail() }) { fail() }
        yield()
        streams.play(target.copy(cid = 2), 1, 64, false, { fail() }) {}
        release.complete(Unit)
        yield()
        assertEquals(listOf(2L), calls)
        assertEquals("video-2", streams.info.value?.videoUrl)
        assertEquals(64, streams.info.value?.actualQn)
    }

    @Test
    fun oldCatalogCannotPolluteNewPartAndFailedSwitchKeepsPlayingQuality() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                if (cid == 1L && forceDash) withContext(NonCancellable) { release.await() }
                return Result.success(stream(cid, if (forceDash) 112 else qn, forceDash || cid != 1L))
            }
        }
        val streams = PlaybackStreams(repo, this)
        streams.play(target, 1, 32, false, { fail() }) {}
        yield()
        yield()
        val previous = requireNotNull(streams.info.value)
        val next = target.copy(cid = 2)
        streams.play(next, 1, 64, false, { fail() }) {}
        assertNull(streams.info.value)
        yield()
        release.complete(Unit)
        yield()
        var failure: String? = null
        streams.play(next, 1, 80, false, { failure = it.message }) { error("engine") }
        yield()
        streams.audio(previous, previous.copy(audioQn = 1), { fail() }) { fail() }
        yield()
        assertEquals("engine", failure)
        assertEquals(listOf(64), streams.info.value?.qualities?.map { it.qn })
        assertEquals(64, streams.info.value?.actualQn)
        assertFalse(streams.switching)
    }

    @Test
    fun episodeFallbackAndCatalogUseRequestedQualityAndResetCancelsPendingAudio() = runBlocking {
        val calls = mutableListOf<Pair<Int, Boolean>>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun pgcPlay(epId: Long, aid: Long, cid: Long, qn: Int) =
                Result.failure<PlayInfo>(IllegalStateException())
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls += qn to forceDash
                return Result.success(stream(cid, if (forceDash) 80 else qn, forceDash))
            }
        }
        val streams = PlaybackStreams(repo, this)
        streams.play(target.copy(episode = 5), 1, 32, false, { fail() }) {}
        yield()
        streams.play(target, 1, 64, false, { fail() }) {}
        yield()
        yield()
        assertEquals(listOf(32 to false, 64 to false, 64 to true), calls)
        val current = requireNotNull(streams.info.value)
        assertEquals(listOf(80, 64), current.qualities.map { it.qn })
        streams.audio(current, current.copy(audioQn = 1), { fail() }) { kotlinx.coroutines.awaitCancellation() }
        yield()
        assertTrue(streams.switching)
        streams.reset()
        assertNull(streams.info.value)
        assertFalse(streams.switching)
    }
}
