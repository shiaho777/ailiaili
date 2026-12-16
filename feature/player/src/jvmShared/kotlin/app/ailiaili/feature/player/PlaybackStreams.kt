package app.ailiaili.feature.player

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.Quality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal data class StreamTarget(val bvid: String, val cid: Long, val episode: Long)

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

    private fun select(onFailure: (Exception) -> Unit, action: suspend () -> Unit) {
        selection?.cancel()
        switching = true
        val next = scope.launch(start = CoroutineStart.LAZY) {
            try {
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
        selection = next
        next.start()
    }

    fun play(
        target: StreamTarget,
        aid: Long,
        quality: Int,
        forceDash: Boolean,
        onFailure: (Exception) -> Unit,
        start: suspend (PlayInfo) -> Unit,
    ) {
        if (media != target) {
            reset()
            media = target
        }
        select(onFailure) {
            val episode = if (target.episode > 0) repo.pgcPlay(target.episode, aid, target.cid, quality) else null
            currentCoroutineContext().ensureActive()
            val stream = episode?.getOrNull()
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
