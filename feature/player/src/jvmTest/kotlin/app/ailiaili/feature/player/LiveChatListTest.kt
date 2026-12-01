package app.ailiaili.feature.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.network.LiveDanmaku
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class LiveChatListTest {
    @Test
    fun onlyNamesWithAUidOpenProfiles() = runComposeUiTest {
        val uid = 987654321012345L
        val messages = listOf(
            LiveDanmaku(text = "你好", user = "发言用户", uid = uid),
            LiveDanmaku(text = "晚上好", user = "访客"),
        )
        var openedUid: Long? = null
        setContent {
            MaterialTheme {
                LiveChatList(messages) { openedUid = it }
            }
        }

        onNodeWithText("访客").assertExists()
        onNode(hasText("访客") and hasClickAction()).assertDoesNotExist()
        onNodeWithText("发言用户").performClick()
        runOnIdle { assertEquals(uid, openedUid) }
    }
}
