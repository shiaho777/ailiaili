package app.ailiaili.feature.library

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.HistoryCursor
import app.ailiaili.core.model.HistoryPage
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryMutationTest {
    private val first = VideoItem(bvid = "BVfirst", aid = 1)
    private val second = VideoItem(bvid = "BVsecond", aid = 2)

    @Test
    fun aFailedRemovalRestoresOnlyThatItem() = runBlocking {
        withContext(Dispatchers.Main) {
            val failure = CompletableDeferred<Result<Unit>>()
            val vm = ListViewModel { Result.success(listOf(first, second)) }
            yield()
            vm.delete(first) { failure.await() }
            vm.delete(second) { Result.success(Unit) }
            yield()
            assertTrue(vm.items.isEmpty())
            failure.complete(Result.failure(IllegalStateException("移除失败")))
            yield()
            assertEquals(listOf(first), vm.items)
        }
    }

    @Test
    fun clearingHistoryDropsBothTabsAndDiscardsALatePage() = runBlocking {
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        val late = CompletableDeferred<HistoryPage>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun history(page: Int) = Result.success(HistoryPage(listOf(first), false))
            override suspend fun liveHistory(position: HistoryCursor?): Result<HistoryPage> {
                val page = if (position == null) HistoryPage(listOf(second), true, HistoryCursor(1, 1))
                else withContext(NonCancellable) { late.await() }
                return Result.success(page)
            }
            override suspend fun clearHistory() = Result.success(Unit)
        }
        withContext(Dispatchers.Main) {
            val video = HistoryViewModel(false, repo)
            val live = HistoryViewModel(true, repo)
            video.onEnter()
            live.onEnter()
            yield()
            assertEquals(listOf(first), video.items)
            assertEquals(listOf(second), live.items)
            live.loadMore()
            yield()
            video.clear(live)
            yield()
            late.complete(HistoryPage(listOf(second), true))
            yield()
            assertTrue(video.items.isEmpty())
            assertTrue(live.items.isEmpty())
            assertEquals(false, live.hasMore)
        }
    }
}
