package app.ailiaili.core.designsystem

import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.VideoItem
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BrowseListsTest {
    @Test
    fun mousePressPreparesOneVideoAndOnlyReleaseOpensIt() = runComposeUiTest {
        val events = mutableListOf<String>()
        val item = VideoItem(bvid = "BV1", cid = 123, title = "测试视频")
        val prepare: (VideoItem) -> Unit = { events += "prepare-${it.cid}" }
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                CompositionLocalProvider(LocalVideoPress provides prepare) {
                    VideoCard(item, { events += "play-${it.cid}" }, {}, Modifier.size(320.dp, 300.dp).testTag("card"))
                }
            }
        }
        val card = onNodeWithTag("card")
        mainClock.autoAdvance = false
        card.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(32)
        assertEquals(emptyList(), events)
        card.performMouseInput { press() }
        mainClock.advanceTimeBy(80)
        assertEquals(listOf("prepare-123"), events)
        card.performMouseInput { release() }
        mainClock.advanceTimeBy(64)
        assertEquals(listOf("prepare-123", "play-123"), events)
    }

    @Test
    fun stationaryGridPreparesVisibleVideosWithoutHoverAndStopsOnSelection() = runComposeUiTest {
        val events = mutableListOf<List<Long>>()
        var selecting by mutableStateOf(false)
        val stage: suspend (List<VideoItem>) -> Unit = { videos ->
            events += videos.map { it.cid }
            try {
                kotlinx.coroutines.awaitCancellation()
            } finally {
                events.add(emptyList())
            }
        }
        val videos = List(12) { VideoItem(bvid = "BV$it", cid = it.toLong(), title = "视频 $it") }
        mainClock.autoAdvance = false
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                val actual = LocalWindowInfo.current
                val window = androidx.compose.runtime.remember(actual) {
                    object : WindowInfo by actual {
                        override val isWindowFocused = true
                    }
                }
                CompositionLocalProvider(LocalVisibleVideos provides stage, LocalWindowInfo provides window) {
                    VideoGrid(videos, {}, {}, Modifier.size(800.dp, 680.dp),
                        selection = if (selecting) emptySet() else null, header = { Box(Modifier.height(16.dp)) })
                }
            }
        }
        mainClock.advanceTimeBy(120)
        assertEquals(emptyList(), events)
        mainClock.advanceTimeBy(500)
        val prepared = events.single()
        kotlin.test.assertTrue(prepared.size in 3..6)
        assertEquals((1L..prepared.size.toLong()).toList(), prepared)
        selecting = true
        mainClock.advanceTimeBy(500)
        assertEquals(listOf(prepared, emptyList()), events)
    }

    @Test
    fun videoMetadataFollowsTheActualColumnWidthAcrossResizes() = runComposeUiTest {
        var width by mutableStateOf(700.dp)
        val videos = List(2) { VideoItem(bvid = "BV$it", title = "视频 $it", viewCount = 425, danmakuCount = 8) }
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                CompositionLocalProvider(LocalWindowForm provides WindowForm.from(1024.dp, 800.dp)) {
                    VideoGrid(videos, {}, {}, Modifier.size(width, 480.dp))
                }
            }
        }
        onAllNodesWithText("425 播放").assertCountEquals(2)
        runOnIdle { width = 708.dp }
        onAllNodesWithText("425 播放 · 8 弹幕").assertCountEquals(2)
        runOnIdle { width = 700.dp }
        onAllNodesWithText("425 播放").assertCountEquals(2)
    }

    @Test
    fun shortListPullRefreshesOnce() = checkPull(grid = false)

    @Test
    fun scrollableGridPullRefreshesOnce() = checkPull(grid = true)

    private fun checkPull(grid: Boolean) = runComposeUiTest {
        var calls = 0
        var busy by mutableStateOf(false)
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                BiliRefreshBox(busy, { calls++; busy = true }, Modifier.size(360.dp, 640.dp).testTag("feed")) {
                    if (grid) StageLazyGrid(GridCells.Fixed(2), Modifier.fillMaxSize()) {
                        items(60) { Box(stageGridItem().height(88.dp)) }
                    } else StageLazyColumn(Modifier.fillMaxSize()) {
                        item { Box(Modifier.height(88.dp)) }
                    }
                }
            }
        }
        val feed = onNodeWithTag("feed")
        mainClock.autoAdvance = false
        feed.performTouchInput {
            down(Offset(center.x, 12f))
            moveTo(Offset(center.x, 64f), 60)
        }
        mainClock.advanceTimeBy(100)
        assertEquals(0, calls)
        feed.performTouchInput { moveTo(Offset(center.x, height * .91f), 160) }
        mainClock.advanceTimeBy(200)
        assertEquals(1, calls)
        feed.performTouchInput { up() }
        mainClock.advanceTimeBy(400)
        assertEquals(1, calls)
        busy = false
        mainClock.autoAdvance = true
        waitForIdle()
    }
}
