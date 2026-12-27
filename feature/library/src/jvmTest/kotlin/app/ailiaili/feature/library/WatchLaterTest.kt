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
import app.ailiaili.core.model.VideoItem
import java.nio.file.Files
import java.time.LocalTime
import kotlin.test.*
import kotlinx.coroutines.*

@OptIn(ExperimentalTestApi::class)
class WatchLaterTest {
    private val first = VideoItem("BVone", 1, 91, "沿海骑行", author = "旅行日记", durationSec = 1800, historyProgressSec = 1500)
    private val next = VideoItem("BVtwo", 2, 92, "海岸线", durationSec = 300, historyProgressSec = 0)
    private val done = VideoItem("BVthree", 3, 93, "片尾", durationSec = 600, historyProgressSec = -1)
    private val pinned = done.copy(bvid = "BVfour", aid = 4, title = "保留")
    private val all = listOf(first, next, done, pinned)

    @Test
    fun resumeSpeedAndTransitionCostsApplyToEveryPlannedPart() {
        val mix = WatchMix(minutes = 10)
        val normal = mix.build(all, all, 1f, true)
        assertEquals(listOf(first), normal.videos)
        assertEquals(300, normal.seconds)
        val quick = mix.build(all, all, 2f, true)
        assertEquals(listOf(first, next), quick.videos)
        assertEquals(305, quick.seconds)
        assertEquals(600, mix.build(all, all, 1f, false).seconds)
        assertEquals(1800, first.copy(cid = 0).watchSeconds(1f))
        assertEquals(600, done.watchSeconds(1f))
        assertEquals(listOf(first), watchPlan(listOf(first, first), 10, emptySet()))
    }

    @Test
    fun manualChoicesSurviveSearchReorderingAndOvertime() {
        val mix = WatchMix(10).toggle(next.stableKey)
        assertEquals(listOf(next, first), mix.build(all, listOf(first), 1f, false).videos)
        assertEquals(listOf(next), mix.exclude(first.stableKey).build(all, all, 1f, false).videos)
        assertEquals(listOf(next), mix.copy(fill = false).build(all, all, 1f, false).videos)
        val over = mix.toggle(done.stableKey).build(all, all, 1f, true)
        assertEquals(listOf(next, done), over.videos)
        assertEquals(-305, over.remaining)
        assertTrue(mix.copy(fill = false).build(listOf(first), listOf(first), 1f, false).videos.isEmpty())
    }

    @Test
    fun durationAndClockInputsHavePredictableBoundsAcrossMidnight() {
        val now = LocalTime.of(23, 49, 30)
        assertEquals(20, timeBudget("0：10", now))
        assertEquals(180, timeBudget("180", now))
        for (invalid in listOf("0", "181", "24:01", "12:60", "12:00", "23:50", "23:49", "3:3")) {
            assertNull(timeBudget(invalid, now), invalid)
        }
    }

    @Test
    fun mixedSearchAndRemainingSortRespectProgressPinsAndParts() {
        val unknown = done.copy(bvid = "BVother", durationSec = 0, historyProgressSec = null)
        val rows = listOf(next, unknown, first, done)
        assertEquals(first, laterResults(rows, "旅行  BVONE 沿海", WatchStage.Started, LaterOrder.Short, emptyList()).single())
        assertEquals(unknown, laterResults(rows, "", WatchStage.All, LaterOrder.Short, emptyList()).last())
        assertEquals(done, laterResults(rows, "", WatchStage.All, LaterOrder.Recent, listOf(done.bvid)).first())
        val mark = ResumePlayback(first, "P1", 0, 1655000, 1800000)
        val updated = laterProgress(listOf(first, first.copy(cid = 4)), listOf(mark))
        assertEquals(listOf(1655, 1500), updated.map { it.historyProgressSec })
    }

    @Test
    fun offlineAppendKeepsTheOriginalPlanAndPersistsPriority() = runBlocking {
        val folder = Files.createTempDirectory("later-store").toFile()
        try {
            val file = AppFile(folder.resolve("data.json").absolutePath)
            val library = PersonalLibrary(file)
            assertTrue(library.savePlan(OfflinePlan(50, listOf(first))))
            assertTrue(library.pinWatchLater(listOf(next.bvid), true))
            assertEquals(1, library.appendToPlan(listOf(next, first, next, done.copy(cid = 0))).getOrThrow())
            val reloaded = PersonalLibrary(file)
            assertEquals(listOf(next.bvid), reloaded.watchLaterPins.value)
            assertEquals(listOf(first.bvid, next.bvid), reloaded.offlinePlan.value.items.map { it.bvid })
            assertEquals(50, reloaded.offlinePlan.value.minutes)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun cleanupKeepsFailedRemovals() = runBlocking {
        withContext(Dispatchers.Main) {
            val vm = ListViewModel { Result.success(all) }
            yield()
            vm.removeBatch(listOf(first, next)) {
                if (it == next) Result.failure(IllegalStateException("failure")) else Result.success(Unit)
            }
            yield()
            assertFalse(vm.removing)
            assertEquals(all.drop(1), vm.items)
        }
    }

    @Test
    fun narrowQueueAndCleanupRequireExplicitActions() = runComposeUiTest {
        val vm = ListViewModel { Result.success(all) }
        var played = emptyList<VideoItem>()
        var removed = emptyList<VideoItem>()
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, 700.dp)) {
                    LaterPage(vm, all, listOf(pinned.stableKey), 1f, true, true,
                        {}, {}, {}, { played = it }, {}, {}, { _, _ -> }, {}, { removed = it }, { error("Unexpected clear") })
                }
            }
        }
        onNodeWithText("整理已看完 · 1").performClick()
        onNodeWithText("确认移出").performClick()
        runOnIdle { assertEquals(listOf(done), removed) }
        onNodeWithContentDescription("加入这次看 · 海岸线").performClick()
        onNodeWithText("这次看").performClick()
        onNodeWithText("播放片单").assertIsDisplayed().performClick()
        runOnIdle { assertEquals(listOf(next, first), played) }
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索稍后再看"))).performTextInput("BVone 旅行")
        onNodeWithText("播放结果 · 1").performClick()
        runOnIdle { assertEquals(listOf(first), played) }
    }

    @Test
    fun previewDoesNotAddUntilConfirmedAndEditingInvalidatesThePreview() = runComposeUiTest {
        var added = emptyList<VideoItem>()
        setContent {
            MaterialTheme {
                WatchLaterAdd(listOf(next), { if (it == first.bvid) first else next },
                    { added = added + it; Result.success(Unit) }, {}, {})
            }
        }
        onNode(hasSetTextAction()).performTextInput(next.bvid)
        onNodeWithText("预览视频").performClick()
        onNode(hasClickAction() and hasAnyDescendant(hasText("确认添加"))).assertIsNotEnabled()
        onNode(hasSetTextAction()).performTextReplacement(first.bvid)
        onNodeWithText("预览视频").performClick()
        runOnIdle { assertTrue(added.isEmpty()) }
        onNodeWithText("确认添加").performClick()
        runOnIdle { assertEquals(listOf(first), added) }
    }
}
