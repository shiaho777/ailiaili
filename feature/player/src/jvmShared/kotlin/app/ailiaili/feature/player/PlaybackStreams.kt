package app.ailiaili.feature.player

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.Quality
import app.ailiaili.core.network.CdnPicker
import app.ailiaili.core.player.OpeningRefresh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal data class StreamTarget(val bvid: String, val cid: Long, val episode: Long)

internal class OpeningStream(
    val target: StreamTarget,
    val quality: Int,
    val account: String?,
    val request: Deferred<Result<PlayInfo>>,
)

internal fun PlayInfo.refreshedRoutes(next: PlayInfo): Map<String, String> {
    val audio = audioUrl ?: return emptyMap()
    if (durationMs != next.durationMs || actualQn != next.actualQn || width != next.width || height != next.height ||
        videoCodecs != next.videoCodecs || next.audioUrl == null
    ) return emptyMap()
    return buildMap {
        fun route(before: String, after: String?) {
            if (after != null && CdnPicker.canRefreshRoute(before, after)) put(before, after)
        }
        if (videoStandby == null) route(videoUrl, next.videoUrl)
        if (audioStandby == null && audioQn > 0) {
            val candidate = next.audioQualities.firstOrNull { it.id == audioQn && it.codecs == audioCodecs }
            if (candidate != null) route(audio, candidate.url)
            else if (next.audioQn == audioQn && next.audioCodecs == audioCodecs) route(audio, next.audioUrl)
        }
    }
}

internal fun BiliRepository.openingRefresh(target: StreamTarget, stream: PlayInfo): OpeningRefresh? {
    if (!stream.retrySlowConnection || target.episode > 0 || stream.audioUrl == null ||
        (stream.videoStandby != null && stream.audioStandby != null)
    ) return null
    val account = session.value.accountKey
    val original = settings.value
    fun current(): Boolean {
        val latest = settings.value
        return session.value.accountKey == account && latest.cdnMode == CdnMode.Auto &&
            latest.blockPcdn == original.blockPcdn && latest.defaultQn == original.defaultQn
    }
    return refresh@{
        if (!current()) return@refresh emptyMap()
        val next = playAt(target.bvid, target.cid, stream.actualQn, forceDash = true).getOrNull()
        if (next != null && current()) stream.refreshedRoutes(next) else emptyMap()
    }
}

internal fun BiliRepository.prepareOpening(
    owner: CoroutineScope,
    target: StreamTarget,
    startPage: Int?,
    hint: OpeningStream? = null,
    prefetch: suspend (PlayInfo, OpeningRefresh?) -> Unit = { _, _ -> },
): OpeningStream? {
    if (target.bvid.isBlank() || target.cid <= 0 || target.episode > 0 || startPage != null) return null
    val quality = settings.value.defaultQn
    val account = session.value.accountKey
    return OpeningStream(target, quality, account, owner.async {
        try {
            val result = if (hint != null && hint.target == target && hint.quality == quality && hint.account == account) {
                try {
                    val suggested = hint.request.await()
                    ensureActive()
                    if (suggested.isFailure && account == session.value.accountKey && quality == settings.value.defaultQn) {
                        playAt(target.bvid, target.cid, quality, forceDash = false)
                    } else suggested.map { CdnPicker.reselectOpening(it, settings.value) }
                } finally {
                    hint.request.cancel()
                }
            } else playAt(target.bvid, target.cid, quality, forceDash = false)
            ensureActive()
            if (account == session.value.accountKey && quality == settings.value.defaultQn) {
                result.getOrNull()?.let { stream ->
                    runCatching { prefetch(stream, openingRefresh(target, stream)) }
                    ensureActive()
                }
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    })
}

internal class PlaybackStreams(private val repo: BiliRepository, private val scope: CoroutineScope) {
    private val video = mutableStateOf<PlayInfo?>(null)
    private val room = mutableStateOf<LivePlayInfo?>(null)
    val info: State<PlayInfo?> get() = video
    val liveInfo: State<LivePlayInfo?> get() = room
    private var selection: Job? = null
    private var catalog: Job? = null
    private var media: StreamTarget? = null
    private var qualities = emptyList<Quality>()
    private var catalogLoaded = false
    var switching by mutableStateOf(false)
        private set

    fun reset() {
        selection?.cancel()
        selection = null
        switching = false
        catalog?.cancel()
        catalog = null
        catalogLoaded = false
        qualities = emptyList()
        media = null
        video.value = null
        room.value = null
    }

    private fun select(onFailure: (Exception) -> Unit, immediate: Boolean = false, action: suspend () -> Unit) {
        selection?.cancel()
        switching = true
        val start = if (immediate) CoroutineStart.UNDISPATCHED else CoroutineStart.LAZY
        val next = scope.launch(start = start) {
            if (immediate) selection = coroutineContext[Job]
            try {
                ensureActive()
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                onFailure(e)
            } finally {
                if (selection === coroutineContext[Job]) {
                    selection = null
                    switching = false
                }
            }
        }
        if (!immediate) {
            selection = next
            next.start()
        }
    }

    private suspend fun openingResult(opening: OpeningStream?, target: StreamTarget, quality: Int, forceDash: Boolean): PlayInfo? {
        if (opening == null) return null
        try {
            if (forceDash || target != opening.target || quality != opening.quality ||
                opening.account != repo.session.value.accountKey
            ) return null
            val result = opening.request.await()
            currentCoroutineContext().ensureActive()
            if (opening.account != repo.session.value.accountKey) return null
            return result.getOrThrow()
        } finally {
            opening.request.cancel()
        }
    }

    fun play(
        target: StreamTarget,
        aid: Long,
        quality: Int,
        forceDash: Boolean,
        onFailure: (Exception) -> Unit,
        opening: OpeningStream? = null,
        start: suspend (PlayInfo) -> Unit,
    ) {
        if (media != target) {
            reset()
            media = target
        }
        select(onFailure, immediate = opening != null) {
            val episode = if (target.episode > 0) repo.pgcPlay(target.episode, aid, target.cid, quality) else null
            currentCoroutineContext().ensureActive()
            val stream = episode?.getOrNull()
                ?: openingResult(opening, target, quality, forceDash)
                ?: repo.playAt(target.bvid, target.cid, quality, forceDash).getOrThrow()
            currentCoroutineContext().ensureActive()
            start(stream)
            currentCoroutineContext().ensureActive()
            qualities = mergeQualityCatalog(qualities, stream.qualities)
            video.value = stream.copy(qualities = qualities)
            if (stream.audioUrl.isNullOrBlank() && target.episode <= 0 && !forceDash) {
                loadCatalog(target, quality)
            }
        }
    }

    private fun loadCatalog(target: StreamTarget, quality: Int) {
        if (catalogLoaded || catalog?.isActive == true) return
        catalog = scope.launch {
            val result = withTimeoutOrNull(3_000) {
                repo.playAt(target.bvid, target.cid, quality, forceDash = true).getOrNull()
            }
            ensureActive()
            if (result?.audioUrl.isNullOrBlank()) return@launch
            catalogLoaded = true
            qualities = mergeQualityCatalog(qualities, result.qualities)
            video.value = video.value?.copy(qualities = qualities)
        }
    }

    fun live(
        roomId: Long,
        quality: Int,
        onFailure: (Exception) -> Unit,
        start: suspend (LivePlayInfo) -> Unit,
    ) {
        select(onFailure) {
            val stream = repo.livePlay(roomId, quality).getOrThrow()
            currentCoroutineContext().ensureActive()
            start(stream)
            currentCoroutineContext().ensureActive()
            room.value = stream
        }
    }

    fun audio(source: PlayInfo, next: PlayInfo, onFailure: (Exception) -> Unit, start: suspend () -> Unit) {
        if (switching || video.value !== source) return
        select(onFailure) {
            start()
            currentCoroutineContext().ensureActive()
            video.value = next.copy(qualities = qualities)
        }
    }
}
