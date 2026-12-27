package app.ailiaili.feature.player

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerControlMenusTest {
    @Test
    fun compactAndWideBarsFitAllVisibleActions() {
        for (width in 0..660) {
            val bar = PlayerBarLayout(width.dp, true, true, true, true, true, true, true)
            val used = listOf(
                bar.danmaku to 44, bar.send to 44, bar.sendText to 22, bar.speed to 66,
                bar.quality to 88, bar.selection to 50, bar.advance to 44, bar.selectionCount to 62,
                bar.subtitles to 50, bar.queue to 50, bar.queueCount to 62,
            ).sumOf { if (it.first) it.second else 0 }
            assertTrue(used <= width)
            assertEquals(width >= 44, bar.danmaku)
        }
    }

    @Test
    fun rateStepsClampAndRoundToFiveHundredths() {
        assertEquals(.25f, snappedSpeed(.2f))
        assertEquals(1.05f, snappedSpeed(1.0499f))
        assertEquals(4f, snappedSpeed(4.05f))
        assertEquals("1.05×", speedLabel(1.05f))
    }

    @Test
    fun speedStepperStaysOpenAndPresetCloses() = runComposeUiTest {
        var rate by mutableFloatStateOf(1f)
        var open by mutableStateOf(true)
        setContent {
            MaterialTheme {
                Box { PlayerSpeedMenu(open, rate, { 120000L }, { open = false }) { rate = it } }
            }
        }
        onNodeWithContentDescription("加速 0.05 倍").performClick()
        runOnIdle { assertEquals(1.05f, rate) }
        onNodeWithText("1.5×").performClick()
        runOnIdle {
            assertEquals(1.5f, rate)
            assertFalse(open)
        }
    }

    @Test
    fun reselectingEffectivePreferenceDoesNotRestartPlayback() = runComposeUiTest {
        val requests = mutableListOf<Int>()
        setContent {
            MaterialTheme {
                Box { PlayerQualityMenu(true, listOf(Quality(80, "1080P"), Quality(64, "720P")),
                    80, 80, {}) { requests += it } }
            }
        }
        onNodeWithText("1080P").assertIsSelected().performClick()
        onNodeWithText("720P").performClick()
        runOnIdle { assertEquals(listOf(64), requests) }
    }

    @Test
    fun composerFocusAndSendUseOnlyTheCurrentDraft() = runComposeUiTest {
        var draft by mutableStateOf("")
        val messages = mutableListOf<String>()
        setContent {
            MaterialTheme {
                PlayerDanmakuComposer(draft, { draft = it }, 1, {}, 0xffffff, {}, false,
                    { messages += draft }, {}, {})
            }
        }
        val input = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("弹幕内容")))
        input.assertIsFocused()
        onNodeWithContentDescription("发送弹幕").assertIsNotEnabled()
        input.performKeyInput { pressKey(Key.Enter) }
        input.performTextInput("67")
        onNodeWithText("2/100").assertExists()
        input.performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(listOf("67"), messages) }
    }

    @Test
    fun escapeClosesComposerWithoutSubmittingAndDraftReturns() = runComposeUiTest {
        var shown by mutableStateOf(true)
        var draft by mutableStateOf("")
        setContent {
            MaterialTheme {
                if (shown) PlayerDanmakuComposer(draft, { draft = it }, 1, {}, 0xffffff, {}, false,
                    { error("unexpected submit") }, { shown = false }, {})
            }
        }
        val input = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("弹幕内容")))
        input.performTextInput("67")
        input.performKeyInput { pressKey(Key.Escape) }
        input.assertDoesNotExist()
        runOnIdle { shown = true }
        input.assertIsFocused()
        onNodeWithText("2/100").assertExists()
    }

    @Test
    fun toolsShareTheRowAndWrapAfterTwo() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(Modifier.width(321.dp)) {
                    PlayerOptionsGrid {
                        repeat(3) { PlayerOption(Icons.Rounded.Info, "操作$it") {} }
                        PlayerOption(Icons.Rounded.Info, "继续编辑弹幕草稿") {}
                    }
                }
            }
        }
        val bounds = (0..2).map { onNodeWithText("操作$it").getUnclippedBoundsInRoot() }
        assertEquals(bounds[0].top, bounds[1].top)
        assertTrue(bounds[1].left >= bounds[0].right)
        assertTrue(bounds[2].top >= bounds[0].bottom)
        val draft = onNodeWithText("继续编辑弹幕草稿").getUnclippedBoundsInRoot()
        assertTrue(draft.top >= bounds[2].bottom)
        assertTrue(draft.right - draft.left > bounds[2].right - bounds[2].left)
    }

    @Test
    fun wideComposerStylesTheDraftWithoutOpeningAnotherMenu() = runComposeUiTest {
        var mode by mutableStateOf(1)
        var color by mutableStateOf(0xffffff)
        var sent: Pair<Int, Int>? = null
        setContent {
            MaterialTheme {
                PlayerDanmakuComposer("67", {}, mode, { mode = it }, color, { color = it }, false,
                    { sent = mode to color }, {}, {}, Modifier.width(532.dp))
            }
        }
        onNodeWithContentDescription("弹幕样式").assertDoesNotExist()
        onNodeWithText("顶部").performClick().assertIsSelected()
        onNodeWithContentDescription("蓝色弹幕").performClick().assertIsSelected()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("弹幕内容"))).assertIsFocused()
        runOnIdle { assertEquals(null, sent) }
        onNodeWithContentDescription("发送弹幕").performClick()
        runOnIdle { assertEquals(5 to 0x00a0ea, sent) }
    }

    @Test
    fun compactComposerKeepsStylesAndSendReachable() = runComposeUiTest {
        var height by mutableStateOf(120.dp)
        var mode by mutableStateOf(1)
        var color by mutableStateOf(0xffffff)
        setContent {
            MaterialTheme {
                PlayerDanmakuComposer("67", {}, mode, { mode = it }, color, { color = it }, false,
                    {}, {}, {}, Modifier.width(308.dp).heightIn(max = height))
            }
        }
        onNodeWithText("底部").assertIsDisplayed().performClick()
        onNodeWithContentDescription("弹幕颜色").performClick()
        onNodeWithContentDescription("红色弹幕").performClick()
        runOnIdle {
            assertEquals(4, mode)
            assertEquals(0xfe0302, color)
            height = 62.dp
        }
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("弹幕内容"))).assertIsDisplayed()
        onNodeWithContentDescription("发送弹幕").assertIsDisplayed()
        onNodeWithContentDescription("弹幕样式").performClick()
        onNodeWithText("顶部").performClick()
        onNodeWithContentDescription("蓝色弹幕").performClick()
        runOnIdle {
            assertEquals(5, mode)
            assertEquals(0x00a0ea, color)
        }
    }
}
