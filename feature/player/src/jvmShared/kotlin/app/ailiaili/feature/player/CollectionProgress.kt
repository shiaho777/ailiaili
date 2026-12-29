package app.ailiaili.feature.player

import app.ailiaili.core.data.PlaybackMark
import app.ailiaili.core.model.Episode
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.playbackReachedEnd
import app.ailiaili.core.model.playbackResumePosition

internal fun List<Episode>.collectionIndex(bvid: String?, cid: Long): Int {
    if (bvid.isNullOrBlank()) return -1
    var match = -1
    var unique = true
    forEachIndexed { index, episode ->
        if (episode.bvid != bvid) return@forEachIndexed
        if (cid > 0 && episode.cid == cid) return index
        if (match >= 0) unique = false
        match = index
    }
    return if (unique) match else -1
}

internal data class CollectionSuggestion(val index: Int, val label: String)

internal class CollectionProgress(
    episodes: List<Episode>,
    current: Int,
    mark: (Episode) -> PlaybackMark?,
) {
    private val positions = buildMap {
        episodes.forEachIndexed { index, episode ->
            if (episode.cid > 0 && episode.bvid.isNotBlank()) {
                mark(episode)?.takeIf { it.positionMs >= 5_000 }?.let { put(index, it) }
            }
        }
    }

    val suggestion = run {
        val last = positions.maxByOrNull { it.value.updatedAt } ?: return@run null
        val index = if (last.value.finished()) {
            (last.key + 1 until episodes.size).firstOrNull { positions[it]?.finished() != true } ?: return@run null
        } else last.key
        val episode = episodes[index]
        if (index == current || episode.cid <= 0 || episode.bvid.isBlank()) return@run null
        val number = episode.index.takeIf { it > 0 } ?: (index + 1)
        val position = positions[index]
        val label = when {
            position == null -> "接着看第 $number 集"
            playbackResumePosition(position.positionMs, position.durationMs) > 0 ->
                "继续第 $number 集 · " + formatClock(position.positionMs)
            else -> return@run null
        }
        CollectionSuggestion(index, label)
    }

    fun label(index: Int): String? = positions[index]?.let {
        if (it.finished()) "已看完" else "上次看到 " + formatClock(it.positionMs)
    }

    private fun PlaybackMark.finished() = playbackReachedEnd(positionMs, durationMs)
}
