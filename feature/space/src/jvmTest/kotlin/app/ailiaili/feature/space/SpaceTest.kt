package app.ailiaili.feature.space

import app.ailiaili.core.model.*
import kotlinx.coroutines.*
import kotlin.test.*

class SpaceTest {
    @Test
    fun smallCollectionsAvoidOrphanRowsWithoutExceedingCapacity() {
        assertEquals(3, balancedColumns(5, 6))
        assertEquals(5, balancedColumns(5, 10))
        assertEquals(1, balancedColumns(1, 6))
        assertEquals(2, balancedColumns(3, 4))
    }

    @Test
    fun pagesDeduplicateWithinAndAcrossResponses() = runBlocking {
        val pager = numberedPages(this, { it: Int -> it }) { page ->
            Result.success(ItemPage(listOf(page, page, page + 1), page < 2, 3))
        }
        pager.load()
        pager.load()
        yield()
        assertEquals(listOf(1, 2), pager.rows)
        pager.load()
        yield()
        assertEquals(listOf(1, 2, 3), pager.rows)
        assertEquals(3L, pager.total)
        assertFalse(pager.more)
    }

    @Test
    fun failureKeepsRowsAndRetriesTheSameCursor() = runBlocking {
        val seen = mutableListOf<Int>()
        val pager = numberedPages(this, { it: Int -> it }) { page ->
            seen += page
            if (seen.size == 2 || seen.size == 4) Result.failure(Exception("offline"))
            else Result.success(ItemPage(listOf(page), true))
        }
        repeat(2) { pager.load(); yield() }
        assertEquals("offline", pager.error)
        assertEquals(listOf(1), pager.rows)
        pager.load()
        yield()
        pager.refresh()
        yield()
        assertEquals(listOf(1, 2), pager.rows)
        pager.load()
        yield()
        assertEquals(listOf(1, 2, 2, 1, 1), seen)
        assertEquals(listOf(1), pager.rows)
        assertNull(pager.error)
    }

    @Test
    fun refreshDiscardsALateAppend() = runBlocking {
        var version = 0
        val done = CompletableDeferred<Unit>()
        val pager = numberedPages(this, { it: Int -> it }) { page ->
            if (page == 2) withContext(NonCancellable) { done.await() }
            Result.success(ItemPage(listOf(++version), true))
        }
        pager.load()
        yield()
        pager.load()
        yield()
        pager.refresh()
        yield()
        done.complete(Unit)
        coroutineContext.job.children.toList().joinAll()
        assertEquals(listOf(2), pager.rows)
    }

    @Test
    fun cursorCyclesAndRepeatedPagesStop() = runBlocking {
        val cursor = SpacePager(this, "", { it: String -> it }) { after ->
            Result.success(SpacePage(listOf(after), if (after == "a") "b" else "a"))
        }
        repeat(4) { cursor.load(); yield() }
        assertEquals(listOf("", "a", "b"), cursor.rows)
        assertFalse(cursor.more)
        val same = numberedPages(this, { it: Int -> it }) { Result.success(ItemPage(listOf(1), true)) }
        repeat(2) { same.load(); yield() }
        assertFalse(same.more)
    }

    @Test
    fun newQueryCancelsOldAndLeavesLatestUploadsIntact() = runBlocking {
        val pane = VideoPane("videos", "", "", scope = this) { _, sort, term ->
            if (term == "old") awaitCancellation()
            Result.success(ItemPage(listOf(VideoItem(bvid = "$sort/$term")), false))
        }
        pane.base.load()
        yield()
        pane.query = "old"
        pane.submit()
        yield()
        pane.query = " new "
        assertTrue(pane.pending)
        pane.submit("click")
        yield()
        assertEquals("click/new", pane.pager.rows.single().bvid)
        assertEquals("pubdate/", pane.base.rows.single().bvid)
        pane.query = ""
        pane.submit("pubdate")
        assertSame(pane.base, pane.pager)
    }

    @Test
    fun filtersRespectDurationTextIdsAndVisibleQueueOrder() {
        val videos = listOf(
            VideoItem(bvid = "BV1", durationText = "05:00"),
            VideoItem(bvid = "BV2", durationText = "1:03:12"),
            VideoItem(bvid = "BV3", durationSec = 302),
            VideoItem(bvid = "BV4", roomId = 4),
            VideoItem(),
        )
        assertEquals(3792, videos[1].spaceSeconds())
        assertTrue(VideoLength.Short.includes(videos[0].spaceSeconds()))
        assertTrue(VideoLength.Medium.includes(videos[2].spaceSeconds()))
        assertEquals(listOf("BV3", "BV2", "BV1"), playableVideos(videos.reversed()).map { it.bvid })
        assertEquals(listOf("BV2"), playableVideos(videos.filter { it.spaceMatches("bv2") }).map { it.bvid })
    }

    @Test
    fun privacyDenialsAreDifferentFromTransientErrors() {
        assertTrue(hiddenRelations("由于该用户隐私设置，粉丝列表不可见"))
        assertFalse(hiddenRelations("请求超时"))
        assertFalse(hiddenRelations(null))
    }

    @Test
    fun relationsMatchUidSignatureAndCaseInsensitiveNames() {
        val user = FollowUser(391, "Creator", "", "音乐")
        assertTrue(user.matchesPerson("391"))
        assertTrue(user.matchesPerson("creator"))
        assertTrue(user.matchesPerson("音乐"))
        assertFalse(user.matchesPerson("路人"))
    }

    @Test
    fun forwardedPostsAndFolderSorting() {
        val entry = DynamicEntry("1", "abc", 1L, "", 0L, forwarded = true)
        assertTrue(entry.matchesKind(3))
        assertFalse(entry.matchesKind(1))
        val folders = listOf(FavFolder(1, "A", 2), FavFolder(2, "B", 6))
        assertEquals("B", folders.bySize(true, FavFolder::count).first().title)
        assertEquals("A", folders.bySize(false, FavFolder::count).first().title)
    }
}
