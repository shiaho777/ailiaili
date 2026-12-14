package app.ailiaili.feature.library

import app.ailiaili.core.data.PlaybackMark
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.playbackReachedEnd
import app.ailiaili.core.model.playbackResumePosition
import kotlin.math.roundToLong

internal enum class OfflineFilter(val label: String) {
    All("全部"), Watching("继续看"), Finished("已看完")
}

internal enum class OfflineOrder(val label: String) {
    Newest("最近下载"), Largest("占用最大"), Shortest("剩余最短"), Oldest("最早下载"), Title("按标题")
}

internal data class OfflineVideo(val entry: CacheEntry, val mark: PlaybackMark?) {
    val duration = entry.durationMs.takeIf { it > 0 } ?: mark?.durationMs ?: 0
    val position = mark?.positionMs?.coerceAtLeast(0) ?: 0
    val finished = playbackReachedEnd(position, duration)
    val watching = !finished && (playbackResumePosition(position, duration) > 0 || duration <= 0 && position >= 5000)
    val remaining = if (duration > 0) (duration - position).coerceAtLeast(0) else null
    val fraction = if (duration > 0 && position > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else null

    fun matches(filter: OfflineFilter) = when (filter) {
        OfflineFilter.All -> true
        OfflineFilter.Watching -> watching
        OfflineFilter.Finished -> finished
    }
}

internal fun offlineResults(
    videos: List<OfflineVideo>, query: String, filter: OfflineFilter, order: OfflineOrder,
): List<OfflineVideo> {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val matches = videos.filter { item ->
        item.matches(filter) && words.all { word ->
            item.entry.title.contains(word, ignoreCase = true) || item.entry.bvid.contains(word, ignoreCase = true)
        }
    }
    return when (order) {
        OfflineOrder.Newest -> matches.sortedByDescending { it.entry.storedAtMs }
        OfflineOrder.Largest -> matches.sortedByDescending { it.entry.storedBytes }
        OfflineOrder.Shortest -> matches.sortedBy { if (it.finished) Long.MAX_VALUE else it.remaining ?: Long.MAX_VALUE }
        OfflineOrder.Oldest -> matches.sortedBy { it.entry.storedAtMs }
        OfflineOrder.Title -> matches.sortedBy { it.entry.title.lowercase() }
    }
}

internal fun List<CacheEntry>.totalBytes() = sumOf { it.storedBytes.coerceAtLeast(0) }

internal fun formatBytes(bytes: Long): String {
    val (unit, divisor) = when {
        bytes >= (1L shl 30) -> "GB" to (1L shl 30)
        bytes >= (1L shl 20) -> "MB" to (1L shl 20)
        bytes >= (1L shl 10) -> "KB" to (1L shl 10)
        else -> return "${bytes.coerceAtLeast(0)} B"
    }
    val tenths = (bytes.toDouble() / divisor * 10).roundToLong()
    return if (tenths % 10 == 0L) "${tenths / 10} $unit" else "${tenths / 10}.${tenths % 10} $unit"
}
