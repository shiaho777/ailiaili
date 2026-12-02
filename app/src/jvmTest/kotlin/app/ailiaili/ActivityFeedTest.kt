package app.ailiaili

import app.ailiaili.core.data.AppFile
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.DynamicSeenStore
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.DynamicFeed
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.Session
import app.ailiaili.core.model.VideoItem
import app.ailiaili.feature.dynamic.DynamicViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.lang.reflect.Proxy
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityFeedTest {
    @Test
    fun switchingAccountsDiscardsOldResponsesAndRetryKeepsThePageCursor() = runBlocking {
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        val late = CompletableDeferred<Unit>()
        val calls = mutableListOf<String?>()
        val repo = object : BiliRepository by unsupported {
            override val session = MutableStateFlow(Session(sessData = "fixture", dedeUserId = "1"))
            override suspend fun followingLive() = Result.success(emptyList<VideoItem>())
            override suspend fun followings(mid: Long, page: Int) = Result.success(ItemPage(listOf(FollowUser(mid, "user", "")), false))
            override suspend fun dynamicFeed(offset: String?): Result<DynamicFeed> {
                val uid = session.value.dedeUserId!!
                calls += offset
                if (uid == "1") late.await()
                if (offset != null && calls.count { it == offset } == 1) return Result.failure(IllegalStateException("timeout"))
                val entry = DynamicEntry("$uid-${offset ?: "first"}", "", uid.toLong(), "", 1)
                return Result.success(DynamicFeed(listOf(entry), if (offset == null) "next" else null, offset == null))
            }
        }
        val dir = Files.createTempDirectory("activity-accounts").toFile()
        try {
            val seen = DynamicSeenStore(AppFile(dir.resolve("seen.json").path))
            withContext(Dispatchers.Main) {
                val old = DynamicViewModel(repo, seen)
                old.onEnter()
                yield()
                repo.session.value = Session(sessData = "fixture", dedeUserId = "2")
                val current = DynamicViewModel(repo, seen)
                current.onEnter()
                late.complete(Unit)
                yield()
                assertTrue(old.entries.isEmpty())
                assertEquals(2L, current.users.single().mid)
                assertEquals("2-first", current.entries.single().id)
                current.loadMore()
                yield()
                assertNotNull(current.feedError)
                assertTrue(current.feedHasMore)
                assertEquals("2-first", current.entries.single().id)
                current.loadMore()
                yield()
                assertNull(current.feedError)
                assertEquals(listOf("2-first", "2-next"), current.entries.map { it.id })
                assertEquals(listOf(null, null, "next", "next"), calls)
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
