package app.ailiaili.feature.player

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.CommentPage
import app.ailiaili.core.model.CommentPicture
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.toggleReaction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class PlayerSidebarTest {
    private val child = Comment(101, "作者", "", "试试 0:21", 1, "", 0, mid = 7L)
    private val main = Comment(1, "提问", "", "这里怎么操作", 2, "", 30, replies = listOf(child))
    private val newer = Comment(2, "观众", "", "最新一条", 0, "", 0, pictures = listOf(CommentPicture("photo")))
    private val list = (1..20).map {
        VideoItem(bvid = "BV$it", title = "片段 $it", author = if (it == 17) "创作者" else "路人",
            durationSec = it * 60, viewCount = it.toLong(), pubdate = (21 - it).toLong())
    }

    @Test
    fun recommendationsKeepTheWholeBatchAndCombineTermsWithDuration() {
        val browser = RelatedBrowser()
        assertEquals(list, browser.results(list))
        browser.order = RelatedOrder.Plays
        assertEquals(list.reversed(), browser.results(list))
        browser.order = RelatedOrder.Recent
        browser.query = "创作 bv17"
        browser.length = RelatedLength.LongVideo
        assertEquals(listOf(list[16]), browser.results(list))
        browser.length = RelatedLength.Short
        assertTrue(browser.results(list).isEmpty())
        browser.closeSearch()
        assertEquals(list, browser.results(list))
        assertFalse(RelatedLength.Short.accepts(0))
        assertTrue(RelatedLength.Short.accepts(180))
        assertFalse(RelatedLength.Medium.accepts(180))
        assertTrue(RelatedLength.Medium.accepts(600))
        assertFalse(RelatedLength.LongVideo.accepts(600))
    }

    @Test
    fun momentsAreDistinctInRangeAndNotLinksOrPartialTimecodes() {
        assertEquals(listOf(83000L, 3723000L, 0L), commentMoments(
            "1:23 和 01：23，1:02:03，0:00 8:79 1:78:23 1:22:33:44 https://x.test/1:24 90:00", 4000000))
        assertEquals(emptyList(), commentMoments("0:30", 30000))
    }

    @Test
    fun paginationIgnoresStaleResultsAndRetriesOnlyTheFailedPage() = runBlocking {
        val slow = CompletableDeferred<CommentPage>()
        val requests = mutableListOf<Int>()
        val stream = CommentStream(this, 0) { page ->
            requests.add(page)
            when (requests.size) {
                1 -> Result.success(slow.await())
                2 -> Result.success(CommentPage(listOf(main), 33, 9))
                3 -> Result.failure(Exception("network"))
                else -> Result.success(CommentPage(listOf(main, newer), 33, null))
            }
        }
        stream.start()
        yield()
        stream.refresh()
        yield()
        slow.complete(CommentPage(emptyList(), 0, null))
        yield()
        assertEquals(9, stream.next)
        stream.more(9)
        stream.more(9)
        yield()
        assertEquals(listOf(main), stream.items)
        assertEquals("network", stream.failure)
        stream.retry()
        yield()
        assertEquals(listOf(0, 0, 9, 9), requests)
        assertEquals(listOf(main, newer), stream.items)
        assertNull(stream.next)
    }

    @Test
    fun threadsSortsAndDraftsAreIndependent() = runBlocking {
        val discussion = PlayerDiscussion(this, { mode, _ ->
            Result.success(CommentPage(listOf(if (mode == 3) main else newer), 10, 2))
        }, { _, _ -> Result.failure(Exception("reply failed")) })
        discussion.feed.start()
        yield()
        discussion.draft = "主评草稿"
        discussion.select(main.rpid, child)
        discussion.draft = "子回复"
        discussion.select()
        assertEquals("主评草稿", discussion.draft)
        discussion.changeFilter(CommentFilter(up = true, query = "作者 试试", moments = true))
        assertEquals(child, discussion.rows(emptySet(), 7, 22000).single().comment)
        assertTrue(discussion.rows(setOf(child.rpid), 7, 22000).isEmpty())
        discussion.open(main)
        yield()
        assertEquals("reply failed", discussion.stream.failure)
        assertNull(discussion.feed.failure)
        assertEquals(2, discussion.feed.next)
        assertEquals(main, discussion.recipient)
        discussion.select(main.rpid, child)
        assertEquals("子回复", discussion.draft)
        discussion.draft = "改写"
        discussion.sent(child.rpid, "子回复", main.rpid)
        assertEquals("改写", discussion.draft)
        discussion.react(child.toggleReaction(true))
        assertTrue(discussion.rows(emptySet(), 7, 22000).last().comment.liked)
        assertTrue(discussion.back())
        assertEquals("主评草稿", discussion.draft)
        discussion.sort = 1
        discussion.feed.start()
        yield()
        discussion.changeFilter(CommentFilter(images = true))
        assertEquals(newer, discussion.rows(emptySet(), 7, 22000).single().comment)
        discussion.sort = 0
        assertTrue(discussion.feed.items.single().replies.single().liked)
    }

    @Test
    fun delayedFirstPageStartsAtPinnedCommentInBothSorts() = runComposeUiTest {
        val page = CommentPage((1..20).map {
            main.copy(rpid = it.toLong(), message = "主评 $it", pinned = it == 1)
        }, 804, 20)
        val requests = mutableListOf<Pair<Int, Int>>()
        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                val state = remember {
                    PlayerDiscussion(scope, { mode, cursor ->
                        requests += mode to cursor
                        kotlinx.coroutines.delay(200)
                        Result.success(page)
                    }, { _, _ -> error("Unexpected reply request") })
                }
                PlayerComments(state, 7, 40000, null, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> },
                    { _, _ -> }, {}, {}, {}, Modifier.size(336.dp, 420.dp))
            }
        }
        onNodeWithText("主评 1").assertIsDisplayed()
        onNodeWithText("最新").performClick()
        onNodeWithText("主评 1").assertIsDisplayed()
        runOnIdle { assertEquals(listOf(3 to 0, 2 to 0), requests) }
    }

    @Test
    fun longCommentsExpandAndSurviveFailedRefresh() = runComposeUiTest {
        val text = (1..9).joinToString("\n") { "段落 $it" }
        var attempts = 0
        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                val state = remember {
                    PlayerDiscussion(scope, { _, _ ->
                        if (++attempts == 2) Result.failure(Exception("刷新失败"))
                        else Result.success(CommentPage(listOf(main.copy(message = text)), 1, null))
                    }, { _, _ -> error("Unexpected reply request") })
                }
                PlayerComments(state, 7, 40000, null, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> },
                    { _, _ -> }, {}, {}, {}, Modifier.size(336.dp, 540.dp))
            }
        }
        val bottom = onNodeWithText(text).getUnclippedBoundsInRoot().bottom
        assertTrue(onNodeWithText("展开全文").getUnclippedBoundsInRoot().top >= bottom)
        onNodeWithText("展开全文").performClick()
        assertTrue(onNodeWithText(text).getUnclippedBoundsInRoot().bottom > bottom)
        onNodeWithText("收起").performClick()
        onNodeWithContentDescription("刷新讨论").performClick()
        onNodeWithText("刷新失败").assertIsDisplayed()
        onNodeWithText(text).assertIsDisplayed()
        onNodeWithText("重新加载").performClick()
        onNodeWithText("刷新失败").assertDoesNotExist()
        assertEquals(3, attempts)
    }

    @Test
    fun sidebarOpensThreadSeeksAndReturnsToFilteredResults() = runComposeUiTest {
        var position = -1L
        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                val state = remember {
                    PlayerDiscussion(scope, { _, _ -> Result.success(CommentPage(listOf(main), 31, null)) },
                        { _, _ -> Result.success(CommentPage(listOf(child), 1, null)) })
                }
                PlayerComments(state, 7, 40000, null, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> },
                    { _, _ -> }, {}, { position = it }, {}, Modifier.size(336.dp, 540.dp))
            }
        }
        onNodeWithText("只看 UP").performClick()
        onNodeWithText("0:21").performClick()
        assertEquals(21000, position)
        onNodeWithText("查看上下文").performClick()
        onNodeWithContentDescription("返回评论列表").performClick()
        onNodeWithText("只看 UP").assertIsSelected().performClick()
        onNodeWithText("查看 30 条回复").performClick()
        onNodeWithContentDescription("返回评论列表").performClick()
        onNodeWithContentDescription("搜索和筛选评论").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索评论"))).performTextInput("不存在")
        onNodeWithText("清除筛选").performClick()
        onNodeWithContentDescription("退出评论搜索").performClick()
        onNodeWithText("查看 30 条回复").assertIsDisplayed()
    }

    @Test
    fun recommendationSearchCanOpenResultsOutsideOriginalTwelve() = runComposeUiTest {
        var opened: VideoItem? = null
        setContent {
            MaterialTheme {
                PlayerRelated(remember { RelatedBrowser() }, list, false, false, {}, { opened = it }, {}, {}, {}, { null },
                    Modifier.size(336.dp, 480.dp))
            }
        }
        onNodeWithText("最多播放").performClick()
        onNodeWithText("片段 20").assertIsDisplayed()
        onNodeWithContentDescription("查找和筛选推荐").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索推荐"))).performTextInput("创作")
        onNodeWithText("片段 17").performClick()
        assertEquals(list[16], opened)
        onNodeWithContentDescription("退出推荐搜索").performClick()
        onNodeWithText("片段 20").assertIsDisplayed()
    }
}
