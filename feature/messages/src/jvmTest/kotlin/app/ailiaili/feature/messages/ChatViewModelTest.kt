package app.ailiaili.feature.messages

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.MsgItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChatViewModelTest {
    @Test
    fun retriesTheFailedTextAndPreservesTheNextDraft() = runBlocking {
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        val firstResponse = CompletableDeferred<Result<Unit>>()
        val submitted = mutableListOf<String>()
        val repo = object : BiliRepository by unsupported {
            override val session = kotlinx.coroutines.flow.MutableStateFlow(app.ailiaili.core.model.Session(dedeUserId = "1"))
            override suspend fun msgHistory(talkerId: Long) = Result.success(emptyList<MsgItem>())
            override suspend fun sendMsg(receiverId: Long, text: String): Result<Unit> {
                submitted += text
                return if (submitted.size == 1) firstResponse.await() else Result.success(Unit)
            }
        }
        withContext(Dispatchers.Main) {
            val vm = ChatViewModel(42, repo)
            vm.draft = "first"
            vm.send()
            assertEquals("", vm.draft)
            vm.draft = "next"
            firstResponse.complete(Result.failure(IllegalStateException("send failed")))
            yield()
            val failure = vm.failures.single()
            vm.reload()
            yield()
            assertEquals(listOf(failure), vm.failures)
            vm.retry(failure)
            yield()
            assertEquals(listOf("first", "first"), submitted)
            assertEquals("next", vm.draft)
            assertTrue(vm.failures.isEmpty())
        }
    }
}
