package app.ailiaili.feature.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.QualityChange
import app.ailiaili.core.model.StreamSelection
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class PlaybackReportTest {
    private val info = PlayInfo("private-video", "private-audio", listOf("private-backup"), 180000,
        emptyList(), 80, 1920, 1080, 30280, videoCodecs = "hvc1.1.6.L150.90", audioCodecs = "mp4a.40.2")

    @Test
    fun reportHandlesSparseSourcesAndStaleBufferData() {
        val local = CacheEntry("BV1", "private-title", "", "private-path", null, 64, storedBytes = 1048576)
        val cached = playbackFacts(info, local, false, true, null).toMap()
        assertEquals("1.0 MiB", cached["占用空间"])
        assertFalse(cached.containsKey("视频编码"))
        assertFalse(cached.toString().contains("private"))
        val live = playbackFacts(info, null, true, false, "原画").toMap()
        assertEquals("原画", live["直播画质"])
        assertFalse(live.containsKey("分辨率"))
        assertNull(PlaybackSnapshot("播放中", 60000, 180000, 59000, 1f).ahead)
        assertNull(PlaybackSnapshot("直播中", 60000, 0, null, 1f).remaining)
        assertEquals(0L, PlaybackSnapshot("已播完", 181000, 180000, 190000, 1f).ahead)
    }

    @Test
    fun qualityFactsAvoidPrivateDataAndSpeculation() {
        val lower = info.copy(actualQn = 64, selection = StreamSelection(80, QualityChange.Missing),
            requestMs = 37, videoCodecs = "avc1.private/secret", audioCodecs = "https://private")
        val facts = playbackFacts(lower, null, false, true, null).toMap()
        assertEquals("1080P", facts["请求画质"])
        assertEquals("720P", facts["实际画质"])
        assertEquals("37 ms", facts["取流耗时"])
        assertContains(facts.getValue("选流说明"), "未返回 1080P")
        assertFalse(facts.toString().contains("会员"))
        assertFalse(facts.toString().contains("private"))
        val unknown = lower.copy(selection = StreamSelection(80, QualityChange.Unknown))
        assertContains(playbackFacts(unknown, null, false, false, null).toString(), "原因未知")
    }

    @Test
    fun reportCopiesCurrentPlaybackWithoutMediaUrls() = runComposeUiTest {
        var snapshot by mutableStateOf(PlaybackSnapshot("播放中", 0, 180000, null, 1f))
        var copied = ""
        var closed = false
        setContent {
            MaterialTheme {
                PlaybackReport(snapshot, playbackFacts(info, null, false, false, null), false, { copied = it }, { closed = true })
            }
        }
        runOnIdle { snapshot = PlaybackSnapshot("播放中", 60000, 180000, 72000, 2f) }
        onNodeWithText("还需 1:00").assertIsDisplayed()
        onNodeWithContentDescription("复制播放信息").performClick()
        runOnIdle {
            assertContains(copied, "1:00 / 3:00")
            assertContains(copied, "已缓冲 0:12")
            assertContains(copied, "HEVC")
            assertContains(copied, "mp4a.40.2")
            assertFalse(copied.contains("private"))
            assertFalse(closed)
        }
        onNodeWithContentDescription("关闭播放信息").performClick()
        runOnIdle { assertTrue(closed) }
    }
}
