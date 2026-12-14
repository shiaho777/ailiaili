package app.ailiaili.feature.player

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerOutcomeTest {
    @Test
    fun cancelLeavesOnlyReplayAndErrorTakesPriority() = runComposeUiTest {
        var next by mutableStateOf<String?>("下一条视频")
        var error by mutableStateOf<String?>(null)
        var replayed = 0
        var advanced = 0
        setContent {
            MaterialTheme {
                Box(Modifier.size(640.dp, 360.dp)) {
                    PlayerOutcome(error, next, 4, { replayed++ }, { advanced++ }, { next = null }, { error = null })
                }
            }
        }
        onNodeWithText("下一条视频").assertIsDisplayed()
        onNodeWithText("立即播放").performClick()
        onNodeWithText("取消").performClick()
        onNodeWithText("立即播放").assertDoesNotExist()
        onNodeWithText("已播完").assertDoesNotExist()
        onNodeWithText("重播").assertWidthIsAtLeast(44.dp).performClick()
        runOnIdle {
            assertEquals(1, replayed)
            assertEquals(1, advanced)
            error = "暂时无法播放"
        }
        onNodeWithText("重播").assertDoesNotExist()
        onNodeWithText("重试").performClick()
        onNodeWithText("重播").assertIsDisplayed()
    }

    @Test
    fun narrowCountdownKeepsAllActionsAboveTheTimeline() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(Modifier.size(320.dp, 180.dp).testTag("stage")) {
                    PlayerOutcome(null, "长标题".repeat(30), 3, {}, {}, {}, {})
                }
            }
        }
        val stage = onNodeWithTag("stage").fetchSemanticsNode().boundsInRoot
        val actions = listOf("重播", "立即播放", "取消").map {
            onNodeWithText(it).assertIsDisplayed().assertWidthIsAtLeast(44.dp).fetchSemanticsNode().boundsInRoot
        }
        assertTrue(actions.zipWithNext().all { (a, b) -> a.right <= b.left })
        assertTrue(actions.all { it.left >= stage.left && it.right <= stage.right && it.bottom <= stage.height * .62f })
    }

    @Test
    fun miniPlayerLeavesTheTitleBarClear() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(Modifier.size(240.dp, 135.dp).testTag("mini")) {
                    PlayerOutcome(null, "即将播放", 3, {}, {}, {}, {}, mini = true)
                }
            }
        }
        val stage = onNodeWithTag("mini").fetchSemanticsNode().boundsInRoot
        listOf("重播", "立即播放", "取消").forEach {
            val action = onNodeWithText(it).assertIsDisplayed().assertWidthIsAtLeast(44.dp).fetchSemanticsNode().boundsInRoot
            assertTrue(action.top > stage.height / 3 && action.bottom <= stage.bottom)
        }
    }

    @Test
    fun resumeAndSkipActionsUseTheCurrentCallback() = runComposeUiTest {
        val interaction = MutableInteractionSource()
        var resume by mutableStateOf(true)
        val actions = mutableListOf<String>()
        setContent {
            MaterialTheme {
                val label = if (resume) "从头播放" else "撤回"
                PlayerNotice(if (resume) "已续播至 1:13" else "已跳过片头", label, interaction) {
                    actions.add(label)
                    resume = false
                }
            }
        }
        onNodeWithText("从头播放").performClick()
        onNodeWithText("撤回").performClick()
        assertEquals(listOf("从头播放", "撤回"), actions)
    }
}
