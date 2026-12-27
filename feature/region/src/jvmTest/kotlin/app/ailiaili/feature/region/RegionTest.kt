package app.ailiaili.feature.region

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.network.RegionFeedDecode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.*

private fun video(n: Int) = VideoItem(
    bvid = "BV$n", title = "视频$n", author = "作者${n / 2}", ownerMid = (n / 2 + 1).toLong(),
    durationSec = n * 60, pubdate = n.toLong(), viewCount = (100 - n).toLong(),
)

private fun page(items: List<VideoItem>) = RegionFeedDecode(true, null, items, false)

@OptIn(ExperimentalTestApi::class)
internal class RegionTest {
    private fun main(block: () -> Unit) = runBlocking { withContext(Dispatchers.Main) { block() } }

    @Test
    fun directoryMatchesAliasesNamesAndIds() {
        assertEquals(1011, findRegions(" ai ").single().tid)
        assertEquals(1005, findRegions("番剧").single().tid)
        assertEquals(1020, findRegions("1020").single().tid)
        assertEquals(30, findRegions(" ").size)
        assertTrue(findRegions("不存在").isEmpty())
    }

    @Test
    fun mixInterleavesTagsAndDeduplicatesWithoutLosingTail() {
        val merged = blendRegions(mapOf(1005 to listOf(video(1), video(2)), 1008 to listOf(video(3), video(1), video(4))))
        assertEquals(listOf("BV1", "BV3", "BV2", "BV4"), merged.map { it.bvid })
        assertEquals(listOf("动画", "游戏", "动画", "游戏"), merged.map { it.reason })
        assertEquals(video(1), blendRegions(mapOf(1005 to listOf(video(1)))).single())
    }

    @Test
    fun termsLengthAndDistinctCreatorsFollowTheSelectedSort() {
        val sample = (1..20).map(::video)
        assertEquals(listOf(video(3)), RegionFilter("作者1  bv3").apply(sample))
        assertEquals(listOf(5,3,1), RegionFilter(length = Length.Short, unique = true, sort = RegionSort.Recent)
            .apply(sample).map { it.pubdate.toInt() })
        assertEquals(listOf(video(20)), RegionFilter(length = Length.Long).apply(sample))
        assertEquals(14, RegionFilter(length = Length.Medium).apply(sample).size)
        assertEquals(video(1), RegionFilter(sort = RegionSort.Views).apply(sample.reversed()).first())
        assertFalse(Length.Short.includes(0))
        assertTrue(Length.Medium.includes(301))
        assertTrue(Length.Medium.includes(1199))
    }

    @Test
    fun deduplicatesWithinAndAcrossPages() {
        val first = RegionPage().accept(1, page((1..19).map(::video) + video(2)))
        assertEquals(19, first.items.size)
        assertEquals(2, first.next)
        val second = first.accept(2, page(listOf(video(19), video(21), video(21))))
        assertEquals(20, second.items.size)
        assertNull(second.next)
    }

    @Test
    fun retryOnlyFailedSourceWithSameCursorAndPreserveSuccessfulFeed() = main {
        val calls = mutableListOf<Pair<Int, Int>>()
        val ids = listOf(1005, 1008)
        var fail = false
        val vm = RegionViewModel { id, number ->
            calls += id to number
            if (id == 1005 && fail) Result.failure(Exception("失败"))
            else Result.success(page((1..20).map { video(number * 20 + it) }))
        }
        vm.open(ids)
        vm.open(ids)
        assertEquals(2, calls.size)
        fail = true
        vm.more(ids)
        assertEquals(20, vm.feeds.getValue(1005).items.size)
        assertEquals(40, vm.feeds.getValue(1008).items.size)
        assertEquals(2, vm.feeds.getValue(1005).retryPage)
        fail = false
        vm.retry(ids)
        assertEquals(5, calls.size)
        assertEquals(1005 to 2, calls.last())
        fail = true
        vm.refresh(ids)
        assertEquals(40, vm.feeds.getValue(1005).items.size)
        assertEquals(1, vm.feeds.getValue(1005).retryPage)
        fail = false
        vm.retry(ids)
        assertEquals(20, vm.feeds.getValue(1005).items.size)
    }

    @Test
    fun staleResultsCannotOverwriteNewerRefreshOrAnotherRegion() = main {
        val old = CompletableDeferred<Result<RegionFeedDecode>>()
        var count = 0
        val vm = RegionViewModel { id, _ ->
            if (++count == 1) old.await() else Result.success(page(listOf(video(id))))
        }
        vm.open(listOf(1005))
        vm.open(listOf(1008))
        vm.refresh(listOf(1005))
        old.complete(Result.success(page(listOf(video(0)))))
        assertEquals(video(1005), vm.feeds.getValue(1005).items.single())
        assertEquals(video(1008), vm.feeds.getValue(1008).items.single())
    }

    @Test
    fun switchingRestoresScrollAndFilterAndQueuesOnlyVisibleMatches() = runComposeUiTest {
        val vm = RegionViewModel { id, _ ->
            Result.success(page((1..18).map { video(it).copy(title = "$id 视频$it") }))
        }
        var pins by mutableStateOf(emptyList<Int>())
        var queued = emptyList<VideoItem>()
        var width by mutableIntStateOf(940)
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(width.dp, 590.dp)) {
                    ProvideWindowForm {
                        RegionBrowser(vm, null, pins, { id, add -> pins = if (add) listOf(id) + pins else pins - id },
                            null, {}, {}, { queued = it }, {})
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithContentDescription("列表视图").performClick()
        onNodeWithTag("region-list").performScrollToIndex(12)
        onNodeWithText("游戏").performClick()
        onNodeWithText("1008 视频1").assertIsDisplayed()
        onNodeWithTag("region-1005").performClick()
        onNodeWithText("1005 视频13").assertIsDisplayed()
        onNodeWithContentDescription("筛选分区视频").performClick()
        onNodeWithText("5 分钟内").performClick()
        onNodeWithText("游戏").performClick()
        onNodeWithTag("region-1005").performClick()
        onNodeWithText("连播").performClick()
        assertEquals((1..5).map { "BV$it" }, queued.map { it.bvid })
        onNodeWithContentDescription("置顶动画").performClick()
        onNodeWithContentDescription("置顶游戏").performClick()
        onNodeWithTag("region-0").performClick()
        onNodeWithText("1008 视频1").assertIsDisplayed()
        onNodeWithContentDescription("取消置顶游戏").performClick()
        onNodeWithTag("region-0").assertDoesNotExist()
        width = 350
        waitForIdle()
        onNodeWithContentDescription("切换分区").assertIsDisplayed()
        onNodeWithText("游戏").performClick()
        onNodeWithText("1008 视频1").assertIsDisplayed()
    }

    @Test
    fun emptySearchCanLoadMoreAndSortAcrossPagesWithoutChangingTheSearch() = runComposeUiTest {
        val calls = mutableListOf<Int>()
        val vm = RegionViewModel { _, number ->
            calls += number
            val ids = if (number == 1) 1..20 else 21..23
            Result.success(page(ids.map(::video)))
        }
        var queued = emptyList<VideoItem>()
        var keyword = ""
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#E3EDFF") {
                Box(Modifier.size(390.dp, 710.dp)) {
                    ProvideWindowForm {
                        RegionBrowser(vm, null, emptyList(), { _, _ -> }, null, {}, {},
                            { queued = it }, { keyword = it })
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithContentDescription("筛选分区视频").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找分区视频"))).performTextInput("作者11")
        onNodeWithText("已加载的视频中没有匹配项").assertIsDisplayed()
        onNodeWithText("全站搜").performClick()
        assertEquals("作者11", keyword)
        onNodeWithText("最新").performClick()
        onNodeWithText("再加载一批").performClick()
        onNodeWithContentDescription("连播").performClick()
        assertEquals(listOf("BV23", "BV22"), queued.map { it.bvid })
        assertEquals(listOf(1, 2), calls)
        onNodeWithText("最多播放").performClick()
        onNodeWithContentDescription("连播").performClick()
        assertEquals(listOf("BV22", "BV23"), queued.map { it.bvid })
    }

    @Test
    fun pinningAfterAsyncSaveRevealsNewRowsAndMixAtTheTop() = runComposeUiTest {
        var pending = 0
        var pins by mutableStateOf(emptyList<Int>())
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                RegionDirectory(1005, pins, {}, { id, _ -> pending = id }, Modifier.size(190.dp, 415.dp))
            }
        }
        onNodeWithContentDescription("置顶动画").performClick()
        runOnIdle { pins = listOf(pending) }
        onNodeWithContentDescription("取消置顶动画").assertIsDisplayed()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找分区"))).performTextInput("AI")
        onNodeWithContentDescription("置顶人工智能").performClick()
        runOnIdle { pins = listOf(pending) + pins }
        onNodeWithTag("region-0").assertIsDisplayed()
        onNodeWithContentDescription("取消置顶人工智能").assertIsDisplayed()
        onNodeWithContentDescription("取消置顶动画").assertIsDisplayed()
    }
}
