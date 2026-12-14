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
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.VideoItem
import java.nio.file.Files
import kotlin.test.*
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class OfflinePlanTest {
    private fun row(cid: Long, seconds: Int, position: Long = 0) = PlanVideo(
        VideoItem("BVdemo", cid = cid, title = "片段$cid", durationSec = seconds), position = position,
    )

    private val fixed = row(1, 310, 60_000)
    private val choices = listOf(fixed, row(2, 270), row(3, 200), row(4, 150), row(5, 350, 349_000))
    private val cache = CacheEntry("BVdemo", "片段3", "", "/three", null, 80, cid = 3)

    @Test
    fun fillUsesRemainingTimeAndPreservesPartsWithoutRepeatingWatchedVideos() {
        assertEquals(listOf(3L, 4L), fillOfflinePlan(listOf(fixed), choices, 10).map { it.cid })
        assertTrue(fillOfflinePlan(listOf(fixed), choices, 4).isEmpty())
        assertTrue(fillOfflinePlan(listOf(row(1, 0)), choices, 10).isEmpty())
        val cached = row(3, 200).copy(file = cache)
        assertEquals(listOf(cached.video), fillOfflinePlan(emptyList(), listOf(row(2, 200), cached), 4))
        assertEquals(listOf(cached.video), fillOfflinePlan(emptyList(), listOf(cached, cached), 8))
    }

    @Test
    fun requestOnlyMissingPartsWithTheChosenOptions() {
        val rows = listOf(fixed, fixed, row(2, 20).copy(phase = DownloadPhase.Paused),
            row(3, 200).copy(file = cache), row(4, 20).copy(phase = DownloadPhase.Failed))
        assertEquals(listOf(DownloadRequest("BVdemo", 1, "片段1", "", 64, destination = "/folder",
            includeSubtitles = true)), offlineRequests(rows, 64, "/folder", false, true))
    }

    @Test
    fun savedOrderSurvivesOtherLibraryChangesAndInvalidInput() = runBlocking {
        val root = Files.createTempDirectory("offline-plan").toFile()
        try {
            val file = AppFile(root.resolve("library.json").absolutePath)
            val store = PersonalLibrary(file)
            val plan = OfflinePlan(57, choices.reversed().map { it.video })
            assertTrue(store.savePlan(plan.copy(items = plan.items + fixed.video)))
            assertTrue(store.pinFolder(3, true))
            assertFalse(store.savePlan(plan.copy(minutes = 0)))
            val loaded = PersonalLibrary(file)
            assertEquals(plan, loaded.offlinePlan.value)
            assertEquals(listOf(3L), loaded.pinnedFolders.value)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun timeControlTracksTheBudgetAcrossPresetsAndCompactEditing() = runComposeUiTest {
        val video = row(1, 45 * 60)
        var plan by mutableStateOf(OfflinePlan(90, listOf(video.video)))
        var height by mutableStateOf(660)
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, height.dp)) {
                    OfflinePlanner(plan, listOf(video), listOf(listOf(video), emptyList(), emptyList()),
                        0, true, false, true, false, null, true,
                        {}, { plan = it }, {}, {}, {}, {}, {}, {})
                }
            }
        }
        onNodeWithText("还可选 45:00").assertExists()
        onNodeWithTag("trip-time-progress").assertRangeInfoEquals(
            androidx.compose.ui.semantics.ProgressBarRangeInfo(.5f, 0f..1f))
        onNodeWithText("45 分钟").performClick()
        onNodeWithText("刚好排满").assertExists()
        onNodeWithText("20 分钟").performClick()
        onNodeWithText("超出 25:00").assertExists()
        runOnIdle { height = 510 }
        onNodeWithText("20 分钟").performClick()
        onNodeWithText("90 分钟").performClick()
        onNodeWithText("确定").performClick()
        onNodeWithText("还可选 45:00").assertExists()
    }

    @Test
    fun narrowPlannerOpensResultsAndSupportsReorderingUndoAndLocalOnlyPlayback() = runComposeUiTest {
        var plan by mutableStateOf(OfflinePlan(10, listOf(fixed.video)))
        val rows = choices.map { if (it.video.cid == 3L) it.copy(file = cache) else it }
        var played = emptyList<CacheEntry>()
        setContent {
            MaterialTheme {
                Box(Modifier.size(375.dp, 710.dp)) {
                    OfflinePlanner(plan, plan.items.map { item -> rows.first { it.key == item.partKey } },
                        listOf(rows, emptyList(), emptyList()), 0, true, false, true, false, null, true,
                        {}, { plan = it }, {}, {}, {}, {}, {}, { played = it })
                }
            }
        }
        onNodeWithText("按剩余时间补齐").performClick()
        onNodeWithContentDescription("上移第 2 条").performClick()
        onNodeWithText("清空").performClick()
        onNodeWithText("撤销").performClick()
        onNodeWithText("播放已就绪").performClick()
        runOnIdle {
            assertEquals(listOf(3L, 1L, 4L), plan.items.map { it.cid })
            assertEquals(listOf(cache), played)
        }
    }
}
