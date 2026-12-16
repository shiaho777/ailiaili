package app.ailiaili.core.data

import app.ailiaili.core.model.Session
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals

class HistorySyncTest {
    @Test
    fun coalescesFinalPositionAndDropsPendingWritesAfterSwitch() = runBlocking {
        val first = Session("one", "token1", "1")
        val second = Session("two", "token2", "2")
        val calls = mutableListOf<String>()
        val release = CompletableDeferred<Unit>()
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        val repo = object : BiliRepository by unsupported {
            override val session = MutableStateFlow(first)
            override suspend fun reportHistory(aid: Long, cid: Long, progressSec: Long, account: Session): Result<Unit> {
                calls += "history-${account.accountKey}-$progressSec"
                release.await()
                return Result.success(Unit)
            }

            override suspend fun heartbeat(bvid: String, cid: Long, progressSec: Long, account: Session): Result<Unit> {
                calls += "heartbeat-${account.accountKey}-$progressSec"
                return Result.success(Unit)
            }
        }
        val sync = HistorySync(repo, this)
        sync.report(first, 1, 2, "BV1", 15, false)
        yield()
        sync.report(first, 1, 2, "BV1", 17, true)
        repo.session.value = second
        sync.report(first, 1, 2, "BV1", 19, true)
        sync.report(second, 1, 2, "BV1", 20, false)
        sync.report(second, 1, 2, "BV1", 24, true)
        release.complete(Unit)
        yield()
        assertEquals(listOf("history-1-15", "history-2-24", "heartbeat-2-24"), calls)
    }
}
