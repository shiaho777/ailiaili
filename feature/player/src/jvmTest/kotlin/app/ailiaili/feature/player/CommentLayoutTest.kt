package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.CommentComposer
import app.ailiaili.core.designsystem.rememberCommentComposerFocus
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.CommentPage
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class CommentLayoutTest {
    @Test
    fun narrowDiscussionScrollsWithoutMovingTheCloseButton() = runComposeUiTest {
        assertEquals(224.dp, playerPanelWidth(224.dp))
        assertTrue(playerPanelWidth(812.dp) >= 332.dp)
        assertEquals(460.dp, playerPanelWidth(1600.dp))
        var closed = 0
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1.55f)) {
                    val scope = rememberCoroutineScope()
                    val page = CommentPage(listOf(Comment(1, "用户", "", "正文", 123456, "", 0)), 1, null)
                    val state = remember { PlayerDiscussion(scope, { _, _ -> Result.success(page) }, { _, _ -> Result.success(page) }) }
                    Column(Modifier.size(224.dp, 340.dp)) {
                        PlayerPanelHeader("评论") { closed++ }
                        PlayerComments(state, 1, 0, null, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> },
                            { _, _ -> }, {}, {}, {}, Modifier.weight(1f))
                    }
                }
            }
        }
        val close = onNodeWithContentDescription("关闭评论")
        close.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val origin = close.getUnclippedBoundsInRoot()
        onNodeWithText("热门").assertIsDisplayed()
        onNodeWithText("最新").performClick().assertIsSelected()
        onNodeWithContentDescription("刷新讨论").performScrollTo().assertIsDisplayed()
        onNodeWithText("回复").performScrollTo().assertIsDisplayed()
        assertEquals(origin, close.getUnclippedBoundsInRoot())
        close.performTouchInput { click(Offset(5f, center.y)) }
        runOnIdle { assertEquals(1, closed) }
    }

    @Test
    fun overflowTabsAndShortReplyKeepTheirActions() = runComposeUiTest {
        var sent = false
        var tab by mutableStateOf(0)
        setContent {
            MaterialTheme {
                Column(Modifier.width(220.dp)) {
                    AliStageTabs(listOf("简介", "评论 12345", "合集与分集"), tab, { tab = it })
                    Box(Modifier.height(64.dp)) {
                        CommentComposer("67", {}, "作者", false, rememberCommentComposerFocus(), {}, { sent = true })
                    }
                }
            }
        }
        onNodeWithText("合集与分集").performScrollTo().performClick().assertIsSelected()
        onNodeWithContentDescription("取消回复").assertIsDisplayed()
        onNodeWithContentDescription("发送").assertIsDisplayed().performClick()
        runOnIdle { assertTrue(sent) }
    }
}
