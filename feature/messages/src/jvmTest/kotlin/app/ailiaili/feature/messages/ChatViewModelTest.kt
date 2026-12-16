package app.ailiaili.feature.messages

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.PickedImage
import app.ailiaili.core.model.MessageCursor
import app.ailiaili.core.model.MessagePage
import app.ailiaili.core.model.MsgItem
import app.ailiaili.core.model.Session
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
    private fun repository(): BiliRepository {
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        return object : BiliRepository by unsupported {
            override val session = kotlinx.coroutines.flow.MutableStateFlow(Session(sessData = "test", dedeUserId = "1"))
            override suspend fun sendMsg(receiverId: Long, text: String, sender: Session) =
                Result.failure<Unit>(IllegalStateException("failed"))
            override suspend fun sendMsgImage(receiverId: Long, bytes: ByteArray, fileName: String, sender: Session) =
                Result.failure<Unit>(IllegalStateException("failed"))
        }
    }

    @Test
    fun chatRecreationRestoresTheDraftAndFailedMessageFromItsInbox() = runBlocking {
        withContext(Dispatchers.Main) {
            val repo = repository()
            val inbox = InboxViewModel(repo)
            val chat = ChatViewModel(8, repo, inbox)
            chat.draft = "first"
            chat.send()
            chat.draft = "second"
            yield()
            val reopened = ChatViewModel(8, repo, inbox)
            assertEquals("second", reopened.draft)
            assertEquals(OutgoingMessage.Text("first"), reopened.failures.single().message)
            assertTrue(ChatViewModel(9, repo, inbox).failures.isEmpty())
            assertEquals("", ChatViewModel(8, repo, InboxViewModel(repo)).draft)
            reopened.dismiss(reopened.failures.single())
            assertTrue(chat.failures.isEmpty())
        }
    }

    @Test
    fun pendingAndFailedImagesShareOneByteLimitAcrossChats() = runBlocking {
        val repo = repository()
        val outbox = MessageOutbox(repo, this, byteLimit = 8)
        val image = OutgoingMessage.Image(PickedImage("image", ByteArray(5)))
        val sender = repo.session.value
        assertTrue(outbox.deliver(1, image, sender) {})
        assertTrue(!outbox.deliver(2, image, sender) {})
        yield()
        assertTrue(!outbox.deliver(2, image, sender) {})
        val failed = outbox.failures(1).single()
        outbox.dismiss(2, failed)
        assertTrue(!outbox.deliver(2, image, sender) {})
        outbox.dismiss(1, failed)
        outbox.dismiss(1, failed)
        assertTrue(outbox.deliver(2, image, sender) {})
        assertTrue(!outbox.deliver(3, image, sender) {})
    }

    @Test
    fun retriesTheFailedTextAndPreservesTheNextDraft() = runBlocking {
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        val firstResponse = CompletableDeferred<Result<Unit>>()
        val submitted = mutableListOf<String>()
        val repo = object : BiliRepository by unsupported {
            override val session = kotlinx.coroutines.flow.MutableStateFlow(Session(sessData = "test", dedeUserId = "1"))
            override suspend fun msgHistory(talkerId: Long, cursor: MessageCursor?) = Result.success(MessagePage(emptyList<MsgItem>()))
            override suspend fun sendMsg(receiverId: Long, text: String, sender: Session): Result<Unit> {
                assertEquals("1", sender.dedeUserId)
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
            val original = repo.session.value
            repo.session.value = original.copy(dedeUserId = "2")
            firstResponse.complete(Result.failure(IllegalStateException("send failed")))
            yield()
            val failure = vm.failures.single()
            vm.retry(failure)
            yield()
            assertEquals(listOf("first"), submitted)
            repo.session.value = original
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
