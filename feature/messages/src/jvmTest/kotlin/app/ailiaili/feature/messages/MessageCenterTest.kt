package app.ailiaili.feature.messages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.*
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

private val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
    _, method, _ -> error(method.name)
} as BiliRepository

private class MailFixture : BiliRepository by unsupported {
    override val session = MutableStateFlow(Session(sessData = "test", dedeUserId = "1"))
    val acknowledged = mutableListOf<Long>()
    val requests = mutableListOf<MessageCursor?>()
    var latest = 40L
    var failPage = true
    val sessions = listOf(
        MsgSession(2, "云海摄影", "", "BV1xx411c7mD", 0, "今天"),
        MsgSession(3, "远山", "", "一起去拍日出吧", 2, "昨天"),
        MsgSession(4, "茶茶", "", "收到", 0, "昨天"),
    )
    override suspend fun messages(cursor: MessageCursor?) = Result.success(MessagePage(sessions))
    override suspend fun notices(kind: NoticeKind, cursor: MessageCursor?) = Result.success(MessagePage(listOf(
        InteractionNotice(10, 42, "风铃", "", 0, "晚霞真美", "傍晚的海", "https://t.bilibili.com/88888888"),
    )))
    override suspend fun msgHistory(talkerId: Long, cursor: MessageCursor?): Result<MessagePage<MsgItem>> {
        requests += cursor
        if (cursor != null && failPage) return Result.failure(IllegalStateException("offline"))
        val entries = (if (cursor == null) latest - 29..latest else 1L..cursor.before).map {
            MsgItem(2, false, if (it == 40L) "你好[测试]尾巴" else "文字 $it", "", "12:00", it)
        }
        return Result.success(MessagePage(entries.asReversed(), if (cursor == null) MessageCursor(latest - 29) else null))
    }
    override suspend fun ackMsg(talkerId: Long, ackSeqno: Long): Result<Unit> {
        acknowledged += ackSeqno
        return Result.success(Unit)
    }
}

@OptIn(ExperimentalTestApi::class)
class MessageCenterTest {
    @Test
    fun paginatesRetriesAndMergesOnlyNewRecordsWithoutImplicitReceipts() = runBlocking {
        withContext(Dispatchers.Main) {
            val repo = MailFixture()
            val vm = ChatViewModel(2, repo)
            vm.reload()
            yield()
            assertEquals(30, vm.items.size)
            vm.history.more()
            yield()
            assertEquals("offline", vm.history.pageError)
            assertEquals(30, vm.items.size)
            repo.failPage = false
            vm.history.more()
            yield()
            assertEquals(listOf(null, MessageCursor(11), MessageCursor(11)), repo.requests)
            repo.latest++
            vm.reload()
            yield()
            assertEquals((41L downTo 1L).toList(), vm.items.map { it.seqno })
            assertTrue(repo.acknowledged.isEmpty())
            assertFalse(vm.acknowledge(40))
            assertTrue(vm.acknowledge(41))
            assertFalse(vm.acknowledge(41))
            assertEquals(listOf(41L), repo.acknowledged)
            repo.session.value = Session(sessData = "other", dedeUserId = "2")
            vm.draft = "不能发送"
            vm.send()
            assertEquals("不能发送", vm.draft)
        }
    }

    @Test
    fun combinesFiltersWithNamesIdsAndDrafts() {
        val sessions = MailFixture().sessions
        val drafts = mapOf(4L to "周末去哪里")
        assertEquals(4L, sessions.matching(InboxFilter.Drafts, "周末 茶", drafts).single().talkerId)
        assertEquals(3L, sessions.matching(InboxFilter.Unread, "UID3 日出", drafts).single().talkerId)
        assertTrue(sessions.matching(InboxFilter.Unread, "摄影", drafts).isEmpty())
        assertTrue("BV1xx411c7mD".messageLink() is UrlHit.Video)
        assertEquals(null, "https://example.org/hello".messageLink())
        assertEquals(42L, recipientId("UID：42"))
        assertEquals(42L, recipientId("https://space.bilibili.com/42"))
        assertEquals(null, recipientId("0"))
        assertEquals(null, recipientId("BV1xx411c7mD"))
    }

    @Test
    fun navigatesNoticesFiltersAndCompactInboxWithoutReadingChats() = runComposeUiTest {
        val repo = MailFixture()
        val vm = InboxViewModel(repo)
        vm.updateDraft(4, "下次一起")
        var width by mutableIntStateOf(970)
        var selected = 0L
        var link: UrlHit? = null
        setContent {
            BiliTheme(ThemeMode.Light, "#E3ECFF") {
                Box(Modifier.size(width.dp, 660.dp)) {
                    ProvideWindowForm {
                        MessagesRoute({}, { selected = it.talkerId }, {}, MessageCounts(2, 3, 1), true, { link = it }, {}, vm)
                    }
                }
            }
        }
        waitUntil(timeoutMillis = 5000) { vm.inbox.items.isNotEmpty() }
        onNodeWithText("互动通知").assertExists()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找私信对象"))).performTextInput("3")
        onNodeWithText("查找用户").performClick()
        onNodeWithText("UID 3").assertExists()
        assertTrue(repo.acknowledged.isEmpty())
        onNodeWithText("回复我的").performClick()
        waitUntil(timeoutMillis = 5000) { vm.notices.getValue(NoticeKind.Replies).items.isNotEmpty() }
        onNodeWithText("晚霞真美").performClick()
        assertEquals(UrlHit.Post("88888888"), link)
        onNodeWithContentDescription("返回消息概览").performClick()
        onNodeWithText("系统通知").performClick()
        onNodeWithText("取消").performClick()
        onNodeWithText("草稿 1").performClick()
        runOnIdle { width = 365 }
        onNodeWithText("[草稿] 下次一起").assertExists()
        onNodeWithText("未读 1").performClick()
        onNodeWithText("远山").performClick()
        assertEquals(3L, selected)
        assertTrue(repo.acknowledged.isEmpty())
    }

    @Test
    fun enterInsertsANewlineAndModifiedEnterSendsOnce() = runComposeUiTest {
        var input by mutableStateOf(TextFieldValue())
        val sent = mutableListOf<String>()
        setContent {
            BiliTheme(ThemeMode.Light) {
                ChatInputBar(
                    draft = input, onDraft = { input = it }, sending = false,
                    onSend = { sent += input.text; input = TextFieldValue() },
                    emotes = emptyList(), emoteOpen = false, emotesLoading = false, emoteError = null,
                    onRetryEmotes = {}, onToggleEmotes = {}, onPickEmote = {}, uploading = false, onSendImage = {},
                )
            }
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextInput("第一行")
        field.performKeyInput { pressKey(Key.Enter) }
        field.performTextInput("第二行")
        runOnIdle { assertTrue(sent.isEmpty()) }
        field.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Enter) } }
        runOnIdle { assertEquals(listOf("第一行\n第二行"), sent) }
        field.performTextInput("再发一条")
        field.performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.Enter) } }
        runOnIdle { assertEquals(listOf("第一行\n第二行", "再发一条"), sent) }
    }

    @Test
    fun onlyAcknowledgesLatestWhileVisibleAndFocused() = runComposeUiTest {
        val repo = MailFixture()
        val vm = ChatViewModel(2, repo)
        vm.reload()
        waitUntil(timeoutMillis = 5000) { vm.items.isNotEmpty() }
        var active by mutableStateOf(false)
        var receipts = 0
        setContent {
            BiliTheme(ThemeMode.Light) {
                Box(Modifier.size(440.dp, 560.dp)) {
                    ConversationHistory(vm, emptyMap(), false, active, { receipts++ }, {}, {})
                }
            }
        }
        mainClock.advanceTimeBy(700)
        runOnIdle {
            assertTrue(repo.acknowledged.isEmpty())
            active = true
        }
        mainClock.advanceTimeBy(700)
        runOnIdle {
            assertEquals(listOf(40L), repo.acknowledged)
            assertEquals(1, receipts)
        }
        onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        runOnIdle {
            repo.latest = 41
            vm.reload()
        }
        waitUntil(timeoutMillis = 5000) { vm.items.first().seqno == 41L }
        mainClock.advanceTimeBy(700)
        onNodeWithText("1 条新消息").performClick()
        waitForIdle()
        mainClock.advanceTimeBy(700)
        runOnIdle {
            assertEquals(listOf(40L, 41L), repo.acknowledged)
            assertEquals(2, receipts)
        }
    }

    @Test
    fun searchShowsTrailingTextAndDoesNotAcknowledgeOnScroll() = runComposeUiTest {
        val repo = MailFixture()
        val vm = ChatViewModel(2, repo)
        vm.reload()
        waitUntil(timeoutMillis = 5000) { vm.items.isNotEmpty() }
        setContent {
            BiliTheme(ThemeMode.Dark) {
                Box(Modifier.size(390.dp, 560.dp)) {
                    ConversationHistory(vm, mapOf("[其他]" to ""), true, true, {}, {}, {})
                }
            }
        }
        onNodeWithText("你好[测试]尾巴").assertExists()
        onNode(hasSetTextAction()).performTextInput("文字 2")
        onNodeWithText("1/10").assertExists()
        onNodeWithContentDescription("更早一条").performClick()
        onNodeWithText("2/10").assertExists()
        onNodeWithText("文字 28").assertIsDisplayed()
        assertTrue(repo.acknowledged.isEmpty())
    }
}
