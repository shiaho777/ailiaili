package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class PlayerAdaptiveUiTest {
    @Test
    fun batteryReadingsRespectScaleAndMissingValues() {
        assertEquals(PlayerBattery(0, false), playerBattery(0, 100, false))
        assertEquals(PlayerBattery(38, true), playerBattery(3, 8, true))
        assertEquals(PlayerBattery(100, false), playerBattery(100, 100, false))
        assertNull(playerBattery(-1, 100, false))
        assertNull(playerBattery(0, 0, false))
        assertNull(playerBattery(101, 100, true))
    }

    @Test
    fun mobileShadingLeavesTheCenterClearThroughoutReveal() = runComposeUiTest {
        mainClock.autoAdvance = false
        var visible by mutableStateOf(false)
        setContent {
            Box(Modifier.size(240.dp, 200.dp).background(Color.White).testTag("stage")) {
                PlayerChromeEdge(visible, top = true, shadeHeight = 70.dp,
                    hideImmediately = false, modifier = Modifier.align(Alignment.TopCenter)) {}
                PlayerChromeEdge(visible, top = false, shadeHeight = 100.dp,
                    hideImmediately = false, modifier = Modifier.align(Alignment.BottomCenter)) {}
            }
        }
        visible = true
        repeat(13) {
            mainClock.advanceTimeByFrame()
            val pixels = onNodeWithTag("stage").captureToImage().toPixelMap()
            fun shade(y: Int) = 1f - pixels[pixels.width / 2, pixels.height * y / 200].red
            assertTrue(shade(80) < .01f && shade(101) < .02f)
            if (shade(198) > .1f) {
                assertTrue(shade(2) > shade(40))
                assertTrue(shade(125) < shade(154) && shade(154) < shade(198))
            }
        }
    }

    @Test
    fun landscapeControlsAlignOnBothSidesAndKeepActionsReachable() = runComposeUiTest {
        var compact by mutableStateOf(false)
        val progress = TransportProgress()
        setContent {
            MaterialTheme {
                val width = if (compact) 480.dp else 820.dp
                Box(Modifier.width(width).height(260.dp).padding(start = 42.dp, end = 12.dp)) {
                    PlayerTopControls(onBack = {}, compact = compact, heading = {
                        PlayerLandscapeHeader("视频标题", PlayerBattery(100, true), Modifier.weight(1f)) { showCounts ->
                            PlayerCountAction("thumbs-up", "点赞", 123L, showCounts, active = true) {}
                            PlayerCountAction("message-circle", "评论", 456L, showCounts) {}
                            PlayerCountAction("star", "收藏", 789L, showCounts) {}
                            PlayerCountAction("forward", "转发", 321L, showCounts) {}
                        }
                    }) {}
                    PlayerTransport(
                        progress, live = false, playing = true, ended = false,
                        onScrubbing = {}, onSeek = {}, returnOrigin = null, onReturn = {}, onTogglePlay = {},
                        volumeControl = {}, fullscreen = true, compact = compact,
                        mediaKey = "video", speed = 1f, notes = emptyList(), onJump = {}, theater = false,
                        onTheater = null, actions = {}, onToggleFullscreen = {}, modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
        fun centerX(label: String) = onNodeWithContentDescription(label, useUnmergedTree = true)
            .assertIsDisplayed().getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 }
        for (narrow in listOf(false, true)) {
            compact = narrow
            assertEquals(centerX("暂停"), centerX("返回"))
            assertEquals(centerX("退出全屏"), centerX("充电中"))
            for (action in listOf("点赞", "评论", "收藏", "转发")) {
                onNodeWithContentDescription(action).assertIsDisplayed().assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            if (narrow) {
                onNodeWithText("123").assertDoesNotExist()
                onNodeWithContentDescription("点赞").assert(hasStateDescription("123"))
            } else onNodeWithText("123").assertIsDisplayed()
        }
    }

    @Test
    fun landscapeActionsScrollAndBatteryStaysPinnedWhileSharing() = runComposeUiTest {
        var battery by mutableStateOf(PlayerBattery(72, false))
        var controls by mutableStateOf(true)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1.55f)) {
                    val show = rememberVideoShareAction("BVfirst", "BVcurrent", position = { 43000L },
                        onCopy = { _, _ -> }, share = {})
                    if (controls) PlayerLandscapeHeader("视频", battery, Modifier.width(304.dp)) { showCounts ->
                        repeat(4) { index ->
                            PlayerCountAction("forward", "操作$index", 123456L, showCounts, onClick = show)
                        }
                    }
                }
            }
        }
        val origin = onNodeWithText("72%").assertIsDisplayed().getUnclippedBoundsInRoot()
        onNodeWithContentDescription("操作0").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        onNodeWithContentDescription("操作3").performScrollTo().assertIsDisplayed()
        battery = PlayerBattery(37, false)
        assertEquals(origin.right, onNodeWithText("37%").assertIsDisplayed().getUnclippedBoundsInRoot().right)
        onNodeWithContentDescription("操作3").performClick()
        controls = false
        onNodeWithText("复制此刻 · 0:43").assertExists()
    }

    @Test
    fun dockStaysAtBottomAndStylesKeepFocus() = runComposeUiTest {
        var draft by mutableStateOf("")
        var color by mutableStateOf(0xffffff)
        var mode by mutableStateOf(1)
        var submitted = 0
        setContent {
            MaterialTheme {
                Box(Modifier.size(600.dp, 156.dp).testTag("viewport")) {
                    PlayerDanmakuComposer(draft, { draft = it }, mode, { mode = it }, color, { color = it }, false,
                        { submitted++ }, {}, {}, Modifier.align(Alignment.BottomCenter).testTag("dock"), docked = true)
                }
            }
        }
        val field = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("弹幕内容")))
        field.performTextInput("67")
        onNodeWithContentDescription("弹幕样式").performClick()
        onNodeWithText("顶部").performClick()
        onNodeWithContentDescription("蓝色弹幕").performClick()
        field.assertIsFocused().assertTextEquals("67")
        assertEquals(onNodeWithTag("viewport").getUnclippedBoundsInRoot().bottom,
            onNodeWithTag("dock").getUnclippedBoundsInRoot().bottom)
        onNodeWithContentDescription("发送弹幕").performClick()
        runOnIdle {
            assertEquals(5, mode)
            assertEquals(0x00a0ea, color)
            assertEquals(1, submitted)
        }
    }

    @Test
    fun oneRowStylePickerKeepsTheKeyboardAndDraft() = runComposeUiTest {
        var color by mutableStateOf(0xffffff)
        setContent {
            MaterialTheme {
                PlayerDanmakuComposer("67", {}, 1, {}, color, { color = it }, false,
                    { error("unexpected submit") }, {}, {}, Modifier.width(320.dp).heightIn(max = 84.dp), docked = true)
            }
        }
        onNodeWithContentDescription("弹幕样式").performClick()
        onNodeWithContentDescription("紫色弹幕").performScrollTo().assertIsDisplayed().performClick()
        onNodeWithContentDescription("完成弹幕样式").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("弹幕内容"))).assertIsFocused().assertTextEquals("67")
        runOnIdle { assertEquals(0xcc0273, color) }
    }
}
