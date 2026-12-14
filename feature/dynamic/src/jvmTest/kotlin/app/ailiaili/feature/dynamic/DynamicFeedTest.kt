package app.ailiaili.feature.dynamic

import app.ailiaili.core.data.AppFile
import app.ailiaili.core.data.DynamicSeenStore
import app.ailiaili.core.model.DynamicFeed
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class DynamicFeedTest {
    private fun withFeed(test: (FeedFixture, DynamicViewModel) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("dynamic-test").toFile()
        try {
            val repo = FeedFixture()
            val store = DynamicSeenStore(AppFile(dir.resolve("seen.json").path))
            withContext(Dispatchers.Main) { test(repo, DynamicViewModel(repo, store)) }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun updatesWaitForAcceptanceAndKeepTheOlderCursor() = withFeed { repo, vm ->
        val rows = repo.rows
        repo.head = DynamicFeed(rows.slice(2..4), "older", true)
        repo.more = DynamicFeed(rows.slice(4..6), "tail", true)
        vm.onEnter()
        vm.loadMore()
        repo.head = DynamicFeed(rows.take(3), "new", true)
        vm.checkUpdates()
        assertNotNull(vm.pending)
        assertEquals(rows.slice(2..6), vm.entries)
        vm.acceptUpdates()
        assertNull(vm.pending)
        assertEquals(rows.take(7), vm.entries)
        repo.more = DynamicFeed(rows.slice(6..7), "tail", true)
        vm.loadMore()
        assertEquals("tail", repo.offsets.last())
        assertFalse(vm.feedHasMore)
        assertEquals(rows.take(8), vm.entries)
    }

    @Test
    fun disjointUpdatesUseFreshCursorAndRefreshFailureKeepsOldContent() = withFeed { repo, vm ->
        repo.head = DynamicFeed(repo.rows.takeLast(3), "old", true)
        vm.onEnter()
        repo.failure = true
        vm.refresh()
        assertEquals(repo.rows.takeLast(3), vm.entries)
        assertNotNull(vm.feedError)
        repo.failure = false
        repo.head = DynamicFeed(repo.rows.take(3), "fresh", true)
        vm.checkUpdates()
        vm.acceptUpdates()
        assertEquals(repo.rows.take(3), vm.entries)
        vm.loadMore()
        assertEquals("fresh", repo.offsets.last())
    }

    @Test
    fun lateCreatorCannotReplaceAnotherAndArchiveKeepsMixedFeed() = withFeed { repo, vm ->
        val delayed = CompletableDeferred<DynamicFeed>()
        repo.creator = { mid ->
            if (mid == 1L) delayed.await() else DynamicFeed(repo.rows.filter { it.authorMid == mid }, null, false)
        }
        vm.onEnter()
        vm.select(repo.authors[0])
        vm.select(repo.authors[1])
        delayed.complete(DynamicFeed(listOf(repo.rows.first()), null, false))
        assertTrue(vm.entries.isNotEmpty() && vm.entries.all { it.authorMid == 2L && it.post != null })
        vm.select(repo.authors[0])
        vm.switchTab(FeedTab.Video)
        assertEquals(repo.rows.first().readKey, vm.entries.first().readKey)
        vm.switchTab(FeedTab.All)
        assertEquals(listOf(repo.rows.first()), vm.entries)
        vm.select()
        assertEquals(repo.rows, vm.entries)
        assertEquals(1, repo.offsets.size)
    }

    @Test
    fun combinedFiltersDeduplicateVideoWithoutHidingUnopenedReposts() {
        val first = FeedFixture().rows.first()
        val repost = first.copy(id = "shared", authorMid = 9, forwarded = true, original = first)
        val rows = listOf(first, repost)
        assertEquals(listOf(first), rows.matching(FeedTab.Video, "", false, false, emptySet(), null))
        assertEquals(listOf(repost), rows.matching(FeedTab.All, "海岸", true, false, setOf(first.readKey), setOf(9L)))
        assertTrue(rows.matching(FeedTab.All, "", true, true, setOf(first.readKey), null).isEmpty())
    }

    @Test
    fun readAndStarDataStayLocalToTheAccountAndPreserveBaselines() {
        val dir = Files.createTempDirectory("dynamic-star").toFile()
        try {
            val file = AppFile(dir.resolve("seen.json").path)
            DynamicSeenStore(file).apply {
                put(1, 4, "BV4")
                update(1, setOf("video/BV4", "post"), setOf(4))
                update(2, setOf("other"), emptySet())
                flush()
            }
            DynamicSeenStore(file).apply {
                load()
                assertEquals("BV4", seen(1, 4))
                assertEquals(setOf(4L), stars(1))
                assertTrue(stars(2).isEmpty())
                assertEquals(setOf("video/BV4", "post"), readKeys(1))
                assertEquals(setOf("other"), readKeys(2))
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
