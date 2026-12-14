package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerVolumeTest {
    @Test
    fun accumulatesWheelNotchesAndDiscardsRemaindersWhenChangingDirectionOrMode() {
        val wheel = PlayerVolumeWheel()

        assertEquals(0, wheel.scroll(.5f, steppingSpeed = false, atMs = 0))
        assertEquals(1, wheel.scroll(.75f, steppingSpeed = false, atMs = 100))
        assertEquals(-1, wheel.scroll(-1f, steppingSpeed = false, atMs = 200))
        assertEquals(0, wheel.scroll(.75f, steppingSpeed = false, atMs = 300))
        assertEquals(0, wheel.scroll(.5f, steppingSpeed = true, atMs = 400))
        assertEquals(1, wheel.scroll(.5f, steppingSpeed = true, atMs = 500))
    }

    @Test
    fun trackpadBurstsCannotChangeVolumeByMultipleStepsAtOnce() {
        val wheel = PlayerVolumeWheel()
        assertEquals(-1, wheel.scroll(-50f, false, 0))
        for (ms in 1L..74L) assertEquals(0, wheel.scroll(-20f, false, ms))
        assertEquals(-1, wheel.scroll(-20f, false, 75))
        assertEquals(1, wheel.scroll(50f, false, 76))
        assertEquals(0, wheel.scroll(.8f, false, 200))
        assertEquals(0, wheel.scroll(.3f, false, 500))
        assertEquals(2, wheel.scroll(2f, true, 510))
    }

    @Test
    fun inlineSliderTakesTheFirstClickAndKeepsItsPlaceWhileDraggingOutside() = runComposeUiTest {
        var volume by mutableIntStateOf(70)
        setContent {
            MaterialTheme {
                Column {
                    Box(Modifier.size(80.dp).testTag("away"))
                    PlayerVolumeControl(
                        percent = volume,
                        inline = true,
                        menuOpen = false,
                        onMenuOpen = {},
                        onMute = {},
                        onVolumeChange = { volume = it },
                        sliderInteraction = remember { MutableInteractionSource() },
                    )
                }
            }
        }
        val slider = onNodeWithContentDescription("音量")
        val percentBounds = onNodeWithText("70%").getUnclippedBoundsInRoot()
        slider.performMouseInput { click(center) }
        runOnIdle { assertEquals(50, volume) }
        assertEquals(percentBounds, onNodeWithText("50%").getUnclippedBoundsInRoot())
        slider.performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(width + 80f, center.y))
        }
        runOnIdle { assertEquals(100, volume) }
        onNodeWithTag("away").performMouseInput {
            moveTo(center)
            release()
        }
        slider.assertExists()
    }

    @Test
    fun pointerClickClearsKeyboardDecorationAndTabRestoresIt() = runComposeUiTest {
        val first = FocusRequester()
        var volume by mutableIntStateOf(65)
        setContent {
            MaterialTheme {
                Column(Modifier.background(Color.DarkGray)) {
                    Box(Modifier.size(32.dp).focusRequester(first).focusable().testTag("away"))
                    PlayerVolumeControl(
                        percent = volume,
                        inline = true,
                        menuOpen = false,
                        onMenuOpen = {},
                        onMute = { volume = 0 },
                        onVolumeChange = { volume = it },
                        sliderInteraction = remember { MutableInteractionSource() },
                    )
                }
            }
        }

        val away = onNodeWithTag("away")
        val muted = onNodeWithContentDescription("解除静音")
        fun buttonPixels(): IntArray {
            val pixels = muted.captureToImage().toPixelMap()
            return IntArray(pixels.width * pixels.height) { pixels[it % pixels.width, it / pixels.width].toArgb() }
        }

        runOnIdle { first.requestFocus() }
        away.performKeyInput { pressKey(Key.Tab) }
        onNodeWithContentDescription("静音").assertIsFocused().performMouseInput { click() }
        away.performMouseInput { moveTo(center) }
        val clicked = buttonPixels()
        runOnIdle { first.requestFocus() }
        val idle = buttonPixels()
        assertContentEquals(idle, clicked)

        away.performKeyInput { pressKey(Key.Tab) }
        muted.assertIsFocused()
        assertFalse(idle.contentEquals(buttonPixels()))
        muted.performKeyInput { pressKey(Key.Tab) }
        val slider = onNodeWithContentDescription("音量")
        slider.assertIsFocused().performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { assertTrue(volume > 0) }
    }

    @Test
    fun muteAndSliderDisclosureAreIndependent() = runComposeUiTest {
        var volume by mutableIntStateOf(65)
        var menu by mutableStateOf(false)
        setContent {
            MaterialTheme {
                PlayerVolumeControl(
                    percent = volume,
                    inline = false,
                    menuOpen = menu,
                    onMenuOpen = { menu = it },
                    onMute = { volume = if (volume == 0) 65 else 0 },
                    onVolumeChange = { volume = it },
                    sliderInteraction = remember { MutableInteractionSource() },
                )
            }
        }

        onNodeWithContentDescription("静音").performClick()
        onNodeWithContentDescription("解除静音").assertExists()
        val slider = onNodeWithContentDescription("音量")
        slider.assertDoesNotExist()
        val disclosure = onNodeWithContentDescription("调节音量")
        disclosure.assertWidthIsAtLeast(44.dp)
        disclosure.performClick()
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(.55f) }
        runOnIdle { assertEquals(55, volume) }
    }
}
