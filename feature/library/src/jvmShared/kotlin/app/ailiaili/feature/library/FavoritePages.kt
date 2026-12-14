package app.ailiaili.feature.library

import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val FAVORITE_BATCH = 20

internal fun favoritePageSize(columns: Int): Int =
    ((FAVORITE_BATCH + columns - 1) / columns) * columns

internal data class FavoritePage(
    val number: Int,
    val items: List<VideoItem>,
    val totalPages: Int,
    val hasMore: Boolean,
    val filtered: Boolean,
    val incomplete: Boolean = false,
    val error: String? = null,
)

internal class FavoritePages(val keyword: String) {
    private val batches = sortedMapOf<Int, List<VideoItem>>()
    private var total: Long? = null

    suspend fun read(
        target: Int,
        size: Int,
        allows: (VideoItem) -> Boolean,
        fetch: suspend (Int) -> Result<ItemPage<VideoItem>>,
    ): FavoritePage {
        var fetched = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val seen = hashSetOf<String>()
            var hidden = 0
            val visible = batches.mapValues { (_, items) ->
                items.filter { item ->
                    if (!allows(item)) {
                        hidden++
                        false
                    } else seen.add(item.stableKey)
                }
            }
            val rawTotal = total
            val count = rawTotal?.let { raw ->
                val discarded = visible.entries.sumOf { (index, items) ->
                    (raw - (index - 1L) * FAVORITE_BATCH).coerceIn(0L, FAVORITE_BATCH.toLong()) - items.size
                }
                (raw - discarded).coerceAtLeast(0)
            }
            val pageCount = count?.let { ((it + size - 1) / size).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() } ?: 0
            val number = if (count == null) target else target.coerceAtMost(pageCount.coerceAtLeast(1))
            var skip = (number - 1L) * size
            val result = ArrayList<VideoItem>(size)
            val first = minOf(batches.keys.firstOrNull() ?: Int.MAX_VALUE, (skip / FAVORITE_BATCH + 1).toInt())
            var index = first
            skip -= (first - 1L) * FAVORITE_BATCH
            var missing: Int? = null
            while (result.size < size && (rawTotal == null || (index - 1L) * FAVORITE_BATCH < rawTotal)) {
                val batch = visible[index]
                val length = batch?.size ?: FAVORITE_BATCH
                if (skip >= length) {
                    skip -= length
                } else if (batch == null) {
                    missing = index
                    break
                } else {
                    val from = skip.toInt()
                    result.addAll(batch.subList(from, minOf(length, from + size - result.size)))
                    skip = 0
                }
                index++
            }
            val page = FavoritePage(number, result, if (keyword.isBlank()) pageCount else 0,
                hasMore = count == null || number < pageCount, filtered = hidden > 0)
            if (missing == null) return page
            if (fetched >= 4) return page.copy(incomplete = true)
            fetched++
            val response = fetch(missing).getOrElse {
                if (result.isEmpty()) throw it
                return page.copy(incomplete = true, error = it.message ?: "补充视频失败")
            }
            currentCoroutineContext().ensureActive()
            val start = (missing - 1L) * FAVORITE_BATCH
            val repeated = response.items.isNotEmpty() &&
                batches[missing - 1]?.map { it.stableKey } == response.items.map { it.stableKey }
            val reported = response.total.takeIf { keyword.isBlank() && it > 0 }
            val end = when {
                repeated -> start
                reported != null -> reported
                !response.hasMore || response.items.isEmpty() -> start + response.items.size
                else -> null
            }
            if (end != null) {
                total = end
                batches.keys.removeAll { (it - 1L) * FAVORITE_BATCH >= end }
            }
            batches[missing] = if (repeated) emptyList() else response.items
        }
    }
}
