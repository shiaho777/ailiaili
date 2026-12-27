package app.ailiaili.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.*
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
internal class FeedToolsTest {
    @Test
    fun appendingFilteredResultsOnlyAddsNewPlayableVideosInOrder() {
        val picks = videos("推荐", 4)
        val queue = HomeQueue()
        queue.toggle(picks[2])
        queue.append(listOf(VideoItem(roomId = 1), VideoItem(), picks[2].copy(title = "其他标题")) + picks + picks)
        assertEquals(listOf(picks[2], picks[0], picks[1], picks[3]), queue.items)
        queue.append(picks)
        queue.undo()
        assertEquals(listOf(picks[2]), queue.items)
        queue.append(picks + VideoItem("BVunknown"))
        queue.shortestFirst()
        assertEquals(picks + VideoItem("BVunknown"), queue.items)
        assertEquals("5 条 · 至少 10:00", queue.items.queueSummary())
        queue.reverse()
        queue.undo()
        val before = queue.items
        var played = listOf<VideoItem>()
        queue.play(2) { played = it }
        queue.clear()
        assertEquals(before.drop(2), played)
        queue.undo()
        assertEquals(before, queue.items)
        assertFalse(queue.canUndo)
    }

    @Test
    fun removingTheLastItemAndClearingCanBothBeUndoneInPlace() = runComposeUiTest {
        val queue = HomeQueue()
        val videos = videos("临时", 2)
        queue.append(videos)
        queue.editing = true
        var played = listOf<VideoItem>()
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                if (queue.editing) QueueDialog(queue, { played = it }, {})
            }
        }
        onNodeWithContentDescription("移除第 2 条").performClick()
        onNodeWithContentDescription("移除第 1 条").performClick()
        onNodeWithText("按顺序播放").assertIsNotEnabled()
        onNodeWithContentDescription("撤销编排").performClick()
        onNodeWithText("临时 视频 1").assertExists()
        runOnIdle { queue.append(videos) }
        onNodeWithText("清空").performClick()
        onNodeWithText("确认清空").performClick()
        onNodeWithText("还没有选片").assertIsDisplayed()
        onNodeWithContentDescription("撤销编排").performClick()
        onNodeWithText("临时 视频 2").performClick()
        assertEquals(listOf(videos[1]), played)
        assertEquals(videos, queue.items)
    }

    @Test
    fun directorySearchKeepsTheRealPageAndUsesTheSameQueue() = runComposeUiTest {
        val entries = videos("推荐", 30)
        val queue = HomeQueue()
        var page by mutableIntStateOf(22)
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(330.dp, 570.dp)) {
                    FeedDirectory(entries, page, queue, Modifier, {}) { page = it }
                }
            }
        }
        onNodeWithText("推荐 视频 23").assertIsDisplayed()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找片流目录"))).performTextInput("作者19")
        onNodeWithText("匹配 1 条").assertIsDisplayed()
        onNodeWithContentDescription("加入队列：推荐 视频 19").performClick()
        assertEquals(listOf(entries[18]), queue.items)
        onNodeWithText("推荐 视频 19").performClick()
        assertEquals(18, page)
        onNodeWithContentDescription("定位当前视频").performClick()
        onNodeWithText("19 / 30").assertIsDisplayed()
        onNodeWithContentDescription("移出队列：推荐 视频 19").performClick()
        assertTrue(queue.items.isEmpty())
    }

    @Test
    fun filmstripUsesDistinctFramesAcrossSheetsAndSkipsInvalidTimes() {
        val shot = VideoShot(listOf("one", "two"), (0..90 step 10).toList(), 2, 2, 160, 90)
        val samples = shot.samples(80_000, 4)
        assertEquals(listOf(0L, 20_000L, 40_000L, 60_000L), samples.map { it.first })
        assertEquals("one", samples.first().second.url)
        assertEquals("two", samples.last().second.url)
        assertEquals(1, shot.samples(5_000, 8).size)
        assertTrue(shot.samples(0, 6).isEmpty())
        assertTrue(shot.copy(images = emptyList()).samples(60_000, 6).isEmpty())
    }

    @Test
    fun directoryKeepsItsSearchAcrossPanelsAndBatchesOnlyMatchingVideos() = runComposeUiTest {
        val entries = videos("目录", 30)
        val queue = HomeQueue()
        val state = FeedDirectoryState()
        var visible by mutableStateOf(true)
        queue.toggle(entries[0])
        setContent {
            BiliTheme(ThemeMode.Dark) {
                if (visible) FeedDirectory(entries, 20, queue, Modifier.size(336.dp, 600.dp), {}, state, false) {}
            }
        }
        onNodeWithContentDescription("按时长筛选目录").performClick()
        onNodeWithText("5 分钟内").performClick()
        onNodeWithText("匹配 5 条").assertIsDisplayed()
        onNodeWithText("选入 4 条").performClick()
        assertEquals(entries.take(5), queue.items)
        onNodeWithText("已全部选中").assertIsNotEnabled()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找片流目录"))).performTextInput("作者2")
        onNodeWithText("匹配 1 条").assertIsDisplayed()
        runOnIdle { visible = false }
        runOnIdle {
            assertFalse(state.typing)
            visible = true
        }
        onNodeWithText("目录 视频 2").assertIsDisplayed()
        onNodeWithContentDescription("定位当前视频").performClick()
        onNodeWithText("目录 视频 21").assertIsDisplayed()
        onNodeWithText("21 / 30").assertIsDisplayed()
        assertFalse(state.filtered)
    }

    @Test
    fun wideFeedKeepsVideoAndQueueWhenDirectoryResizes() = runComposeUiTest {
        val vm = HomeViewModel(HomeFixture().apply {
            results = { brush ->
                Result.success(videos("推荐$brush").mapIndexed { index, video ->
                    video.copy(replyCount = when (index) {
                        0 -> 0L
                        1 -> 12_000L
                        else -> null
                    })
                })
            }
        })
        var width by mutableIntStateOf(1000)
        var opened: VideoItem? = null
        setContent {
            BiliTheme(ThemeMode.Dark) {
                Box(Modifier.size(width.dp, 660.dp)) {
                    ProvideWindowForm {
                        ImmersiveFeed(vm, false, 1f, 0, {}, {}, {}, {}, {}, { video, _ -> opened = video },
                            {}, { _, _ -> }, {}, {})
                    }
                }
            }
        }
        onNodeWithText("片流目录").assertIsDisplayed()
        onNode(hasContentDescription("评论") and hasText("0")).assertIsDisplayed()
        onNodeWithText("评论").assertDoesNotExist()
        onNodeWithContentDescription("上一条").assertIsNotEnabled()
        onNodeWithContentDescription("下一条").performClick()
        waitForIdle()
        runOnIdle { assertEquals(1, vm.feed.previewPage) }
        onNode(hasContentDescription("评论") and hasText("1.2万")).assertIsDisplayed()
        onNodeWithText("1×").performClick()
        onNodeWithText("1.5×").performClick()
        onNodeWithContentDescription("加入临时队列").performClick()
        onNodeWithContentDescription("移出队列：推荐1 视频 2").assertIsDisplayed()
        onNodeWithText("收起目录").performClick()
        onNodeWithText("片流目录").assertDoesNotExist()
        onNodeWithText("目录  2 / 36").performClick()
        onNodeWithText("推荐1 视频 5").performClick()
        waitForIdle()
        onNodeWithText("1.5×").assertIsDisplayed()
        onNode(hasContentDescription("评论") and hasText("—")).assertIsDisplayed()
        runOnIdle { width = 720 }
        onNodeWithText("片流目录").assertDoesNotExist()
        onNodeWithText("目录  5 / 36").performClick()
        onNodeWithContentDescription("关闭目录").performClick()
        onNodeWithText("完整播放").performClick()
        assertEquals(vm.feed.items[4], opened)
        runOnIdle { width = 1000 }
        onNodeWithText("片流目录").assertIsDisplayed()
        assertEquals(listOf(vm.feed.items[1]), vm.queue.items)
    }

    @Test
    fun discussionFiltersAndDraftsStaySpecificToCreatorVideoAndRecipient() {
        val comment = Comment(8L, "星空", "", "MV 幕后", 3, "", 0, mid = 77)
        val filter = FeedCommentFilter("星空 mv", authorOnly = true)
        assertTrue(filter.matches(comment, 77))
        assertFalse(filter.matches(comment, 0))
        assertTrue(filter.matches(comment.copy(up = true), 0))
        assertFalse(filter.copy(pictures = true).matches(comment, 77))
        val drafts = FeedDrafts()
        drafts["BV1" to 0L] = "评论"
        drafts["BV1" to 8L] = "回复"
        assertEquals("", drafts["BV2" to 8L])
        drafts["BV1" to 8L] = ""
        assertEquals("评论", drafts["BV1" to 0L])
    }

    @Test
    fun selectionOrderFollowsSortingAndSurvivesSwitchToPhoneWidth() = runComposeUiTest {
        val vm = HomeViewModel(HomeFixture())
        var width by mutableIntStateOf(910)
        var played = emptyList<VideoItem>()
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                Box(Modifier.size(width.dp, 640.dp)) {
                    ProvideWindowForm {
                        HomeBrowse(vm, rememberSaveableStateHolder(), emptyList(), false, true,
                            {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, { played = it })
                    }
                }
            }
        }
        onNodeWithText("选片").performClick()
        onNodeWithText("播放顺序").assertIsDisplayed()
        onNodeWithText("批量加入").performClick()
        onNodeWithText("加入前 5 条未选视频").performClick()
        onNodeWithText("已选 5 条").assertIsDisplayed()
        val gridItem = hasAnyAncestor(hasTestTag("home-grid")) and hasText("推荐1 视频 1")
        onNode(gridItem).assert(hasText("1"))
        onNodeWithContentDescription("调整播放顺序").performClick()
        onNodeWithText("倒序排列").performClick()
        onNode(gridItem).assert(hasText("5"))
        runOnIdle { width = 340 }
        onNodeWithText("播放顺序").assertDoesNotExist()
        onNodeWithContentDescription("编排").assertIsDisplayed()
        onNodeWithText("连播").assertIsDisplayed().performClick()
        assertEquals(vm.feed.items.take(5).reversed(), played)
    }
}
