package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalTestApi::class)
class MochiControlsTest {
    @Test
    fun dialogRetainsPendingActionUntilCallerDismissesIt() = runComposeUiTest {
        var visible by mutableStateOf(true)
        var busy by mutableStateOf(false)
        var dismissed = 0
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                AliStageDialog(
                    visible = visible,
                    onDismissRequest = { dismissed++; visible = false },
                    heading = "新建收藏夹",
                    primary = StageAction(if (busy) "创建中" else "创建", enabled = !busy) { busy = true },
                    secondary = StageAction("取消") { visible = false },
                )
            }
        }
        onNodeWithText("创建").performClick()
        onNode(hasClickAction() and hasAnyDescendant(hasText("创建中"))).assertIsNotEnabled()
        onNodeWithText("取消").performClick()
        onNodeWithText("新建收藏夹").assertDoesNotExist()
        runOnIdle { assertEquals(0, dismissed) }
    }

    @Test
    fun clickingUndoCompletesTheOriginalRequestOnce() = runComposeUiTest {
        val host = SnackbarHostState()
        val results = mutableListOf<SnackbarResult>()
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                BiliSnackbarHost(host)
                LaunchedEffect(host) {
                    results += host.showSnackbar("已移出", "撤销", duration = SnackbarDuration.Indefinite)
                }
            }
        }
        onNodeWithText("撤销").performClick()
        onNodeWithText("已移出").assertDoesNotExist()
        runOnIdle { assertEquals(listOf(SnackbarResult.ActionPerformed), results) }
    }

    @Test
    fun lightboxKeepsGalleryNavigationAndCompletesDismissal() = runComposeUiTest {
        val pages = listOf("file:///preview-one", "file:///preview-two")
        var visible by mutableStateOf(true)
        var index = 0
        setContent {
            BiliTheme(ThemeMode.Dark, fontPath = SystemUiFontPath) {
                if (visible) AvatarPreviewDialog(pages.first(), "预览", { visible = false }, {}, pages) { index = it }
            }
        }
        onNodeWithContentDescription("下一张").performClick()
        onNodeWithText("预览 · 2/2").assertIsDisplayed()
        runOnIdle { assertEquals(1, index) }
        onNodeWithContentDescription("关闭图片查看器").performClick()
        onNodeWithContentDescription("上一张").assertDoesNotExist()
    }

    @Test
    fun toggleRowAndThumbHaveOneActionAndFollowTheTheme() = runComposeUiTest {
        var checked by mutableStateOf(false)
        var mode by mutableStateOf(ThemeMode.Light)
        val changes = mutableListOf<Boolean>()
        setContent {
            BiliTheme(mode, "#E3ECFF", fontPath = SystemUiFontPath) {
                assertEquals(MaterialTheme.colorScheme.primary, MochiTheme.colorScheme.primary)
                assertEquals(mode == ThemeMode.Dark, MochiTheme.colorScheme.isDark)
                Column(Modifier.width(320.dp)) {
                    BiliSwitchRow("自动连播", checked, { changes += it; checked = it })
                    BiliPrimaryButton({ error("Disabled") }, enabled = false) { Text("确认") }
                }
            }
        }
        val row = onNodeWithText("自动连播")
        onAllNodes(isToggleable()).assertCountEquals(1)
        row.assertIsOff().performClick()
        row.assertIsOn()
        runOnIdle { mode = ThemeMode.Dark }
        row.performTouchInput { click(Offset(width - 40.dp.toPx(), centerY)) }
        row.assertIsOff()
        onNodeWithText("确认").assertIsNotEnabled()
        runOnIdle { assertEquals(listOf(true, false), changes) }
    }

    @Test
    fun materialSliderCommitsATrackTapOnce() = runComposeUiTest {
        var value by mutableStateOf(0f)
        val commits = mutableListOf<Float>()
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                BiliSlider(value, { value = it }, 0f..10f, { commits += value }, Modifier.width(320.dp), steps = 9)
            }
        }
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0f, 0f..10f, 9))).performTouchInput { click(center) }
        runOnIdle { assertEquals(listOf(5f), commits) }
    }

    @Test
    fun selectedMenuItemAndBusySendRemainAccessible() = runComposeUiTest {
        var active by mutableStateOf(false)
        var sends = 0
        setContent {
            BiliTheme(ThemeMode.Dark, fontPath = SystemUiFontPath) {
                Column(Modifier.width(260.dp)) {
                    BiliMenuItem("当前排序", { active = !active }, selected = active, showCheck = true)
                    BiliMenuItem("不可用", { error("Disabled") }, enabled = false)
                    BiliSendButton(true, active, { sends++ })
                }
            }
        }
        onNodeWithText("不可用").assertIsNotEnabled()
        onNodeWithText("当前排序").assertIsNotSelected().performClick()
        onNodeWithText("当前排序").assertIsSelected()
        onNodeWithContentDescription("正在发送").assertIsNotEnabled()
        onNodeWithText("当前排序").performClick()
        onNodeWithContentDescription("发送").assertIsEnabled().performClick()
        runOnIdle { assertEquals(1, sends) }
    }

    @Test
    fun inputAndRefreshKeepFocusAndProgressSemantics() = runComposeUiTest {
        var draft by mutableStateOf("")
        var refreshing by mutableStateOf(false)
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                BiliRefreshBox(refreshing, { refreshing = true }) {
                    Column(Modifier.width(300.dp)) {
                        BiliInput(draft, { draft = it }, placeholder = "输入链接", singleLine = false)
                        BiliMeter(.35f)
                    }
                }
            }
        }
        val field = onNode(hasSetTextAction())
        field.performClick().performTextInput("测试 BV123")
        runOnIdle { refreshing = true }
        field.assertIsFocused().assertTextContains("测试 BV123")
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(.35f, 0f..1f))).assertExists()
        runOnIdle { refreshing = false }
        field.assertIsFocused()
    }
}
