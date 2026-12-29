package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.stageIcon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerChromeTest {
    @Test
    fun desktopHidesAfterLastMotionAndKeepsControlsDuringInteraction() = runComposeUiTest {
        mainClock.autoAdvance = false
        var active by mutableStateOf(true)
        var lastMotion = mainClock.currentTime
        var hides = 0
        setContent {
            PlayerChromeAutoHide(active, true, { mainClock.currentTime - lastMotion }) { hides++ }
        }
        mainClock.advanceTimeBy(900)
        lastMotion = mainClock.currentTime
        mainClock.advanceTimeBy(1050)
        assertEquals(0, hides)
        mainClock.advanceTimeBy(200)
        assertEquals(1, hides)
        active = false
        mainClock.advanceTimeBy(1800)
        assertEquals(1, hides)
        active = true
        mainClock.advanceTimeBy(700)
        active = false
        mainClock.advanceTimeBy(1300)
        assertEquals(1, hides)
        active = true
        mainClock.advanceTimeBy(1300)
        assertEquals(2, hides)
    }

    @Test
    fun backReturnsAtTheSameCoordinatesAndStaysClickableWhileHovered() = runComposeUiTest {
        mainClock.autoAdvance = false
        val mouse = PlayerMouse()
        var visible by mutableStateOf(false)
        var clicks = 0
        setContent {
            MaterialTheme {
                val holdingControls = mouse.holdingControls
                PlayerChromeAutoHide(visible && !holdingControls, true, { 2000L }) { visible = false }
                Box(Modifier.size(360.dp, 220.dp)) {
                    Box(Modifier.size(320.dp, 180.dp).testTag("stage").then(mouse.track { visible = true })) {
                        PlayerTopEdge(visible && mouse.atTop, hideImmediately = false, mouse, { clicks++ }) { inlineBack ->
                            PlayerTopControls(inlineBack) {}
                        }
                    }
                }
            }
        }
        val stage = onNodeWithTag("stage")
        val back = onNodeWithContentDescription("返回")
        val corner = Offset(34f, 30f)
        repeat(3) {
            stage.performMouseInput { moveTo(corner) }
            mainClock.advanceTimeBy(260)
            back.assertIsDisplayed()
            stage.performMouseInput { moveTo(Offset(width + 10f, 30f)) }
            mainClock.advanceTimeBy(1600)
            back.assertDoesNotExist()
        }
        stage.performMouseInput { moveTo(corner) }
        mainClock.advanceTimeBy(260)
        mainClock.advanceTimeBy(1800)
        back.assertIsDisplayed().performMouseInput { click() }
        runOnIdle { assertEquals(1, clicks) }
        stage.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1600)
        back.assertDoesNotExist()
        runOnIdle { assertFalse(visible) }
    }

    @Test
    fun backAcceptsTheFirstPressBeforeRecompositionAndLeavesTheVideoClickable() = runComposeUiTest {
        mainClock.autoAdvance = false
        val mouse = PlayerMouse()
        var backs = 0
        var pauses = 0
        var locked by mutableStateOf(false)
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, 180.dp).testTag("stage").then(mouse.track {})) {
                    Box(Modifier.matchParentSize().clickable { pauses++ })
                    PlayerTopEdge(mouse.atTop && !locked, locked, mouse, { backs++ }) {
                        PlayerTopControls(it) {}
                    }
                }
            }
        }
        val stage = onNodeWithTag("stage")
        repeat(3) {
            stage.performMouseInput { moveTo(center) }
            mainClock.advanceTimeBy(400)
            stage.performMouseInput { moveTo(Offset(34f, 30f)); click(Offset(34f, 30f)) }
            mainClock.advanceTimeBy(300)
        }
        runOnIdle {
            assertEquals(3, backs)
            assertEquals(0, pauses)
        }
        stage.performMouseInput { moveTo(center); click() }
        mainClock.advanceTimeBy(300)
        runOnIdle { locked = true }
        mainClock.advanceTimeBy(300)
        stage.performMouseInput { moveTo(Offset(34f, 30f)); click(Offset(34f, 30f)) }
        mainClock.advanceTimeBy(300)
        runOnIdle {
            assertEquals(3, backs)
            assertEquals(2, pauses)
        }
    }

    @Test
    fun restingOverControlsKeepsThemVisibleUntilThePointerLeaves() = runComposeUiTest {
        mainClock.autoAdvance = false
        val mouse = PlayerMouse()
        var visible by mutableStateOf(true)
        setContent {
            PlayerChromeAutoHide(visible && !mouse.holdingControls, true, { 2000L }) { visible = false }
            Box(Modifier.size(360.dp, 240.dp).testTag("stage").then(mouse.track { visible = true })) {
                PlayerChromeEdge(visible, top = false, shadeHeight = 100.dp, hideImmediately = false,
                    modifier = Modifier.align(Alignment.BottomCenter)) {
                    Box(Modifier.size(360.dp, 72.dp).then(mouse.controlHover).testTag("controls"))
                }
            }
        }
        val stage = onNodeWithTag("stage")
        val controls = onNodeWithTag("controls")
        repeat(2) {
            stage.performMouseInput { moveTo(Offset(100f, 180f)) }
            mainClock.advanceTimeBy(250)
            stage.performMouseInput { moveTo(Offset(108f, 180f)) }
            mainClock.advanceTimeBy(1800)
            controls.assertIsDisplayed()
            stage.performMouseInput { moveTo(Offset(108f, 150f)) }
            mainClock.advanceTimeBy(1800)
            controls.assertDoesNotExist()
        }
    }

    @Test
    fun touchKeepsLongerTimeout() = runComposeUiTest {
        mainClock.autoAdvance = false
        var hidden = false
        setContent { PlayerChromeAutoHide(true, false, { mainClock.currentTime }) { hidden = true } }
        mainClock.advanceTimeBy(3300)
        assertFalse(hidden)
        mainClock.advanceTimeBy(300)
        assertTrue(hidden)
    }

    @Test
    fun narrowBarKeepsDanmakuBeforeOtherActions() {
        fun plan(width: Int) = PlayerBarLayout(width.dp, true, true, true, true, true, true, true)
        assertFalse(plan(70).send)
        val compact = plan(96)
        assertTrue(compact.send)
        assertFalse(compact.sendText)
        assertFalse(compact.quality)
        assertFalse(compact.selection)
        val wide = plan(660)
        assertTrue(wide.sendText && wide.speed && wide.quality && wide.subtitles)
        assertTrue(wide.queue && wide.selection && wide.advance)
    }

    @Test
    fun danmakuToggleReflectsStateAndEmptyHistoryLeavesOnlyBack() = runComposeUiTest {
        var enabled by mutableStateOf(true)
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, 100.dp)) {
                    PlayerTopControls(onBack = {}, playbackHistory = PlayerHistoryControls(false, false) { false }) {
                        DanmakuButton(enabled) { enabled = !enabled }
                    }
                }
            }
        }
        onNodeWithContentDescription("返回").assertIsDisplayed()
        onNodeWithContentDescription("上一个视频").assertDoesNotExist()
        onNodeWithContentDescription("下一个视频").assertDoesNotExist()
        onNodeWithContentDescription("关闭弹幕").assertIsSelected().performClick()
        onNodeWithContentDescription("打开弹幕").assertIsDisplayed().performClick()
        onNodeWithContentDescription("关闭弹幕").assertIsSelected()
    }

    @Test
    fun topControlsKeepContrastOnWhiteWithoutShadingTheCorners() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, 96.dp).background(Color.White).testTag("video")) {
                    PlayerTopControls(onBack = {}, playbackHistory = PlayerHistoryControls(true, false) { true }) {
                        AliStageIconButton(stageIcon("picture-in-picture-2"), "小窗", {}, overVideo = true, iconShadow = true)
                    }
                }
            }
        }
        val pixels = onNodeWithTag("video").captureToImage().toPixelMap()
        for (x in listOf(pixels.width / 10, pixels.width * 9 / 10)) {
            assertEquals(Color.White, pixels[x, pixels.height / 10])
            assertEquals(Color.White, pixels[x, pixels.height * 3 / 4])
            val area = (20..36).flatMap { y ->
                (-8..8).map { dx -> pixels[x + dx * pixels.width / 320, y * pixels.height / 96].red }
            }
            assertTrue(area.min() < .7f, "Insufficient contrast near x=$x, darkest pixel was ${area.min()}")
            assertEquals(Color.White, pixels[x, pixels.height * 14 / 96])
            assertTrue(area.max() > .85f)
        }
        assertEquals(Color.White, pixels[pixels.width / 2, pixels.height / 3])
    }

    @Test
    fun topButtonIsDrawnOnEveryRevealBeforeItReceivesInput() = runComposeUiTest {
        mainClock.autoAdvance = false
        var visible by mutableStateOf(false)
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, 180.dp).background(Color.Black).testTag("stage")) {
                    PlayerChromeEdge(visible, top = true, shadeHeight = 68.dp, hideImmediately = true) {
                        AliStageIconButton(stageIcon("picture-in-picture-2"), "小窗", {}, overVideo = true)
                    }
                }
            }
        }
        val stage = onNodeWithTag("stage")
        repeat(3) {
            visible = true
            mainClock.advanceTimeBy(320)
            val pixels = stage.captureToImage().toPixelMap()
            assertTrue((0 until pixels.height / 3).any { y ->
                (0 until pixels.width).any { x -> pixels[x, y].red > .8f }
            })
            visible = false
            mainClock.advanceTimeBy(64)
            onNodeWithContentDescription("小窗").assertDoesNotExist()
        }
    }

    @Test
    fun bottomShadowHasNoHardEdgeThroughoutRepeatedFades() = runComposeUiTest {
        mainClock.autoAdvance = false
        var visible by mutableStateOf(false)
        setContent {
            Box(Modifier.size(240.dp, 160.dp).background(Color.White).testTag("video")) {
                PlayerChromeEdge(visible, top = false, shadeHeight = 100.dp, hideImmediately = false,
                    modifier = Modifier.align(Alignment.BottomCenter)) {
                    Box(Modifier.size(24.dp).background(Color.White))
                }
            }
        }
        val video = onNodeWithTag("video")
        repeat(2) {
            visible = true
            var last = 0f
            var intermediate = false
            repeat(13) {
                mainClock.advanceTimeByFrame()
                val pixels = video.captureToImage().toPixelMap()
                fun shade(x: Int, y: Int) = 1f - pixels[pixels.width * x / 240, pixels.height * y / 160].red
                val bottom = shade(12, 158)
                assertTrue(bottom + .01f >= last)
                assertTrue(shade(12, 58) < .02f)
                assertTrue(shade(12, 62) < .025f)
                assertEquals(bottom, shade(228, 158), .01f)
                if (bottom > .12f) {
                    val middle = shade(12, 110)
                    assertTrue(middle > shade(12, 85) && middle < shade(12, 135))
                    assertTrue(shade(12, 135) < bottom)
                }
                if (bottom in 0.04f..0.38f) intermediate = true
                last = bottom
            }
            assertTrue(intermediate)
            assertTrue(last in 0.40f..0.50f, "Edge opacity $last")
            visible = false
            mainClock.advanceTimeBy(240)
            val hidden = video.captureToImage().toPixelMap()
            assertEquals(Color.White, hidden[10, hidden.height - 2])
        }
    }

    @Test
    fun returnPinLivesUntilTheBottomBarLeavesAndDoesNotReturnOnHover() = runComposeUiTest {
        mainClock.autoAdvance = false
        var visible by mutableStateOf(true)
        var origin by mutableStateOf<JumpOrigin?>(JumpOrigin(211000, 300000, "clip"))
        val interaction = MutableInteractionSource()
        setContent {
            MaterialTheme {
                PlayerChromeEdge(visible, top = false, hideImmediately = false, onHidden = { origin = null }) {
                    origin?.let { SeekReturnPin(it, interaction) {} }
                }
            }
        }
        val pin = onNodeWithContentDescription("回到 3:31")
        mainClock.advanceTimeBy(8000)
        pin.assertIsDisplayed()
        visible = false
        mainClock.advanceTimeBy(1000)
        pin.assertDoesNotExist()
        visible = true
        mainClock.advanceTimeBy(1000)
        pin.assertDoesNotExist()
    }
}
