package app.ailiaili.feature.player

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.Episode
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.QueueItem
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoPage
import app.ailiaili.core.model.playbackDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.plus

internal sealed interface NextPlayback {
    val title: String

    data class Part(val part: VideoPage) : NextPlayback {
        override val title get() = part.part.ifBlank { "P${part.page}" }
    }

    data class Queue(val index: Int, val item: QueueItem) : NextPlayback {
        override val title get() = item.title.ifBlank { item.bvid }
    }

    data class Collection(val episode: Episode) : NextPlayback {
        override val title get() = episode.title.ifBlank { episode.bvid }
    }

    data class Related(val index: Int, val video: VideoItem) : NextPlayback {
        override val title get() = video.title.ifBlank { video.bvid }
    }
}

internal class CountdownOpening(
    private val repo: BiliRepository,
    private val next: NextPlayback,
    private val current: VideoDetail,
) {
    private val account = repo.session.value.accountKey
    private val settings = repo.settings.value
    private var hint: OpeningHint? = null

    fun eligible(unmetered: Boolean, owner: String?, latest: AppSettings): Boolean =
        unmetered && owner == account && latest.autoPlayNext && settings.sameOpeningAs(latest)

    fun begin(scope: CoroutineScope, unmetered: Boolean) {
        if (hint != null || !eligible(unmetered, repo.session.value.accountKey, repo.settings.value)) return
        val target = when (next) {
            is NextPlayback.Part -> StreamTarget(current.bvid, next.part.cid, 0)
            is NextPlayback.Queue -> StreamTarget(next.item.bvid, next.item.cid, next.item.epId)
            else -> return
        }
        val stream = repo.prepareOpening(scope + playbackDispatcher, target, null) ?: return
        val detail = if (next is NextPlayback.Part) CompletableDeferred(Result.success(current))
            else scope.async(playbackDispatcher) { repo.openingDetail(target.bvid) }
        hint = OpeningHint(stream, detail, settings)
    }

    fun take(unmetered: Boolean): OpeningHint? {
        val ready = hint ?: return null
        hint = null
        if (!eligible(unmetered, repo.session.value.accountKey, repo.settings.value) ||
            ready.stream.request.isCancelled || ready.detail.isCancelled
        ) {
            ready.cancel()
            return null
        }
        return ready
    }

    fun cancel() {
        hint?.cancel()
        hint = null
    }
}
