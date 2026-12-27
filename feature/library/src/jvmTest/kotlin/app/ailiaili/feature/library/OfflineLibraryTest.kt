package app.ailiaili.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.VideoItem
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class OfflineLibraryTest {
    private val videos = (1L..30L).map { cid ->
        OfflineVideo(
            CacheEntry("BVone", "旅行 · P$cid 城市", "", "file-$cid", null, 80, cid,
                storedAtMs = 100 - cid, storedBytes = 1024 * cid, durationMs = 100_000),
            when (cid) {
                1L -> PlaybackMark(21_000, 1)
                2L, 3L -> PlaybackMark(93_000, 2)
                else -> null
            },
        )
    }
    private val tasks = (1L..20L).map {
        DownloadTask(DownloadRequest("BVone", it + 2, "任务$it", "", 80), DownloadPhase.Queued)
    }

    @Test
    fun filtersRespectPlaybackThresholdAndMatchWordsAcrossPartAndBvid() {
        val results = offlineResults(videos, "bvONE  城市", OfflineFilter.Finished, OfflineOrder.Largest)
        assertEquals(listOf(3L, 2L), results.map { it.entry.cid })
        assertEquals("5 KB", formatBytes(results.map { it.entry }.totalBytes()))
        val watching = offlineResults(videos, "旅行", OfflineFilter.Watching, OfflineOrder.Shortest)
        assertEquals(79_000L, watching.single().remaining)
        assertTrue(offlineResults(videos, "p23", OfflineFilter.All, OfflineOrder.Title).single().entry.cid == 23L)
        assertFalse(OfflineVideo(videos.first().entry.copy(durationMs = 0), PlaybackMark(80_000, 0)).finished)
    }

    @Test
    fun independentPanesAndFilteredDeletionExcludeQueuedParts() = runComposeUiTest {
        var deleted = emptyList<CacheEntry>()
        val queue = mutableStateOf(tasks)
        setContent {
            MaterialTheme {
                Box(Modifier.size(990.dp, 640.dp)) {
                    OfflinePage(videos, queue, DownloadNetwork.Offline, false, 0, false, null, false, true,
                        {}, {}, {}, {}, onDelete = { deleted = it })
                }
            }
        }
        onNodeWithTag("download-tasks").performScrollToIndex(20)
        onNodeWithText("任务20").assertIsDisplayed()
        onNodeWithText("旅行 · P1 城市").assertIsDisplayed()
        onNodeWithTag("offline-videos").performScrollToIndex(29)
        onNodeWithText("任务20").assertIsDisplayed()
        onNode(hasText("已看完") and hasClickAction() and hasAnyAncestor(hasTestTag("offline-videos")).not()).performClick()
        onNodeWithText("管理缓存").performClick()
        onNodeWithText("全选").performClick()
        onNodeWithText("已选 1 项").assertIsDisplayed()
        onNodeWithText("删除").performClick()
        onNodeWithText("取消").performClick()
        assertTrue(deleted.isEmpty())
        onNodeWithText("删除").performClick()
        onNodeWithText("确认删除").performClick()
        assertEquals(listOf(2L), deleted.map { it.cid })
        queue.value = emptyList()
        onNodeWithTag("offline-queue").assertDoesNotExist()
    }

    @Test
    fun failedExportKeepsPlaybackAndDirectorySelectionAvailable() = runComposeUiTest {
        val entry = videos.first().entry
        val request = DownloadRequest(entry.bvid, entry.cid, entry.title, "", 80, destination = "content://folder")
        val failed = DownloadTask(request, DownloadPhase.Failed, savedVideoPath = entry.videoPath, exportPending = true)
        val queue = mutableStateOf(listOf(failed))
        var played: CacheEntry? = null
        setContent {
            MaterialTheme {
                Box(Modifier.size(380.dp, 720.dp)) {
                    OfflinePage(videos, queue, DownloadNetwork.Offline, true, 0, false, null, false, true,
                        {}, {}, {}, { played = it }, onDelete = {})
                }
            }
        }
        onNodeWithText("已缓存，导出未完成").assertIsDisplayed()
        onNodeWithText("重试导出").assertHasClickAction()
        onNodeWithText("另选目录").assertHasClickAction()
        onNodeWithText("播放已缓存视频").performClick()
        assertEquals(entry, played)
    }

    @Test
    fun phoneKeepsQueryWhenShowingTasksAndPlaysTheChosenPart() = runComposeUiTest {
        var played: CacheEntry? = null
        val queue = mutableStateOf(tasks)
        setContent {
            MaterialTheme {
                Box(Modifier.size(360.dp, 650.dp)) {
                    OfflinePage(videos, queue, DownloadNetwork.Available, false, 0, false, null, false, true,
                        {}, {}, {}, { played = it }, onDelete = {})
                }
            }
        }
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索离线缓存"))).performTextInput("P23")
        onNodeWithText("下载任务 · 20").performClick()
        onNodeWithTag("download-tasks").assertIsDisplayed()
        onNodeWithText("已缓存").performClick()
        onNodeWithText("旅行 · P1 城市").assertDoesNotExist()
        onNodeWithText("旅行 · P23 城市").performClick()
        assertEquals(23L, played?.cid)
    }

    @Test
    fun emptyLibraryOpensTheDownloadPickerWithTheUnfinishedPart() = runComposeUiTest {
        val video = VideoItem(bvid = "BV1xx411c7mD", cid = 123, title = "傍晚")
        val unfinished = ResumePlayback(video, "第二段", 0, 15_000, 90_000)
        val queue = mutableStateOf(emptyList<DownloadTask>())
        var seed: VideoItem? = null
        setContent {
            MaterialTheme {
                Box(Modifier.size(375.dp, 620.dp)) {
                    OfflinePage(emptyList(), queue, DownloadNetwork.Available, false, 0, false, null, false, true,
                        {}, {}, { seed = it }, {}, listOf(unfinished), onDelete = {})
                }
            }
        }
        onNodeWithText("傍晚").performClick()
        assertEquals(video, seed)
        onNodeWithText("新建下载").performClick()
        assertNull(seed)
    }
}
