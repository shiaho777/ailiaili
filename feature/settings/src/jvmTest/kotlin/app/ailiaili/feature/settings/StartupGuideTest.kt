package app.ailiaili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class StartupGuideTest {
    private val statement = "使用前请阅读。\n\n1. 非官方与无授权\n\n" + "正文。\n\n".repeat(40) + "声明结束"

    @Test
    fun readingAndReturningDoNotAccept() = runComposeUiTest {
        var accepts = 0
        var exits = 0
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.size(360.dp, 580.dp)) {
                    StartupGuide(statement, onDismiss = { exits++ }, onAccept = { accepts++ })
                }
            }
        }
        onNodeWithText("欢迎使用 ailiaili").assertIsDisplayed()
        onNodeWithText("查看完整声明").performScrollTo().performClick()
        onNodeWithText("声明结束").performScrollTo().assertIsDisplayed()
        onNodeWithContentDescription("返回首次启动说明").performClick()
        onNodeWithText("不同意并退出").performClick()
        runOnIdle {
            assertEquals(0, accepts)
            assertEquals(1, exits)
        }
        onNodeWithText("同意声明并开始").performClick()
        runOnIdle { assertEquals(1, accepts) }
    }

    @Test
    fun reviewCanOnlyReadOrClose() = runComposeUiTest {
        var closes = 0
        setContent {
            MaterialTheme { StartupGuide(statement, onDismiss = { closes++ }) }
        }
        onNodeWithText("同意声明并开始").assertDoesNotExist()
        onNodeWithText("不同意并退出").assertDoesNotExist()
        onNodeWithText("查看完整声明").performScrollTo().performClick()
        onNodeWithText("完整使用声明").assertIsDisplayed()
        onNodeWithText("返回说明").performClick()
        onNodeWithText("关闭").performClick()
        runOnIdle { assertEquals(1, closes) }
    }
}
