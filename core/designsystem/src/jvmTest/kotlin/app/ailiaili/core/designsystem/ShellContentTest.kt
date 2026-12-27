package app.ailiaili.core.designsystem

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performClick
import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.VideoItem
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val testChannels = listOf(
    AliChannel("首页", Icons.Filled.Home, Icons.Outlined.Home),
    AliChannel("动态", Icons.Filled.Home, Icons.Outlined.Home),
)

@OptIn(ExperimentalTestApi::class)
class ShellContentTest {
    @Test
    fun messagesKeepTheirBadgeAndIndexAcrossNavigationLayouts() = runComposeUiTest {
        var unread by mutableStateOf(112)
        var chosen by mutableStateOf(0)
        var width by mutableStateOf(1080.dp)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalWindowForm provides WindowForm.from(width, 720.dp),
                    LocalWindowSize provides DpSize(width, 720.dp),
                ) {
                    val channels = testChannels + AliChannel("消息", Icons.Filled.Home, unread = unread)
                    BiliShell(BiliChrome.Axis, channels, chosen, { chosen = it }, {}) {}
                }
            }
        }
        onNode(hasStateDescription("112 条未读")).assertExists()
        onNodeWithText("99+", useUnmergedTree = true).assertExists()
        onNodeWithText("消息").performClick()
        runOnIdle { assertEquals(2, chosen) }
        onNodeWithContentDescription("折叠侧栏").performClick()
        onNodeWithContentDescription("首页").performClick()
        onNode(hasStateDescription("112 条未读")).assertExists()
        onNodeWithContentDescription("消息").performClick()
        runOnIdle {
            assertEquals(2, chosen)
            width = 360.dp
            unread = 4
            chosen = 0
        }
        onNode(hasStateDescription("4 条未读")).assertExists()
        onNodeWithContentDescription("消息").performClick()
        runOnIdle {
            assertEquals(2, chosen)
            unread = 0
        }
        onNode(hasStateDescription("4 条未读")).assertDoesNotExist()
        onNodeWithContentDescription("消息").assertExists()
    }

    @Test
    fun railReservesSpaceAndKeepsThePlayerAtFullWidth() = runComposeUiTest {
        var chosen = -1
        var chrome by mutableStateOf(BiliChrome.Axis)
        val channels = testChannels + listOf("历史", "收藏夹").map {
            AliChannel(it, Icons.Filled.Home, group = ChannelGroup.Library, inDock = false)
        }
        setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalWindowForm provides WindowForm.from(1080.dp, 720.dp),
                    LocalWindowSize provides DpSize(1080.dp, 720.dp),
                ) {
                    BiliShell(
                        chrome = chrome, channels = channels, selected = 0, insetPerPage = true,
                        onSelect = { chosen = it }, onSearch = {},
                        overlay = { Box(Modifier.fillMaxSize().testTag("player")) },
                    ) {
                        BiliShellPage(true) { Box(Modifier.fillMaxSize().testTag("grid")) }
                        BiliShellPage(false) { Box(Modifier.fillMaxSize().testTag("detail")) }
                    }
                }
            }
        }
        fun left(tag: String) = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left
        val expanded = left("grid")
        assertTrue(expanded > left("player"))
        onNodeWithText("历史").performClick()
        runOnIdle { assertEquals(2, chosen) }
        onNodeWithText("收藏夹").performClick()
        runOnIdle { assertEquals(3, chosen) }
        onNodeWithContentDescription("折叠侧栏").performClick()
        waitForIdle()
        assertTrue(left("grid") < expanded)
        assertTrue(left("grid") > left("player"))
        onNodeWithContentDescription("展开侧栏").assertExists()
        val collapsed = left("grid")
        runOnIdle { chrome = BiliChrome.None }
        assertEquals(collapsed, left("grid"))
        assertEquals(left("player"), left("detail"))
    }

    @Test
    fun compactDockCommitsDragOnceAndReselectsTheCurrentDestination() = runComposeUiTest {
        var current by mutableStateOf(0)
        val calls = mutableListOf<Int>()
        val channels = testChannels + AliChannel("我的", Icons.Filled.Home)
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                AliAxisRuler(channels, current, { calls += it; current = it }, Modifier.size(360.dp, 84.dp))
            }
        }
        val home = onNodeWithContentDescription("首页")
        val mine = onNodeWithContentDescription("我的")
        val distance = mine.fetchSemanticsNode().boundsInRoot.center - home.fetchSemanticsNode().boundsInRoot.center
        home.performTouchInput { swipe(center, center + distance, durationMillis = 460) }
        mine.assertIsSelected()
        mine.performTouchInput { click() }
        runOnIdle { assertEquals(listOf(2, 2), calls) }
    }

    @Test
    fun compactMenuKeepsOriginalChannelIndices() = runComposeUiTest {
        var chosen = -1
        val channels = listOf(
            testChannels.first(),
            AliChannel("历史", Icons.Filled.Home, group = ChannelGroup.Library, inDock = false),
            testChannels.last(),
        )
        setContent {
            MaterialTheme {
                BiliShell(BiliChrome.Axis, channels, 0, { chosen = it }, {}) {}
            }
        }
        onNodeWithContentDescription("动态").performClick()
        runOnIdle { assertEquals(2, chosen) }
        onNodeWithContentDescription("更多").performClick()
        waitForIdle()
        onNodeWithText("历史").performClick()
        runOnIdle { assertEquals(1, chosen) }
    }

    @Test
    fun cardMetadataHandlesLiveIncompleteAndCompactItems() {
        val video = VideoItem(viewCount = 425, danmakuCount = 8)
        assertEquals("425 播放 · 8 弹幕", videoCardMetadata(video, true))
        assertEquals("425 播放", videoCardMetadata(video, false))
        assertEquals("425 人气", videoCardMetadata(video.copy(roomId = 42), true))
        assertEquals("", videoCardMetadata(video.copy(statsReady = false), true))
        assertEquals("", videoCardMetadata(VideoItem(), false))
    }

    @Test
    fun axisFadeKeepsTheCanvasOpaque() = runComposeUiTest {
        var selected by mutableStateOf(false)
        setContent {
            Box(Modifier.size(100.dp).background(Color.Black).testTag("canvas")) {
                MaterialTheme(colorScheme = androidx.compose.material3.lightColorScheme(background = Color.White)) {
                    StageNavigation(listOf(selected), {}, { it.toString() }, { StageMotion.Channel }, false) { incoming ->
                        Box(Modifier.fillMaxSize().background(if (incoming) Color.White else Color(0xFFF8F8F8)))
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        runOnUiThread { selected = true }
        mainClock.advanceTimeBy(48)
        val pixels = onNodeWithTag("canvas").captureToImage().toPixelMap()
        assertTrue(pixels[pixels.width / 2, pixels.height / 2].red >= .97f)
    }

    @Test
    fun axisDockOverlaysTheViewportAndLeavesTheLastItemReachable() = runComposeUiTest {
        val scroll = ScrollState(0)
        var pageClicks = 0
        var dockClicks = 0
        setContent {
            MaterialTheme {
                Box(Modifier.size(300.dp, 420.dp).testTag("shell")) {
                    BiliShell(
                        chrome = BiliChrome.Axis,
                        channels = testChannels,
                        selected = 0,
                        onSelect = { dockClicks++ },
                        onSearch = {},
                        content = {
                            Column(
                                Modifier.fillMaxSize().testTag("page").clickable { pageClicks++ }
                                    .verticalScroll(scroll).padding(bottom = shellBottomClearance()),
                            ) {
                                repeat(12) { index ->
                                    Box(Modifier.fillMaxWidth().height(60.dp).testTag("row-$index"))
                                }
                            }
                        },
                    )
                }
            }
        }

        val shell = onNodeWithTag("shell").fetchSemanticsNode().boundsInRoot
        val page = onNodeWithTag("page").fetchSemanticsNode().boundsInRoot
        val dock = onNodeWithContentDescription("动态").fetchSemanticsNode().boundsInRoot
        assertEquals(shell.bottom, page.bottom)
        assertTrue(dock.top < page.bottom)

        onNodeWithTag("page").performTouchInput { click(Offset(2f, height / 2f)) }
        onNodeWithContentDescription("动态").performTouchInput { click() }
        runOnIdle {
            assertEquals(1, pageClicks)
            assertEquals(1, dockClicks)
            scroll.dispatchRawDelta(10_000f)
        }
        assertTrue(onNodeWithTag("row-11", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom <= dock.top)
    }

    @Test
    fun pushedPageComposesWhenAxisDisappears() = runComposeUiTest {
        var chrome by mutableStateOf(BiliChrome.Axis)
        var target by mutableStateOf("home")
        setContent {
            MaterialTheme {
                BiliShell(
                    chrome = chrome,
                    channels = testChannels,
                    selected = 0,
                    onSelect = {},
                    onSearch = {},
                    content = {
                        StageNavigation(listOf(target), {}, { it }, { StageMotion.Channel }, false) { page ->
                            Text("page:$page")
                        }
                    },
                )
            }
        }
        onNodeWithText("page:home").assertExists()
        onNodeWithContentDescription("首页").assertExists()
        runOnUiThread {
            target = "space"
            chrome = BiliChrome.None
        }
        waitForIdle()
        onNodeWithText("page:space").assertExists()
        onNodeWithContentDescription("首页").assertDoesNotExist()
    }

    @Test
    fun pushedPageComposesAfterAxisAlreadyGone() = runComposeUiTest {
        var chrome by mutableStateOf(BiliChrome.Axis)
        var target by mutableStateOf("home")
        setContent {
            MaterialTheme {
                BiliShell(
                    chrome = chrome,
                    channels = testChannels,
                    selected = 0,
                    onSelect = {},
                    onSearch = {},
                    content = {
                        StageNavigation(listOf(target), {}, { it }, { StageMotion.Channel }, false) { page ->
                            Text("page:$page")
                        }
                    },
                )
            }
        }
        onNodeWithText("page:home").assertExists()
        runOnUiThread { chrome = BiliChrome.None }
        waitForIdle()
        runOnUiThread { target = "space" }
        waitForIdle()
        onNodeWithText("page:space").assertExists()
    }

    @Test
    fun overlayKeepsUpdatingAfterAxisDisappears() = runComposeUiTest {
        var chrome by mutableStateOf(BiliChrome.Axis)
        var label by mutableStateOf("a")
        setContent {
            MaterialTheme {
                BiliShell(
                    chrome = chrome,
                    channels = testChannels,
                    selected = 0,
                    onSelect = {},
                    onSearch = {},
                    overlay = { Text("overlay:$label") },
                    content = { Text("page") },
                )
            }
        }
        onNodeWithText("overlay:a").assertExists()
        runOnUiThread { chrome = BiliChrome.None }
        waitForIdle()
        runOnUiThread { label = "b" }
        waitForIdle()
        onNodeWithText("overlay:b").assertExists()
    }

    @Test
    fun targetChangeKeepsWorkingWhileAxisVisible() = runComposeUiTest {
        var target by mutableStateOf("home")
        setContent {
            MaterialTheme {
                BiliShell(
                    chrome = BiliChrome.Axis,
                    channels = testChannels,
                    selected = 0,
                    onSelect = {},
                    onSearch = {},
                    content = {
                        StageNavigation(listOf(target), {}, { it }, { StageMotion.Channel }, false) { page ->
                            Text("page:$page")
                        }
                    },
                )
            }
        }
        onNodeWithText("page:home").assertExists()
        runOnUiThread { target = "space" }
        waitForIdle()
        onNodeWithText("page:space").assertExists()
        onNodeWithContentDescription("首页").assertExists()
    }
}
