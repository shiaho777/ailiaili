package app.ailiaili.feature.player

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PlayerVolumeTest {
    @Test
    fun accumulatesWheelNotchesAndDiscardsRemaindersWhenChangingDirectionOrMode() {
        val wheel = PlayerVolumeWheel()

        assertEquals(0, wheel.scroll(.5f, steppingSpeed = false))
        assertEquals(1, wheel.scroll(.75f, steppingSpeed = false))
        assertEquals(-1, wheel.scroll(-1f, steppingSpeed = false))
        assertEquals(0, wheel.scroll(.75f, steppingSpeed = false))
        assertEquals(0, wheel.scroll(.5f, steppingSpeed = true))
        assertEquals(1, wheel.scroll(.5f, steppingSpeed = true))
    }

    @Test
    fun inlineSliderOpensOnHoverAndStaysOpenWhileDraggingOutside() = runComposeUiTest {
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
                        reducedMotion = true,
                    )
                }
            }
        }
        val slider = onNodeWithContentDescription("音量")
        slider.assertDoesNotExist()
        onNodeWithContentDescription("静音").performMouseInput { moveTo(center) }
        slider.assertExists()
        slider.performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(width + 80f, center.y))
        }
        slider.assertExists()
        onNodeWithTag("away").performMouseInput {
            moveTo(center)
            release()
        }
        slider.assertDoesNotExist()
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
                    reducedMotion = true,
                )
            }
        }

        onNodeWithContentDescription("静音").performClick()
        onNodeWithContentDescription("解除静音").assertExists()
        val slider = onNodeWithContentDescription("音量")
        slider.assertDoesNotExist()
        onNodeWithContentDescription("调节音量").performClick()
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(.55f) }
        runOnIdle { assertEquals(55, volume) }
    }
}
