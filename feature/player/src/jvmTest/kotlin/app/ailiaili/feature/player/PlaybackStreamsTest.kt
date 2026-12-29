package app.ailiaili.feature.player

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.AudioQuality
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.Session
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.Quality
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.QueueItem
import app.ailiaili.core.model.VideoPage
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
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
    fun countdownTransfersOneInFlightQueueRequestWithoutChangingThePlannedStart() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val video = VideoItem("BV2", cid = 2)
        val detail = video.openingDetail(90_000)
        var calls = 0
        var details = 0
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings())
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean): Result<VideoDetail> {
                details++
                return Result.success(detail)
            }
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls++
                started.complete(Unit)
                release.await()
                return Result.success(stream(cid, qn))
            }
        }
        val next = NextPlayback.Queue(1, QueueItem(video.bvid, video.cid, plannedStartMs = 12_000))
        val countdown = CountdownOpening(repo, next, VideoItem("BV1", cid = 1).openingDetail(5000))
        countdown.begin(this, true)
        countdown.begin(this, true)
        kotlinx.coroutines.withTimeout(3000) { started.await() }
        val hint = checkNotNull(countdown.take(true))
        assertNull(countdown.take(true))
        countdown.cancel()
        val prepared = repo.prepareVideo(this, StreamTarget(video.bvid, video.cid, 0), null, hint) { _, _ -> }.await()
        val resolver = PlaybackResolver({ error("duplicate detail") }, { error("duplicate pages") })
        val selection = resolver.resolve(video, startMs = next.item.plannedStartMs, preparedDetail = prepared.detail)
        assertEquals(12_000L, selection.getOrThrow().startMs)
        release.complete(Unit)
        assertEquals("video-2", checkNotNull(prepared.opening).request.await().getOrThrow().videoUrl)
        assertEquals(1, calls)
        assertEquals(1, details)
    }

    @Test
    fun countdownSkipsIneligibleTargetsAndCancelsOnRouteAccountOrNetworkChanges() = runBlocking {
        val current = VideoItem("BV1", cid = 1).openingDetail(5000)
        val part = NextPlayback.Part(VideoPage(2, 2, "second", 30))
        val started = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val stopped = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings())
            override val session = MutableStateFlow(Session())
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                try {
                    started.trySend(Unit)
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    stopped.trySend(Unit)
                }
            }
        }
        for (next in listOf(NextPlayback.Queue(1, QueueItem("BV2")), NextPlayback.Queue(1, QueueItem("BV2", 2, epId = 5)),
                NextPlayback.Related(1, VideoItem("BV3", cid = 3)), part)) {
            val countdown = CountdownOpening(repo, next, current)
            countdown.begin(this, next != part)
            assertNull(countdown.take(true))
        }
        kotlinx.coroutines.withTimeout(5000) {
            for (change in 0..5) {
                repo.settings.value = AppSettings()
                repo.session.value = Session()
                val countdown = CountdownOpening(repo, part, current)
                countdown.begin(this, true)
                started.receive()
                when (change) {
                    0 -> countdown.cancel()
                    1 -> repo.settings.value = AppSettings(defaultQn = 64)
                    2 -> repo.settings.value = AppSettings(cdnMode = CdnMode.Auto)
                    3 -> repo.session.value = Session(sessData = "guest", dedeUserId = "2")
                    4 -> repo.settings.value = AppSettings(autoPlayNext = false)
                }
                assertNull(countdown.take(change != 5))
                stopped.receive()
            }
        }
    }

    @Test
    fun defaultRouteReusesServerAddressAndSkipsManualAndLowQualityHints() = runBlocking {
        val seed = VideoItem("BV1", aid = 8, cid = 1, title = "selected")
        val address = stream(1, 80).copy(backupUrls = listOf("backup"))
        val ready = CompletableDeferred<Unit>()
        var calls = 0
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings())
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean) = Result.success(seed.openingDetail(5000))
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls++
                ready.complete(Unit)
                return Result.success(address)
            }
        }
        val hints = OpeningHints(repo, this)
        val batch = launch { hints.stage(listOf(seed)) }
        kotlinx.coroutines.withTimeout(3000) { ready.await() }
        val hint = checkNotNull(hints.take(target, null))
        batch.join()
        val media = mutableListOf<PlayInfo>()
        val pressed = repo.prepareVideo(this, target, null, hint) { info, refresh ->
            assertNull(refresh)
            media += info
        }
        assertEquals(address, checkNotNull(pressed.await().opening).request.await().getOrThrow())
        assertEquals(listOf(address), media)
        for (config in listOf(AppSettings(cdnMode = CdnMode.Manual), AppSettings(defaultQn = 64))) {
            repo.settings.value = config
            kotlinx.coroutines.withTimeout(1000) {
                hints.stage(listOf(seed))
                hints.anticipate(seed)
            }
            assertNull(hints.take(target, null))
        }
        assertEquals(1, calls)
    }

    @Test
    fun visibleCardsHandOffDirectClicksAndDropUnselectedRequests() = runBlocking {
        val requested = java.util.concurrent.ConcurrentLinkedQueue<Long>()
        val ready = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val video = VideoItem("BV1", cid = 1)
        val detail = PlaybackResolver({ Result.failure(Exception()) }, { Result.success(emptyList()) })
            .resolve(video).getOrThrow().detail
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80, cdnMode = CdnMode.Auto))
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean) = Result.success(detail)
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                requested.add(cid)
                if (requested.size == 2) ready.complete(Unit)
                if (cid == 2L) try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    stopped.complete(Unit)
                }
                release.await()
                return Result.success(stream(cid, qn))
            }
        }
        val hints = OpeningHints(repo, this)
        val visible = launch {
            hints.stage(listOf(video.copy(cid = 0), video, video, VideoItem("BV2", cid = 2), VideoItem("BV3", cid = 3)))
        }
        kotlinx.coroutines.withTimeout(3000) { ready.await() }
        hints.anticipate(video)
        val hint = checkNotNull(hints.take(target, null))
        visible.join()
        kotlinx.coroutines.withTimeout(3000) { stopped.await() }
        val prefetched = mutableListOf<String>()
        val clicked = repo.prepareVideo(this, target, null, hint) { next, _ -> prefetched += next.videoUrl }
        release.complete(Unit)
        val opened = clicked.await()
        assertEquals(detail, opened.detail.getOrThrow())
        assertEquals("video-1", checkNotNull(opened.opening).request.await().getOrThrow().videoUrl)
        assertEquals(listOf("video-1"), prefetched)
        assertNull(hints.take(target, null))
        assertEquals(listOf(1L, 2L), requested.sorted())
    }

    @Test
    fun visibleResultsSurviveScrollAndNearbyClicksButRejectExpiredOrChangedRequests() = runBlocking {
        val requested = java.util.concurrent.ConcurrentLinkedQueue<Long>()
        val lastPair = CompletableDeferred<Unit>()
        val videos = (1L..8L).map { VideoItem("BV$it", cid = it) }
        val detail = PlaybackResolver({ Result.failure(Exception()) }, { Result.success(emptyList()) })
            .resolve(videos.first()).getOrThrow().detail
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80, cdnMode = CdnMode.Auto))
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean) = Result.success(detail.copy(bvid = bvid))
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                requested.add(cid)
                if (requested.size == 6) lastPair.complete(Unit)
                if (cid > 4) kotlinx.coroutines.awaitCancellation()
                return Result.success(stream(cid, qn))
            }
        }
        var time = 0L
        val hints = OpeningHints(repo, this) { time += 600_000_000L; time }
        val first = launch { hints.stage(videos) }
        kotlinx.coroutines.withTimeout(3000) { lastPair.await() }
        first.cancelAndJoin()
        val overlap = launch(start = CoroutineStart.UNDISPATCHED) { hints.stage(videos.take(4).reversed()) }
        hints.anticipate(videos[2])
        val picked = checkNotNull(hints.take(target.copy(bvid = "BV3", cid = 3), null))
        assertEquals("video-3", picked.stream.request.await().getOrThrow().videoUrl)
        overlap.join()
        assertTrue(checkNotNull(hints.take(target, null)).detail.await().isSuccess)
        assertNull(hints.take(target.copy(bvid = "BV5", cid = 5), null))
        time += 30_000_000_000L
        assertNull(hints.take(target.copy(bvid = "BV2", cid = 2), null))
        assertEquals((1L..6L).toList(), requested.sorted())
        val changed = launch(start = CoroutineStart.UNDISPATCHED) { hints.stage(videos.take(1)) }
        repo.settings.value = repo.settings.value.copy(blockPcdn = !repo.settings.value.blockPcdn)
        assertNull(hints.take(target, null))
        changed.join()
    }

    @Test
    fun failedSpeculationDoesNotPreventAConfirmedClick() = runBlocking {
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80, cdnMode = CdnMode.Auto))
            override val session = MutableStateFlow(Session())
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean) =
                Result.success(stream(cid, qn))
        }
        val failed = CompletableDeferred<Result<PlayInfo>>()
        val hint = OpeningStream(target, 80, null, failed)
        val clicked = checkNotNull(repo.prepareOpening(this, target, null, hint))
        yield()
        failed.complete(Result.failure(java.io.IOException()))
        assertEquals("video-1", clicked.request.await().getOrThrow().videoUrl)
    }

    @Test
    fun hoverHandsOffOneInFlightAddressAndPrefetchesOnlyOnPress() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val detailStarted = CompletableDeferred<Unit>()
        val video = VideoItem("BV1", cid = 1)
        val detail = PlaybackResolver({ Result.failure(Exception()) }, { Result.success(emptyList()) })
            .resolve(video).getOrThrow().detail
        var calls = 0
        var details = 0
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80, cdnMode = CdnMode.Auto))
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean): Result<VideoDetail> {
                details++
                detailStarted.complete(Unit)
                release.await()
                return Result.success(detail)
            }
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls++
                started.complete(Unit)
                release.await()
                return Result.success(stream(cid, qn))
            }
        }
        val hints = OpeningHints(repo, this)
        val hover = launch(start = CoroutineStart.UNDISPATCHED) { hints.anticipate(video) }
        kotlinx.coroutines.withTimeout(5000) {
            started.await()
            detailStarted.await()
        }
        val hint = checkNotNull(hints.take(target, null))
        assertNull(hints.take(target, null))
        hover.cancelAndJoin()
        val media = mutableListOf<String>()
        val pressed = repo.prepareVideo(this, target, null, hint) { info, _ -> media += info.videoUrl }
        release.complete(Unit)
        val prepared = pressed.await()
        assertEquals(detail, prepared.detail.getOrThrow())
        assertEquals(1, details)
        assertEquals("video-1", checkNotNull(prepared.opening).request.await().getOrThrow().videoUrl)
        assertEquals(listOf("video-1"), media)
        assertEquals(1, calls)
    }

    @Test
    fun hoverIsCancelledWhenLeavingOrChangingTheSelection() = runBlocking {
        for (change in listOf("exit", "account", "quality", "route", "page", "video")) {
            val started = CompletableDeferred<Unit>()
            val detailStarted = CompletableDeferred<Unit>()
            val detailStopped = CompletableDeferred<Unit>()
            val cancelled = CompletableDeferred<Unit>()
            val repo = object : BiliRepository by unsupported {
                override val settings = MutableStateFlow(AppSettings(defaultQn = 80, cdnMode = CdnMode.Auto))
                override val session = MutableStateFlow(Session())
                override suspend fun video(bvid: String, refresh: Boolean): Result<VideoDetail> {
                    detailStarted.complete(Unit)
                    try {
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        detailStopped.complete(Unit)
                    }
                }
                override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                    started.complete(Unit)
                    try {
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        cancelled.complete(Unit)
                    }
                }
            }
            val hints = OpeningHints(repo, this)
            val hover = launch(start = CoroutineStart.UNDISPATCHED) { hints.anticipate(VideoItem("BV1", cid = 1)) }
            kotlinx.coroutines.withTimeout(5000) {
                started.await()
                detailStarted.await()
            }
            when (change) {
                "exit" -> hover.cancelAndJoin()
                "account" -> repo.session.value = Session(sessData = "test", dedeUserId = "9")
                "quality" -> repo.settings.value = repo.settings.value.copy(defaultQn = 64)
                "route" -> repo.settings.value = repo.settings.value.copy(cdnMode = CdnMode.Server)
            }
            val requested = if (change == "video") target.copy(cid = 2) else target
            assertNull(hints.take(requested, if (change == "page") 2 else null))
            hover.cancelAndJoin()
            kotlinx.coroutines.withTimeout(2000) {
                cancelled.await()
                detailStopped.await()
            }
        }
    }

    @Test
    fun startsOneRequestWhileResolvingKnownPartsAndRejectsStaleSelections() = runBlocking {
        val calls = mutableListOf<String>()
        val release = CompletableDeferred<Unit>()
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80))
            override val session = MutableStateFlow(Session())
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                val source = "$cid-$qn-${session.value.accountKey}"
                calls += source
                release.await()
                return Result.success(stream(cid, qn).copy(videoUrl = source))
            }
        }
        val streams = PlaybackStreams(repo, this)
        assertNull(repo.prepareOpening(this, target, 2))
        assertNull(repo.prepareOpening(this, target.copy(episode = 5), null))
        assertNull(repo.prepareOpening(this, target.copy(cid = 0), null))
        val prefetched = mutableListOf<String>()
        val opening = repo.prepareOpening(this, target, null) { info, _ ->
            prefetched += info.videoUrl
            error("prefetch unavailable")
        }
        yield()
        assertEquals(listOf("1-80-null"), calls)
        val played = mutableListOf<String>()
        streams.play(target, 1, 80, false, { fail() }, opening) { played += it.videoUrl }
        yield()
        assertTrue(played.isEmpty())
        release.complete(Unit)
        opening!!.request.join()
        yield()
        assertEquals(listOf("1-80-null"), played)
        assertEquals(played, prefetched)
        assertEquals(1, calls.size)

        val wrongPart = repo.prepareOpening(this, target, null)
        yield()
        streams.play(target.copy(cid = 2), 1, 80, false, { fail() }, wrongPart) { played += it.videoUrl }
        yield()
        val wrongQuality = repo.prepareOpening(this, target, null)
        yield()
        streams.play(target, 1, 64, false, { fail() }, wrongQuality) { played += it.videoUrl }
        yield()
        val guest = repo.prepareOpening(this, target, null)
        yield()
        repo.session.value = Session(sessData = "test", dedeUserId = "7")
        streams.play(target, 1, 80, false, { fail() }, guest) { played += it.videoUrl }
        yield()
        assertEquals(listOf("1-80-null", "2-80-null", "1-64-null", "1-80-7"), played)
    }

    @Test
    fun knownPartStartsWithTheStreamAndAcceptsOnlyItsOwnLateMetadata() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val seed = VideoItem("BV1", aid = 8, cid = 1, title = "selected", durationSec = 200)
        val detail = seed.openingDetail(200000).copy(
            title = "full", cid = 2,
            pages = listOf(VideoPage(2, 1, "other", 195), VideoPage(1, 2, "selected", 5)),
        )
        var calls = 0
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80))
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean): Result<VideoDetail> {
                release.await()
                return Result.success(detail)
            }
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls++
                return Result.success(stream(cid, qn))
            }
        }
        val pending = repo.prepareVideo(this, target, null) { _, _ -> }
        val first = kotlinx.coroutines.withTimeout(2000) { pending.forPlayback(seed, repo) }
        val early = first.detail.getOrThrow()
        assertEquals(5, early.durationSec)
        assertEquals(1, early.cid)
        assertFalse(early.hasFullStats)
        val streams = PlaybackStreams(repo, this)
        var started = false
        streams.play(target, seed.aid, 80, false, { fail() }, first.opening) { started = true }
        assertTrue(started)
        release.complete(Unit)
        val late = checkNotNull(first.remaining).await().detail.getOrThrow()
        val matched = checkNotNull(late.forPlayingPart(early))
        assertEquals(1, matched.cid)
        assertEquals("full", matched.title)
        assertEquals(2, matched.pages.size)
        val updated = matched.keepPlaybackUpdates(early, early.copy(likeCount = 1, desc = "more", coined = true))
        assertEquals(1, updated.likeCount)
        assertEquals("more", updated.desc)
        assertTrue(updated.coined)
        assertNull(late.forPlayingPart(early.copy(cid = 3)))
        assertNull(late.forPlayingPart(early.copy(bvid = "BV2")))
        assertNull(late.forPlayingPart(early.copy(aid = 10)))
        assertEquals(1, calls)
    }

    @Test
    fun failedLateDetailsCanStillRecoverTheSelectedPart() = runBlocking {
        val early = VideoItem("BV1", aid = 8, cid = 2, title = "clip").openingDetail(5000)
        val failure = Result.failure<VideoDetail>(IllegalStateException())
        var parts = listOf(VideoPage(1, 1, "other", 10), VideoPage(2, 2, "selected", 5))
        val resolver = PlaybackResolver({ fail() }, { Result.success(parts) })
        val recovered = checkNotNull(resolver.completeOpening(early, failure))
        assertEquals(2, recovered.cid)
        assertEquals(parts, recovered.pages)
        parts = parts.take(1)
        assertNull(resolver.completeOpening(early, failure))
    }

    @Test
    fun failedOrMismatchedOpeningsWaitForTheResolvedPart() = runBlocking {
        val seed = VideoItem("BV1", aid = 8, cid = 1, title = "selected")
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80))
            override val session = MutableStateFlow(Session())
        }
        val detail = seed.openingDetail(5000)
        for (reason in listOf("failure", "account", "part", "quality", "no duration", "no aid")) {
            val result = when (reason) {
                "failure" -> Result.failure(IllegalStateException())
                "no duration" -> Result.success(stream(1, 80).copy(durationMs = 0))
                else -> Result.success(stream(1, 80))
            }
            val opening = OpeningStream(
                if (reason == "part") target.copy(cid = 2) else target,
                if (reason == "quality") 64 else 80,
                if (reason == "account") "other" else null,
                CompletableDeferred(result),
            )
            val full = CompletableDeferred<PreparedVideo>()
            val pending = VideoPreparation(full, opening)
            val selection = async(start = CoroutineStart.UNDISPATCHED) {
                pending.forPlayback(if (reason == "no aid") seed.copy(aid = 0) else seed, repo)
            }
            assertFalse(selection.isCompleted, reason)
            full.complete(PreparedVideo(Result.success(detail), opening))
            assertNull(selection.await().remaining)
        }
    }

    @Test
    fun unknownAndExplicitPartsOpenAsSoonAsOneDetailRequestResolves() = runBlocking {
        val calls = mutableListOf<Long>()
        val pages = listOf(VideoPage(1, 1, "first", 30), VideoPage(2, 2, "second", 45))
        val seed = VideoItem("BV1", cid = 0)
        val detail = PlaybackResolver({ Result.failure(Exception()) }, { Result.success(pages) })
            .resolve(seed).getOrThrow().detail
        var reads = 0
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(defaultQn = 80))
            override val session = MutableStateFlow(Session())
            override suspend fun video(bvid: String, refresh: Boolean): Result<VideoDetail> {
                reads++
                return Result.success(detail)
            }
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                calls += cid
                return Result.success(stream(cid, qn))
            }
        }
        val resolver = PlaybackResolver({ error("second detail request") }, { error("unexpected pages request") })
        for (page in listOf(null, 2)) {
            val candidate = if (page == null) target.copy(cid = 0) else target
            val first = repo.prepareVideo(this, candidate, page) { _, _ -> }.await()
            val selected = resolver.resolve(seed.copy(cid = candidate.cid), page, preparedDetail = first.detail).getOrThrow()
            val opening = checkNotNull(first.opening)
            opening.request.join()
            assertEquals(selected.detail.cid, opening.target.cid)
        }
        assertEquals(listOf(1L, 2L), calls)
        assertEquals(2, reads)
    }

    @Test
    fun singleNodeRefreshKeepsTheSelectedQualityAndNeverRewritesSignatures() = runBlocking {
        val first = stream(1, 80).copy(
            videoUrl = "https://first.mcdn.bilivideo.cn/v?os=mcdn",
            audioUrl = "https://first.mcdn.bilivideo.cn/a?os=mcdn",
            audioQn = 30232, videoCodecs = "hvc1", audioCodecs = "mp4a", retrySlowConnection = true,
        )
        val second = first.copy(
            videoUrl = "https://second.mcdn.bilivideo.cn/other-v?os=mcdn",
            audioUrl = "https://second.mcdn.bilivideo.cn/other-a?os=mcdn",
        )
        val both = mapOf(first.videoUrl to second.videoUrl, checkNotNull(first.audioUrl) to checkNotNull(second.audioUrl))
        assertEquals(both, first.refreshedRoutes(second))
        assertEquals(emptyMap(), first.refreshedRoutes(first))
        assertEquals(emptyMap(), first.refreshedRoutes(second.copy(actualQn = 64)))
        assertEquals(emptyMap(), first.refreshedRoutes(second.copy(videoCodecs = "avc1")))
        assertEquals(emptyMap(), first.refreshedRoutes(second.copy(durationMs = 2000)))
        assertEquals(emptyMap(), first.refreshedRoutes(second.copy(videoUrl = "https://invalid.example/test", audioQn = 30216)))
        assertEquals(both, first.refreshedRoutes(second.copy(audioQn = 30280, audioQualities = listOf(
            AudioQuality(30232, "audio", checkNotNull(second.audioUrl), codecs = "mp4a"),
        ))))
        val repo = object : BiliRepository by unsupported {
            override val settings = MutableStateFlow(AppSettings(cdnMode = CdnMode.Auto))
            override val session = MutableStateFlow(Session())
            override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean): Result<PlayInfo> {
                assertEquals(target.bvid, bvid)
                assertEquals(target.cid, cid)
                assertEquals(80, qn)
                assertTrue(forceDash)
                session.value = Session(sessData = "test", dedeUserId = "7")
                return Result.success(second)
            }
        }
        assertNull(repo.openingRefresh(target.copy(episode = 1), first))
        assertNull(repo.openingRefresh(target, first.copy(retrySlowConnection = false)))
        assertEquals(emptyMap(), checkNotNull(repo.openingRefresh(target, first)).invoke())
    }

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
