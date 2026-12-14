package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.ThemeMode
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class ExternalLinkDialogTest {
    @Test
    fun destinationIsTheActualWebHostIncludingPorts() {
        assertEquals("github.com", externalDestination("https://GitHub.com/shiaho777/ailiaili/releases"))
        assertEquals("example.com:8443", externalDestination("https://example.com:8443/?next=https://github.com"))
        listOf("https://github.com@example.org", "file:///a", "//example.org", "javascript:void(0)",
            "https://", "https://example.org:99999").forEach { assertNull(externalDestination(it)) }
    }

    @Test
    fun copyingStaysInAppAndOpenCanBeRetried() = runComposeUiTest {
        val link = "https://github.com/shiaho777/ailiaili/releases?test=1#notes"
        var visible by mutableStateOf(true)
        var copied = ""
        val attempts = mutableListOf<String>()
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                if (visible) ExternalLinkDialog("发布记录", link, { visible = false }, onOpen = {
                    attempts += it
                    if (attempts.size == 1) error("没有浏览器")
                }, onCopy = { copied = it })
            }
        }
        onNodeWithText("github.com").assertIsDisplayed()
        onNodeWithText(link).assertIsDisplayed()
        onNodeWithText("复制链接").performClick()
        onNodeWithText("已复制").assertIsDisplayed()
        assertEquals(link, copied)
        assertTrue(attempts.isEmpty())
        onNodeWithText("继续打开").performClick()
        onNodeWithText("无法打开链接", substring = true).assertIsDisplayed()
        onNodeWithText("继续打开").performClick()
        onNodeWithText(link).assertDoesNotExist()
        assertEquals(listOf(link, link), attempts)
    }

    @Test
    fun unsupportedAddressCannotLaunchAndNormalHttpHasWarning() = runComposeUiTest {
        var url by mutableStateOf("file:///local")
        setContent {
            BiliTheme(ThemeMode.Light) { ExternalLinkDialog("评论", url, {}, onOpen = { fail() }) }
        }
        onNodeWithText("继续打开").assertIsNotEnabled()
        onNodeWithText("复制链接").assertIsEnabled()
        runOnIdle { url = "http://example.org/path" }
        onNodeWithText("未加密", substring = true).assertIsDisplayed()
        onNodeWithText("继续打开").assertIsEnabled()
    }

    @Test
    fun everyMaterialHasOneFillInBothThemes() = runComposeUiTest {
        var mode by mutableStateOf(ThemeMode.Dark)
        setContent {
            BiliTheme(mode, accentHex = "#ECECE6") {
                Column {
                    AliMaterial.entries.forEach {
                        Box(Modifier.size(140.dp, 64.dp).testTag(it.name).aliMaterial(it, shadowed = false))
                    }
                }
            }
        }
        listOf(ThemeMode.Dark, ThemeMode.Light).forEach { theme ->
            runOnIdle { mode = theme }
            AliMaterial.entries.forEach {
                val pixels = onNodeWithTag(it.name).captureToImage().toPixelMap()
                val fill = pixels[pixels.width / 2, pixels.height / 2]
                for (y in 4 until pixels.height - 4) {
                    assertEquals(fill, pixels[pixels.width / 2, y], "$theme $it y=$y")
                }
            }
        }
    }
}
