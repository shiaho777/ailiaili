package app.ailiaili.feature.library

import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.VideoItem
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class FavoritePagesTest {
    private fun batch(page: Int, total: Int): ItemPage<VideoItem> {
        val end = minOf(total, page * 20)
        val items = ((page - 1) * 20 + 1..end).map { VideoItem(bvid = "BV$it", aid = it.toLong()) }
        return ItemPage(items, end < total, total.toLong())
    }

    @Test
    fun everyFullPageEndsOnACompleteRowAndNoVideosAreLost() = runBlocking {
        for (columns in 1..7) {
            val pages = FavoritePages("")
            val calls = mutableListOf<Int>()
            val size = favoritePageSize(columns)
            val ids = mutableListOf<Long>()
            var number = 1
            do {
                val page = pages.read(number++, size, { it.aid != 10L }) {
                    calls += it
                    val data = batch(it, 91)
                    Result.success(if (it == 2) data.copy(items = data.items.drop(1)) else data)
                }
                ids.addAll(page.items.map { it.aid })
                if (page.hasMore) assertEquals(0, page.items.size % columns)
                if (columns == 3 && page.number == 1) {
                    assertEquals(21, page.items.size)
                    assertEquals(5, page.totalPages)
                    assertEquals(23L, page.items.last().aid)
                }
            } while (page.hasMore)
            assertEquals((1L..91L).filterNot { it == 10L || it == 21L }, ids)
            assertEquals((1..5).toList(), calls)
            val back = pages.read(1, size, { it.aid != 10L }) { error("unexpected fetch") }
            assertEquals(ids.take(size), back.items.map { it.aid })
        }
    }

    @Test
    fun jumpAndResizeOnlyFetchRelevantBatches() = runBlocking {
        val pages = FavoritePages("")
        val calls = mutableListOf<Int>()
        suspend fun read(page: Int, columns: Int) = pages.read(page, favoritePageSize(columns), { true }) {
            calls += it
            Result.success(batch(it, 9100))
        }
        assertEquals(21, read(1, 3).items.size)
        assertEquals(20, read(1, 4).items.size)
        assertEquals(21L, read(2, 4).items.first().aid)
        assertEquals(2080L, read(100, 3).items.first().aid)
        assertEquals(listOf(1, 2, 104, 105), calls)
    }

    @Test
    fun retryKeepsTheFirstBatchAndRequestsOnlyWhatFailed() = runBlocking {
        val pages = FavoritePages("")
        val calls = mutableListOf<Int>()
        suspend fun first() = pages.read(1, 21, { true }) {
            calls += it
            if (calls.size == 2) Result.failure(IllegalStateException("offline")) else Result.success(batch(it, 91))
        }
        val partial = first()
        assertEquals(20, partial.items.size)
        assertTrue(partial.incomplete)
        assertEquals("offline", partial.error)
        val complete = first()
        assertEquals(21, complete.items.size)
        assertFalse(complete.incomplete)
        assertEquals(listOf(1, 2, 2), calls)
    }

    @Test
    fun restrictiveFiltersPauseAndCanContinueFromCachedBatches() = runBlocking {
        val pages = FavoritePages("")
        suspend fun next() = pages.read(1, 21, { it.aid > 80 }) { Result.success(batch(it, 91)) }
        assertTrue(next().incomplete)
        val final = next()
        assertEquals(11, final.items.size)
        assertFalse(final.hasMore)
        assertFalse(final.incomplete)
    }

    @Test
    fun searchUsesHasMoreAndDeduplicatesAtTheBoundary() = runBlocking {
        val pages = FavoritePages("海")
        suspend fun read(page: Int) = pages.read(page, 21, { true }) {
            val data = batch(it, 32)
            val items = if (it == 1) data.items else listOf(batch(1, 32).items.last()) + data.items
            Result.success(data.copy(items = items, total = 9999))
        }
        val first = read(1)
        val last = read(2)
        assertEquals(0, first.totalPages)
        assertEquals(21, first.items.size)
        assertFalse(last.hasMore)
        assertEquals((1L..32L).toList(), (first.items + last.items).map { it.aid })
    }
}
