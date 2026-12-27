package app.ailiaili.feature.dynamic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.CommentPage
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.DynamicPost
import app.ailiaili.core.model.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.*

private fun comment(id: Long) = Comment(id, "用户$id", "", "留言$id", 3, "昨天", 0)

private class Discussion : BiliRepository by FeedFixture() {
    val entry = DynamicEntry("999", "作者", 18, "", 1, post = DynamicPost(
        "999", 441, 11, "标题", "正文", emptyList(), commentCount = 9,
    ))
    val root = comment(1).copy(replyCount = 3, replies = listOf(comment(11)))
    val calls = mutableListOf<Pair<Int, Int>>()
    val subCalls = mutableListOf<Int>()
    var failure = false
    var delayed: CompletableDeferred<Unit>? = null
    var sent: List<Any>? = null
    var reacted = false

    override suspend fun comments(aid: Long, cursor: Int, mode: Int, type: Int): Result<CommentPage> {
        assertEquals(441L to 11, aid to type)
        calls += mode to cursor
        if (mode == 3) delayed?.await()
        if (failure) return Result.failure(IllegalStateException("连接异常"))
        return Result.success(when {
            mode == 2 -> CommentPage(listOf(comment(8)), 1, null)
            cursor == 0 -> CommentPage(listOf(root, comment(2), comment(3)), 9, 22)
            else -> CommentPage(listOf(comment(3), comment(4), comment(5), comment(6)), 9, null)
        })
    }

    override suspend fun replies(aid: Long, root: Long, page: Int, type: Int): Result<CommentPage> {
        assertEquals(441L to 11, aid to type)
        assertEquals(1L, root)
        subCalls += page
        if (failure) return Result.failure(IllegalStateException("回复未加载"))
        return Result.success(if (page == 1) CommentPage(listOf(comment(11), comment(12)), 3, 2)
            else CommentPage(listOf(comment(12), comment(13)), 3, null))
    }

    override suspend fun postComment(aid: Long, message: String, root: Long, parent: Long, type: Int): Result<Unit> {
        sent = listOf(aid, message, root, parent, type)
        return if (failure) Result.failure(IllegalStateException("发送失败")) else Result.success(Unit)
    }

    override suspend fun commentLike(aid: Long, rpid: Long, like: Boolean, type: Int): Result<Unit> {
        assertEquals(441L to 11, aid to type)
        reacted = like
        return Result.failure(IllegalStateException("操作失败"))
    }

    fun model() = DynamicDetailViewModel(entry.id, entry, this)
}

@OptIn(ExperimentalTestApi::class)
internal class DynamicDetailTest {
    private fun onMain(block: () -> Unit) = runBlocking { withContext(Dispatchers.Main) { block() } }

    @Test
    fun closedThreadSkipsBothLoadingAndSending() = onMain {
        val repo = Discussion()
        val closed = repo.entry.copy(post = repo.entry.post!!.copy(commentsClosed = true))
        val vm = DynamicDetailViewModel(closed.id, closed, repo)
        vm.draft = "内容"
        vm.send()
        assertTrue(repo.calls.isEmpty())
        assertNull(repo.sent)
    }

    @Test
    fun refreshAndAppendRetriesKeepTheCorrectCursorAndContent() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        repo.failure = true
        vm.loadNextCommentPage(22)
        assertNotNull(vm.commentError)
        assertFalse(vm.refreshFailed)
        assertEquals(3, vm.comments.size)
        vm.loadNextCommentPage(22)
        repo.failure = false
        vm.retryComments()
        assertEquals((1L..6L).toList(), vm.comments.map { it.rpid })
        repo.failure = true
        vm.loadComments(true)
        assertTrue(vm.refreshFailed)
        assertEquals(6, vm.comments.size)
        repo.failure = false
        vm.retryComments()
        assertEquals(listOf(0, 22, 22, 0, 0), repo.calls.map { it.second })
        assertEquals(3, vm.comments.size)
    }

    @Test
    fun switchingSortCancelsOlderRequestAndDropsIncompatibleReplies() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        vm.expandReplies(repo.root)
        repo.delayed = CompletableDeferred()
        vm.loadComments(true)
        vm.switchSort(2)
        repo.delayed!!.complete(Unit)
        assertEquals(8L, vm.comments.single().rpid)
        assertTrue(vm.replyExtra.isEmpty())
        assertFalse(vm.commentLoading)
        assertNull(vm.nextCommentCursor)
    }

    @Test
    fun replyPaginationDeduplicatesAndCollapseKeepsProgress() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        vm.expandReplies(repo.root)
        repo.failure = true
        vm.loadNextReplyPage(repo.root, 2)
        vm.collapseReplies(repo.root)
        vm.expandReplies(repo.root)
        assertEquals(2, vm.replyPagination[1]?.nextPage)
        repo.failure = false
        vm.retryReplies(repo.root)
        assertEquals(listOf(1, 2, 2), repo.subCalls)
        assertEquals(listOf(11L, 12L, 13L), vm.replyExtra[1]?.map { it.rpid })
        assertNull(vm.replyPagination[1]?.nextPage)
    }

    @Test
    fun failedReplyRetainsDraftAndReactionRollsBack() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        val child = repo.root.replies.first()
        vm.react(child, true)
        assertTrue(repo.reacted)
        assertEquals(child, vm.comments.first().replies.first())
        repo.failure = true
        vm.draft = "回复内容"
        vm.replyRoot = repo.root.rpid
        vm.replyTarget = child
        vm.send()
        assertEquals(listOf<Any>(441L, "回复内容", 1L, 11L, 11), repo.sent)
        assertEquals("回复内容", vm.draft)
        assertEquals(child, vm.replyTarget)
        repo.failure = false
        vm.send()
        assertEquals("", vm.draft)
        assertNull(vm.replyTarget)
        assertEquals(listOf(1), repo.subCalls)
    }

    @Test
    fun timelineScrollsIndependentlyAndFailedFirstPageCanRetry() = runComposeUiTest {
        val repo = Discussion()
        repo.failure = true
        val vm = repo.model()
        var width by mutableStateOf(1000)
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(width.dp, 610.dp)) {
                    ProvideWindowForm {
                        DynamicDetailContent(vm, repo.entry, {}, {}, null) { _, _, _ -> }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("连接异常").assertIsDisplayed()
        repo.failure = false
        onNodeWithText("重试").performClick()
        onNodeWithText("收起回复").assertDoesNotExist()
        onNodeWithText("查看 3 条回复").performClick()
        onNodeWithTag("dynamic-comments").performScrollToNode(hasText("留言12"))
        waitForIdle()
        onNodeWithTag("dynamic-comments").performScrollToNode(hasText("留言13"))
        onNodeWithTag("dynamic-comments").performScrollToIndex(0)
        onNodeWithText("收起回复").performClick()
        val list = onNodeWithTag("dynamic-comments")
        list.performScrollToNode(hasText("留言3"))
        waitForIdle()
        list.performScrollToNode(hasText("留言6"))
        onNodeWithText("标题").assertIsDisplayed()
        assertEquals(listOf(1, 2), repo.subCalls)
        onNodeWithText("最新").performClick()
        onNodeWithText("留言8").assertIsDisplayed()
        width = 350
        waitForIdle()
        onNodeWithTag("dynamic-article").assertDoesNotExist()
        onNodeWithText("标题").assertIsDisplayed()
    }
    @Test
    fun replyDraftsStayWithTheirRecipientsAndSuccessfulSendRestoresThePostDraft() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        vm.draft = "原帖草稿"
        vm.selectReply(1, repo.root)
        assertEquals("", vm.draft)
        vm.draft = "给楼主"
        vm.selectReply(1, repo.root.replies.single())
        assertEquals("", vm.draft)
        vm.draft = "给子评论"
        vm.selectReply(1, repo.root)
        assertEquals("给楼主", vm.draft)
        vm.send()
        assertEquals("原帖草稿", vm.draft)
        vm.selectReply(1, repo.root.replies.single())
        assertEquals("给子评论", vm.draft)
        vm.selectReply(1, repo.root)
        assertEquals("", vm.draft)
    }

    @Test
    fun longDraftCannotBeSilentlyTruncated() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        vm.draft = "字".repeat(1001)
        vm.send()
        assertNull(repo.sent)
        assertEquals(1001, vm.draft.length)
    }

    @Test
    fun sortRoundTripKeepsLoadedPagesAndRepliesWithoutRepeatingRequests() = onMain {
        val repo = Discussion()
        val vm = repo.model()
        vm.loadNextCommentPage(22)
        vm.expandReplies(repo.root)
        vm.loadNextReplyPage(repo.root, 2)
        vm.switchSort(2)
        vm.switchSort(3)
        assertEquals(6, vm.comments.size)
        assertEquals(3, vm.replyExtra[1]?.size)
        assertEquals(listOf(3 to 0, 3 to 22, 2 to 0), repo.calls)
        assertNull(vm.nextCommentCursor)
    }

    @Test
    fun filterFindsRepliesInContextAndExcludesDeletedChildren() {
        val child = comment(11).copy(mid = 18, pictures = listOf(app.ailiaili.core.model.CommentPicture("pic", 22, 20)))
        val root = comment(1).copy(replies = listOf(child), replyCount = 1)
        val filter = DiscussionFilter("用户11", author = true, pictures = true, conversations = true)
        val matches = filterDiscussion(listOf(root), emptyMap(), emptySet(), 18, filter, null)
        assertEquals(root.rpid, matches.single().root.rpid)
        assertEquals(child, matches.single().replies.single())
        assertTrue(filterDiscussion(listOf(root), emptyMap(), setOf(11L), 18, filter, null).isEmpty())
        assertTrue(filterDiscussion(listOf(root), emptyMap(), setOf(1L), 18, filter, null).isEmpty())
    }

    @Test
    fun searchOpensOneConversationAndRestoresQueryAndPosition() = runComposeUiTest {
        val repo = Discussion()
        val vm = repo.model()
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(980.dp, 650.dp)) {
                    ProvideWindowForm {
                        DynamicDetailContent(vm, repo.entry, {}, {}, null) { _, _, _ -> }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithContentDescription("搜索和筛选评论").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索评论或用户名"))).performTextInput("用户11")
        onNodeWithText("留言11").assertIsDisplayed()
        onNodeWithText("留言2").assertDoesNotExist()
        onNodeWithText("只看此楼").performClick()
        onNodeWithTag("dynamic-comments").performScrollToNode(hasText("留言12"))
        onNodeWithContentDescription("返回评论列表").performClick()
        onNodeWithText("留言11").assertIsDisplayed()
        assertEquals("用户11", vm.filter.query)
        onNodeWithContentDescription("退出评论搜索").performClick()
        onNodeWithTag("dynamic-comments").performScrollToNode(hasText("留言2"))
        assertEquals(DiscussionFilter(), vm.filter)
    }

    @Test
    fun galleryArrowsAndThumbnailsShareTheSameSelection() = runComposeUiTest {
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(320.dp, 540.dp)) {
                    DynamicGallery(listOf("sample-a", "sample-b", "sample-c"), "作者")
                }
            }
        }
        waitForIdle()
        onNodeWithText("1 / 3").assertIsDisplayed()
        onNodeWithContentDescription("下一张图片").performClick()
        onNodeWithText("2 / 3").assertIsDisplayed()
        onNodeWithContentDescription("切换到第 3 张图片").performClick()
        onNodeWithText("3 / 3").assertIsDisplayed()
        onNodeWithContentDescription("上一张图片").performClick()
        onNodeWithText("2 / 3").assertIsDisplayed()
    }
}
