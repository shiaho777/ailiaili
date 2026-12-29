package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.playbackDispatcher
import app.ailiaili.core.model.shouldPreferDurl
import app.ailiaili.core.network.CdnPicker
import app.ailiaili.core.player.OpeningRedraw
import app.ailiaili.core.player.OpeningRefresh
import app.ailiaili.core.player.PlayerEngine
import app.ailiaili.core.player.rememberPlaybackRedraw
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class PreparedVideo(
    val detail: Result<VideoDetail>,
    val opening: OpeningStream?,
    val remaining: Deferred<PreparedVideo>? = null,
)

internal class VideoPreparation(
    private val full: Deferred<PreparedVideo>,
    private val opening: OpeningStream?,
) {
    suspend fun await(): PreparedVideo = full.await()

    suspend fun forPlayback(seed: VideoItem, repo: BiliRepository): PreparedVideo {
        val stream = opening ?: return full.await()
        if (full.isCompleted || seed.aid <= 0 || seed.title.isBlank() ||
            stream.target != StreamTarget(seed.bvid, seed.cid, 0)
        ) return full.await()
        val info = select {
            full.onAwait { null }
            stream.request.onAwait { it.getOrNull() }
        }
        if (info == null || info.videoUrl.isBlank() || info.durationMs <= 0 || full.isCompleted ||
            stream.account != repo.session.value.accountKey || stream.quality != repo.settings.value.defaultQn
        ) return full.await()
        val preview = seed.openingDetail(info.durationMs)
        return PreparedVideo(Result.success(preview), stream, full)
    }
}

internal class OpeningHint(
    val stream: OpeningStream,
    val detail: Deferred<Result<VideoDetail>>,
    val settings: AppSettings,
) {
    fun cancel() {
        stream.request.cancel()
        detail.cancel()
    }
}

internal fun AppSettings.sameOpeningAs(latest: AppSettings): Boolean =
    cdnMode == latest.cdnMode && cdnManualId == latest.cdnManualId && defaultQn == latest.defaultQn &&
        blockPcdn == latest.blockPcdn && noLogin1080 == latest.noLogin1080 &&
        desktopHardwareDecoding == latest.desktopHardwareDecoding && desktopHighQualityAudio == latest.desktopHighQualityAudio &&
        httpProxy == latest.httpProxy && customUserAgent == latest.customUserAgent

internal suspend fun BiliRepository.openingDetail(bvid: String): Result<VideoDetail> = try {
    video(bvid)
} catch (failure: Exception) {
    currentCoroutineContext().ensureActive()
    Result.failure(failure)
}

internal fun BiliRepository.prepareVideo(
    owner: CoroutineScope,
    target: StreamTarget,
    page: Int?,
    hint: OpeningHint? = null,
    prefetch: suspend (PlayInfo, OpeningRefresh?) -> Unit,
): VideoPreparation {
    val account = session.value.accountKey
    val immediate = prepareOpening(owner, target, page, hint?.stream, prefetch)
    val full = owner.async {
        val detail = if (hint == null) openingDetail(target.bvid) else try {
            hint.detail.await().takeIf { it.isSuccess } ?: openingDetail(target.bvid)
        } finally {
            hint.detail.cancel()
        }
        ensureActive()
        val loaded = detail.getOrNull()
        val opening = if (immediate == null && target.episode <= 0 && loaded != null && account == session.value.accountKey) {
            val selected = loaded.pages.filter { it.cid > 0 }.openingPage(page, target.cid, loaded.cid)
            val cid = selected?.cid ?: target.cid.takeIf { it > 0 } ?: loaded.cid
            prepareOpening(owner, target.copy(cid = cid), null, prefetch = prefetch)
        } else immediate
        PreparedVideo(detail, opening)
    }
    return VideoPreparation(full, immediate)
}

internal class OpeningHints(
    private val repo: BiliRepository,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::nanoTime,
) {
    private class Entry(val hint: OpeningHint, val started: Long) {
        var ready = false
    }

    private var current: OpeningHint? = null
    private var lastStart: Long? = null
    private val visible = linkedMapOf<StreamTarget, Entry>()
    private var batch: Job? = null
    private var nextStart: Long? = null

    private fun AppSettings.canPrepareOpening() = cdnMode != CdnMode.Manual && !shouldPreferDurl(defaultQn)

    private fun candidate(item: VideoItem): StreamTarget? {
        if (item.isLive || item.cid <= 0 || item.bvid.isBlank() || !repo.settings.value.canPrepareOpening()) return null
        return StreamTarget(item.bvid, item.cid, 0)
    }

    private fun begin(target: StreamTarget): OpeningHint? {
        val settings = repo.settings.value
        val opening = repo.prepareOpening(scope + playbackDispatcher, target, null) ?: return null
        return OpeningHint(opening, scope.async(playbackDispatcher) { repo.openingDetail(target.bvid) }, settings)
    }

    private fun OpeningHint.matches(target: StreamTarget): Boolean {
        val latest = repo.settings.value
        return stream.target == target && stream.account == repo.session.value.accountKey && !stream.request.isCancelled &&
            settings.sameOpeningAs(latest)
    }

    private fun CoroutineScope.warmConnections(info: PlayInfo, settings: AppSettings) {
        val urls = when (settings.cdnMode) {
            CdnMode.Server -> listOfNotNull(info.videoUrl, info.audioUrl)
            CdnMode.Auto -> listOfNotNull(info.videoUrl, info.audioUrl, info.videoStandby, info.audioStandby)
            CdnMode.Manual -> return
        }
        for (url in urls.distinct()) {
            launch(playbackDispatcher) { runCatching { CdnPicker.warmConnection(url) } }
        }
    }

    private fun prune(stop: Boolean = false) {
        val time = now()
        visible.entries.removeAll { (target, entry) ->
            val discard = (stop && !entry.ready) || time - entry.started >= 30_000_000_000L || !entry.hint.matches(target)
            if (discard) entry.hint.cancel()
            discard
        }
    }

    suspend fun stage(items: List<VideoItem>) = coroutineScope {
        val targets = items.mapNotNull(::candidate).distinct().take(6)
        if (targets.isEmpty() || batch != null) return@coroutineScope
        val job = checkNotNull(coroutineContext[Job])
        batch = job
        try {
            prune()
            val slots = Semaphore(2)
            withTimeoutOrNull(15_000) {
                for (target in targets) {
                    if (target in visible || current?.matches(target) == true) continue
                    slots.acquire()
                    val spacing = 500_000_000L
                    nextStart?.let { delay((it - now() + 999_999) / 1_000_000) }
                    ensureActive()
                    if (current?.matches(target) == true || !repo.settings.value.canPrepareOpening()) {
                        slots.release()
                        continue
                    }
                    val hint = begin(target) ?: break
                    val time = now()
                    nextStart = maxOf(time, (nextStart ?: time - spacing) + spacing)
                    if (visible.size >= 6) {
                        val oldest = visible.keys.first { it !in targets }
                        visible.remove(oldest)?.hint?.cancel()
                    }
                    val entry = Entry(hint, time)
                    visible[target] = entry
                    launch {
                        try {
                            val info = hint.stream.request.await().getOrNull()
                            if (info == null || !hint.matches(target)) {
                                if (visible.remove(target, entry)) hint.cancel()
                            } else if (visible[target] === entry) {
                                warmConnections(info, hint.settings)
                                entry.ready = hint.detail.await().isSuccess
                            }
                        } finally {
                            slots.release()
                        }
                    }
                }
                awaitCancellation()
            }
        } finally {
            if (batch === job) clearBatch()
        }
        Unit
    }

    private fun clearBatch() {
        batch = null
        prune(stop = true)
    }

    suspend fun anticipate(item: VideoItem) {
        val target = candidate(item) ?: return
        prune()
        if (target in visible) return
        val now = System.nanoTime()
        if (lastStart?.let { now - it < 700_000_000L } == true) return
        val hint = begin(target) ?: return
        lastStart = now
        current?.cancel()
        current = hint
        try {
            withTimeoutOrNull(4_000) {
                val info = hint.stream.request.await().getOrNull() ?: return@withTimeoutOrNull
                if (current === hint && hint.matches(target)) {
                    warmConnections(info, hint.settings)
                    awaitCancellation()
                }
            }
        } finally {
            if (current === hint) {
                current = null
                hint.cancel()
            }
        }
    }

    fun take(target: StreamTarget, page: Int?): OpeningHint? {
        val hovered = current
        current = null
        prune()
        val hint = hovered?.takeIf { it.matches(target) } ?: visible.remove(target)?.hint
        if (hovered !== hint) hovered?.cancel()
        batch?.cancel()
        clearBatch()
        if (page == null && hint?.matches(target) == true) return hint
        hint?.cancel()
        return null
    }
}

@Composable
fun rememberPlaybackLaunch(repo: BiliRepository, scope: CoroutineScope, account: String?): PlaybackLaunch {
    val redraw = rememberPlaybackRedraw()
    return remember(repo, scope, account, redraw) { PlaybackLaunch(repo, scope, redraw) }
}

class PlaybackLaunch(
    private val repo: BiliRepository,
    private val scope: CoroutineScope,
    private val redraw: OpeningRedraw? = null,
) {
    internal class Pending(
        val target: StreamTarget,
        val page: Int?,
        val account: String?,
        val engine: PlayerEngine,
        private val owner: Job,
        private var preparation: Deferred<Result<Unit>>?,
        private var video: VideoPreparation?,
    ) {
        val confirmed = CompletableDeferred<Unit>()
        val claimed = CompletableDeferred<Unit>()
        fun matches(target: StreamTarget, page: Int?, account: String?) =
            this.target == target && this.page == page && this.account == account
        fun takePreparation() = preparation.also { preparation = null }
        fun takeVideo() = video.also { video = null }
        fun cancel() = owner.cancel()
    }

    private var pending: Pending? = null
    private val hints = OpeningHints(repo, scope)

    suspend fun anticipate(item: VideoItem) {
        if (pending == null) hints.anticipate(item)
    }

    suspend fun stage(items: List<VideoItem>) {
        if (pending == null) hints.stage(items)
    }

    fun press(item: VideoItem) {
        if (item.isLive || item.bvid.isBlank() || pending != null) return
        prepare(StreamTarget(item.bvid, item.cid, 0), null, confirmed = false)
    }

    fun start(bvid: String, cid: Long, episode: Long, page: Int?) {
        val target = StreamTarget(bvid, cid, episode)
        val request = pending
        if (request != null && request.matches(target, page, repo.session.value.accountKey) && request.confirmed.complete(Unit)) return
        request?.cancel()
        pending = null
        if (bvid.isNotBlank()) prepare(target, page, confirmed = true)
    }

    private fun prepare(target: StreamTarget, page: Int?, confirmed: Boolean) {
        val settings = repo.settings.value
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val hint = hints.take(target, page)
            val engine = PlayerEngine()
            engine.configureCompatibility(settings.desktopHardwareDecoding, settings.desktopHighQualityAudio)
            val owner = checkNotNull(coroutineContext[Job])
            val request = Pending(
                target, page, repo.session.value.accountKey, engine, owner,
                async(playbackDispatcher) {
                    CdnPicker.cancelProbe()
                    runCatching {
                        engine.volume = playerVolumePercent(settings.playerVolume) / 100f
                        engine.prepareVod()
                    }
                },
                repo.prepareVideo(this + playbackDispatcher, target, page, hint, engine::prefetch),
            )
            pending = request
            try {
                if (confirmed) request.confirmed.complete(Unit)
                else withTimeoutOrNull(550) { request.confirmed.await() } ?: return@launch
                if (redraw != null) launch(start = CoroutineStart.UNDISPATCHED) {
                    redraw.ifDelayed { pending === request && !request.claimed.isCompleted }
                }
                withTimeoutOrNull(5000) { request.claimed.await() }
            } finally {
                if (pending === request) pending = null
                if (!request.claimed.isCompleted) {
                    hint?.cancel()
                    owner.cancel()
                    withContext(NonCancellable + ioDispatcher) { engine.release() }
                }
            }
        }
    }

    internal fun take(target: StreamTarget, page: Int?): Pending? {
        val request = pending ?: return null
        if (!request.confirmed.isCompleted || !request.matches(target, page, repo.session.value.accountKey)) return null
        pending = null
        request.claimed.complete(Unit)
        return request
    }
}
