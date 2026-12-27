package app.ailiaili.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.model.HistoryPage
import app.ailiaili.core.model.VideoItem
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.*
import kotlinx.coroutines.*

@OptIn(ExperimentalTestApi::class)
class HistoryTest {
    private val today = LocalDate.now()
    private val time = today.atTime(10, 30).atZone(ZoneId.systemDefault()).toEpochSecond()
    private val first = VideoItem("BVfirst", 1, 101, "夜里散步", author = "小明", pubdate = time,
        durationSec = 1200, historyProgressSec = 600)
    private val second = first.copy(bvid = "BVnext", aid = 2, cid = 222, title = "去海边", historyProgressSec = -1)
    private val third = first.copy(bvid = "BVlast", aid = 3, cid = 33, title = "散步回家", pubdate = time - 86400,
        historyProgressSec = 20)
    private val mark = ResumePlayback(first, "第二集", 0, 650500, 1200000)
    private val note = TimeNote(mark, "桥下的猫")
    private val videos = listOf(first, second, third)
    private val entries = historyEntries(videos, listOf(note), emptyList()) { 0 }
    private val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
        _, method, _ -> error(method.name)
    } as BiliRepository

    @Test
    fun filterDatesWordsProgressAndNotesByExactPart() {
        val found = historyResults(entries, "小明  bvFIRST  桥下", today.toString(), HistoryFilter.Short, false)
        assertEquals(listOf(first), found.shown.map { it.video })
        assertEquals(1, found.days[today.toString()])
        assertEquals(1, found.counts[HistoryFilter.Noted])
        val all = historyResults(entries, "", "", HistoryFilter.All, false)
        assertEquals(2, all.counts[HistoryFilter.Watching])
        assertEquals(1, all.counts[HistoryFilter.Finished])
        assertEquals(1, all.counts[HistoryFilter.Short])
        assertEquals(0L, entries[1].startMs)
        val other = historyEntries(listOf(first.copy(cid = 99)), listOf(note), listOf(mark)) { Long.MAX_VALUE }.single()
        assertTrue(other.notes.isEmpty())
        assertEquals(600000L, other.startMs)
        assertEquals(entries, historyWindow(entries, second.stableKey))
    }

    @Test
    fun preferTheNewerPositionAndAvoidGuessingForAnUnknownPart() {
        fun start(video: VideoItem, at: Long) = historyEntries(listOf(video), emptyList(), listOf(mark)) { at }.single().startMs
        assertEquals(650500L, start(first, time * 1000 + 20))
        assertEquals(600000L, start(first, time * 1000 - 20))
        assertNull(start(first.copy(cid = 0), time * 1000 + 20))
        val live = HistoryEntry(VideoItem(roomId = 711, durationText = "直播中"), emptyList())
        val match = historyResults(listOf(live), "711", "", HistoryFilter.Live, true)
        assertEquals(listOf(live), match.shown)
        assertEquals(setOf(HistoryFilter.All, HistoryFilter.Live), match.counts.keys)
    }

    @Test
    fun deletingBeforePageBoundaryDoesNotLoseTheNextRow() = runBlocking {
        val data = (1L..64L).map { first.copy(bvid = "BV$it", aid = it) }.toMutableList()
        val repo = object : BiliRepository by unsupported {
            override suspend fun history(page: Int) = Result.success(HistoryPage(data.drop((page - 1) * 30).take(30), data.size > page * 30))
            override suspend fun deleteHistory(id: Long, live: Boolean): Result<Unit> {
                data.removeAll { it.aid == id }
                return Result.success(Unit)
            }
        }
        withContext(Dispatchers.Main) {
            val vm = HistoryViewModel(false, repo)
            vm.onEnter()
            yield()
            vm.delete(vm.items.take(2))
            yield()
            repeat(3) { vm.loadMore(); yield() }
            assertEquals(data, vm.items)
            assertFalse(vm.hasMore)
        }
    }

    @Test
    fun returningFromPlaybackRefreshesProgressWithoutDroppingOlderPages() = runBlocking {
        val repo = object : BiliRepository by unsupported {
            var visits = 0
            override suspend fun history(page: Int): Result<HistoryPage> {
                if (page == 1) {
                    visits++
                    return Result.success(HistoryPage(listOf(first.copy(historyProgressSec = visits * 30), second), true))
                }
                return Result.success(HistoryPage(listOf(third), false))
            }
        }
        withContext(Dispatchers.Main) {
            val vm = HistoryViewModel(false, repo)
            vm.onEnter()
            yield()
            vm.loadMore()
            yield()
            vm.onEnter(1)
            yield()
            assertEquals(listOf(first.copy(historyProgressSec = 60), second, third), vm.items)
            assertFalse(vm.hasMore)
        }
    }

    @Test
    fun searchPausesAfterThreeExtraPagesUntilRequested() = runComposeUiTest {
        val pages = mutableListOf<Int>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun history(page: Int): Result<HistoryPage> {
                pages += page
                val items = (1..15).map { index ->
                    first.copy(bvid = "BV$page-$index", title = if (page == 5 && index == 1) "找到了目标" else "视频$page-$index")
                }
                return Result.success(HistoryPage(items, page < 5))
            }
        }
        val vm = HistoryViewModel(false, repo)
        setContent {
            LaunchedEffect(Unit) { vm.onEnter() }
            MaterialTheme {
                Box(Modifier.size(375.dp, 710.dp)) {
                    val rows = vm.items.map { HistoryEntry(it, emptyList()) }
                    HistoryBrowser(vm, rows, false, true, {}, {}, { _, _ -> }, {}, {}, {})
                }
            }
        }
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索观看记录"))).performTextInput("找到了")
        mainClock.advanceTimeBy(2500)
        waitForIdle()
        onNodeWithText("继续向前查找").assertExists()
        runOnIdle { assertEquals(listOf(1, 2, 3, 4), pages) }
        onNodeWithText("继续向前查找").performClick()
        onNodeWithText("找到了目标").assertExists()
        runOnIdle { assertEquals(listOf(1, 2, 3, 4, 5), pages) }
    }

    @Test
    fun changingAccountStopsBatchRemoval() = runBlocking {
        var current = true
        val calls = mutableListOf<Long>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun history(page: Int) = Result.success(HistoryPage(videos, false))
            override suspend fun deleteHistory(id: Long, live: Boolean): Result<Unit> {
                calls.add(id)
                current = false
                return Result.success(Unit)
            }
        }
        withContext(Dispatchers.Main) {
            val vm = HistoryViewModel(false, repo) { current }
            vm.onEnter()
            yield()
            vm.delete(videos)
            yield()
            assertEquals(listOf(first.aid), calls)
            assertEquals(videos.drop(1), vm.items)
        }
    }

    @Test
    fun neighborsIgnoreTheSearchAndCancelKeepsTheSearchAndSelection() = runComposeUiTest {
        var width by mutableStateOf(936)
        val repo = object : BiliRepository by unsupported {
            override suspend fun history(page: Int) = Result.success(HistoryPage(videos, false))
        }
        val vm = HistoryViewModel(false, repo)
        var opened: Pair<VideoItem, Long?>? = null
        var timestamp: ResumePlayback? = null
        setContent {
            LaunchedEffect(Unit) { vm.onEnter() }
            MaterialTheme {
                Box(Modifier.size(width.dp, 720.dp)) {
                    HistoryBrowser(vm, entries, false, true, {}, {}, { item, start -> opened = item to start },
                        { timestamp = it }, {}, { error("Unexpected clear") })
                }
            }
        }
        onNodeWithText("剩余 10 分钟内").performClick()
        onNodeWithText(second.title).assertDoesNotExist()
        onNodeWithContentDescription("查看时间笔记").performClick()
        onNodeWithText(note.text).performClick()
        runOnIdle { assertEquals(mark, timestamp) }
        onNodeWithText("全部记录").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索观看记录"))).performTextInput("桥下")
        onNodeWithContentDescription("更多操作 · ${first.title}").performClick()
        onNodeWithText("查看前后记录").performClick()
        onNodeWithText(second.title).performClick()
        runOnIdle { assertEquals(second, opened?.first); assertEquals(0L, opened?.second) }
        onNodeWithText(second.title).assertDoesNotExist()
        onNodeWithText(first.title).performClick()
        runOnIdle { assertEquals(600000L, opened?.second); width = 370 }
        onNodeWithContentDescription("观看日历").performClick()
        onNode(hasText("今天") and hasClickAction()).performClick()
        onNodeWithContentDescription("多选").performClick()
        onNodeWithText("全选").performClick()
        onNodeWithText("删除所选 (1)").performClick()
        onNodeWithText("取消").performClick()
        onNodeWithText("删除所选 (1)").assertIsDisplayed()
        runOnIdle { assertEquals(videos, vm.items) }
    }
}
