package app.ailiaili.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import ui.feice.mochi.anim.LocalMochiReduceMotion

@OptIn(ExperimentalTestApi::class)
class DesktopOverlayLayersTest {
    @Test
    fun reusesOnlyAnEmptyLayerAndReleasesItWithItsWindow() = runComposeUiTest {
        var host by mutableStateOf(true)
        var stack by mutableStateOf(listOf(1))
        val owners = mutableMapOf<Int, Any>()
        val removed = mutableListOf<Int>()
        setContent {
            key(host) {
                ReusableOverlayLayer {
                    stack.forEach { index ->
                        key(index) {
                            Popup(properties = PopupProperties(focusable = true)) {
                                val focus = LocalFocusManager.current
                                DisposableEffect(index) {
                                    owners[index] = focus
                                    onDispose { removed += index }
                                }
                                Text("弹层 $index")
                            }
                        }
                    }
                }
            }
        }
        onNodeWithText("弹层 1").assertIsDisplayed()
        runOnIdle { stack = listOf(1, 2) }
        onNodeWithText("弹层 2").assertIsDisplayed()
        runOnIdle { assertNotSame(owners.getValue(1), owners.getValue(2)); stack = listOf(1) }
        onNodeWithText("弹层 2").assertDoesNotExist()
        runOnIdle { stack = emptyList() }
        onNodeWithText("弹层 1").assertDoesNotExist()
        runOnIdle { assertEquals(listOf(2, 1), removed); stack = listOf(3) }
        onNodeWithText("弹层 3").assertIsDisplayed()
        runOnIdle { assertSame(owners.getValue(1), owners.getValue(3)); host = false; stack = listOf(4) }
        onNodeWithText("弹层 4").assertIsDisplayed()
        runOnIdle { assertNotSame(owners.getValue(3), owners.getValue(4)); assertEquals(listOf(2, 1, 3), removed) }
    }

    @Test
    fun menuDialogAndSheetReleaseFocusAndDoNotShareInput() = runComposeUiTest {
        var menu by mutableStateOf(false)
        var dialog by mutableStateOf(false)
        var sheet by mutableStateOf(false)
        setContent {
            ReusableOverlayLayer {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    Box(Modifier.fillMaxSize()) {
                        Text("菜单", Modifier.clickable { menu = true })
                        AliStageMenu(menu, { menu = false }) {
                            BiliMenuItem("编辑", { menu = false; dialog = true })
                        }
                        AliStageDialog({ dialog = false }, visible = dialog, heading = "编辑内容", text = {
                            var draft by remember { mutableStateOf("") }
                            BiliInput(draft, { draft = it })
                        }, primary = StageAction("打开面板") { dialog = false; sheet = true })
                        AliStageSheet({ sheet = false }, expanded = sheet) {
                            Text("关闭面板", Modifier.clickable { sheet = false })
                        }
                    }
                }
            }
        }
        repeat(2) {
            onNodeWithText("菜单").performClick()
            onNodeWithText("编辑").performClick()
            onNodeWithText("编辑内容").assertIsDisplayed()
            onNode(hasSetTextAction()).assertTextEquals("").performTextInput("测试")
            onNodeWithText("打开面板").performClick()
            onNodeWithText("关闭面板").performClick()
            onNodeWithText("关闭面板").assertDoesNotExist()
            onNodeWithText("测试").assertDoesNotExist()
        }
    }
}
