package app.ailiaili.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.LocalAccentPreview
import app.ailiaili.core.designsystem.SystemUiFontPath
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ThemeAccentSettingsTest {
    @Test
    fun draggingFollowsThePointerThroughLiveThemeChanges() = runComposeUiTest {
        var result: Color? = null
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                AccentEditor(Color.Red, {}, { result = it })
            }
        }
        val hue = onNodeWithContentDescription("色相")
        hue.performMouseInput {
            moveTo(center.copy(x = width * .1f))
            press()
        }
        hue.performMouseInput { moveTo(center.copy(x = width * .35f)) }
        hue.performMouseInput {
            moveTo(center.copy(x = width * .68f))
            release()
        }
        for (control in listOf("饱和度", "亮度")) {
            onNodeWithContentDescription(control).performMouseInput {
                moveTo(center.copy(x = width * .4f))
                press()
                moveTo(center.copy(x = width * .9f))
                release()
            }
        }
        onNodeWithText("应用").performClick()
        runOnIdle {
            val color = requireNotNull(result)
            assertTrue(color.blue > .8f && color.green < .25f && color.red < .25f, color.toString())
        }
    }

    @Test
    fun touchDragChangesHueAndBrightnessInsideScrollableEditor() = runComposeUiTest {
        var result: Color? = null
        setContent {
            MaterialTheme {
                AccentEditor(Color.Red, {}, { result = it })
            }
        }
        onNodeWithContentDescription("色相").performTouchInput {
            down(center)
            moveTo(center.copy(x = width * .34f))
            up()
        }
        onNodeWithContentDescription("亮度").performTouchInput {
            down(center)
            moveTo(center.copy(x = width * .9f))
            up()
        }
        onNodeWithText("应用").performClick()
        runOnIdle {
            val color = requireNotNull(result)
            assertTrue(color.green > .8f && color.red < .25f && color.blue < .25f, color.toString())
        }
    }

    @Test
    fun customColorSurvivesPresetsAndSystemMode() {
        val custom = AppSettings(accentHex = "11AA55")
        val seed = custom.withAccent("6750A4", false)
        assertEquals("11AA55", seed.customAccentHex)
        val preset = seed.withAccent("ECEDE7", false)
        assertEquals("11AA55", preset.customAccentHex)
        val system = preset.withAccent(preset.accentHex, true)
        assertTrue(system.accentFollowSystem)
        assertEquals("ECEDE7", system.accentHex)
        assertEquals("11AA55", system.withAccent("", false).customAccentHex)
    }

    @Test
    fun retiredPresetDoesNotOverwriteSavedCustomColor() {
        val old = AppSettings(accentHex = "8A78AC", customAccentHex = "FFEE55")
        val rich = old.withAccent(old.accentHex, false, BackgroundTint.Rich)
        assertEquals("FFEE55", rich.withAccent("ECEDE7", false).customAccentHex)
        assertEquals("55AA33", rich.withAccent("55AA33", false).customAccentHex)
    }

    @Test
    fun pickerPreviewsWithoutSavingAndCanCancelOrApply() = runComposeUiTest {
        var settings by mutableStateOf(AppSettings())
        var preview: Color? = null
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalAccentPreview provides { preview = it }) {
                    Column(Modifier.width(320.dp)) {
                        ThemeAccentSettings(
                            settings.accentHex, settings.customAccentHex, settings.accentFollowSystem,
                            settings.backgroundTint,
                            { hex, system, tint -> settings = settings.withAccent(hex, system, tint) },
                        )
                    }
                }
            }
        }
        onNodeWithText("默认配色").assertExists()
        onNodeWithText("玄武黑 · 风雪灰 · 雪浪白").assertIsSelected()
        onAllNodes(isSelectable()).assertCountEquals(15)
        onNodeWithText("经典色").performClick()
        onAllNodes(isSelectable()).assertCountEquals(21)
        for ((name, hex) in listOf("浅蓝" to "E3ECFF", "浅绿" to "DCF3E5", "浅粉" to "FFE3EC", "烟紫" to "EBE5F6")) {
            onNodeWithText(name).performClick()
            onNodeWithText(name).assertIsSelected()
            runOnIdle { assertEquals(hex, settings.accentHex) }
        }
        onNodeWithText("浓郁").performClick()
        onNodeWithText("米白").performClick().assertIsSelected()
        onNodeWithText("自定义").performClick()
        onNodeWithContentDescription("选取主题色").assertHasClickAction()
        onNode(hasSetTextAction()).performTextReplacement("#ff0055")
        runOnIdle {
            assertEquals(Color(0xFFFF0055), preview)
            assertEquals("ECEDE7", settings.accentHex)
            assertEquals(BackgroundTint.Rich, settings.backgroundTint)
        }
        onNodeWithText("取消").performClick()
        runOnIdle { assertNull(preview) }
        onNodeWithText("自定义").performClick()
        onNode(hasSetTextAction()).performTextReplacement("123Z")
        onNodeWithText("应用").assertIsNotEnabled()
        onNode(hasSetTextAction()).performTextReplacement("#d2ac38")
        onNodeWithText("应用").performClick()
        runOnIdle {
            assertNull(preview)
            assertEquals("D2AC38", settings.accentHex)
        }
        onNodeWithText("玄武黑 · 风雪灰 · 雪浪白").performClick().assertIsSelected()
        runOnIdle {
            assertEquals("", settings.accentHex)
            assertEquals("D2AC38", settings.customAccentHex)
            assertEquals(BackgroundTint.Rich, settings.backgroundTint)
        }
        onNodeWithText("恢复默认").performClick()
        onNodeWithText("默认配色").assertExists()
        onNodeWithText("玄武黑 · 风雪灰 · 雪浪白").assertIsSelected()
        runOnIdle {
            assertEquals("", settings.accentHex)
            assertEquals(BackgroundTint.Standard, settings.backgroundTint)
        }
    }
}
