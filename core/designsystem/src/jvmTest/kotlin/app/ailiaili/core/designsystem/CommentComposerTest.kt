package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.ThemeMode
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class CommentComposerTest {
    @Test
    fun matchesParentInBothThemesAndShowsDirectActionsInNarrowSidebar() = runComposeUiTest {
        var mode by mutableStateOf(ThemeMode.Dark)
        var width by mutableIntStateOf(344)
        setContent {
            BiliTheme(mode, accentHex = "#ECECE6") {
                Box(Modifier.width(width.dp).background(MaterialTheme.colorScheme.surface).testTag("footer")) {
                    CommentComposer("", {}, null, false, rememberCommentComposerFocus(), {}, {})
                }
            }
        }
        fun checkFlat() {
            val pixels = onNodeWithTag("footer").captureToImage().toPixelMap()
            val edge = pixels[0, pixels.height / 2]
            val x = pixels.width / 2
            assertEquals(edge, pixels[x, 4])
            assertEquals(edge, pixels[x, pixels.height - 4])
            onNodeWithContentDescription("插入表情").assertIsDisplayed()
            onNodeWithContentDescription("展开输入框").assertIsDisplayed()
            onNodeWithContentDescription("发送").assertIsDisplayed().assertIsNotEnabled()
        }
        checkFlat()
        runOnIdle { mode = ThemeMode.Light; width = 232 }
        checkFlat()
    }

    @Test
    fun expandedInputKeepsSelectionAndChecksShortcutsAndLength() = runComposeUiTest {
        var draft by mutableStateOf("")
        var sending by mutableStateOf(false)
        val sent = mutableListOf<String>()
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3ECFF") {
                Box(Modifier.width(340.dp)) {
                    CommentComposer(draft, { draft = it }, null, sending, rememberCommentComposerFocus(), {},
                        { sent.add(draft); sending = true }, limit = 20, currentTime = { 83_200L })
                }
            }
        }
        val field = onNodeWithContentDescription("评论内容")
        field.performTextInput("前面中间后面")
        field.performTextInputSelection(TextRange(2, 4))
        field.assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TextSelectionRange, TextRange(2, 4)))
        onNodeWithContentDescription("展开输入框").performClick()
        field.assertIsFocused().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TextSelectionRange, TextRange(2, 4)))
        onNodeWithContentDescription("插入时间点").performClick()
        assertEquals("前面 1:23 后面", draft)
        field.performTextInput("这里")
        assertEquals("前面 1:23 这里后面", draft)
        field.performKeyInput { pressKey(Key.Enter) }
        assertTrue(draft.contains('\n'))
        assertTrue(sent.isEmpty())
        field.performTextReplacement("长".repeat(21))
        onNodeWithText("超出 1 字").assertIsDisplayed()
        onNodeWithContentDescription("发送").assertIsNotEnabled()
        field.performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.Enter) } }
        assertTrue(sent.isEmpty())
        field.performTextReplacement("恰".repeat(20))
        onNodeWithContentDescription("发送").assertIsEnabled()
        mainClock.autoAdvance = false
        field.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Enter) } }
        mainClock.advanceTimeBy(64)
        onNodeWithContentDescription("正在发送").assertIsNotEnabled()
        field.performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.Enter) } }
        assertEquals(listOf("恰".repeat(20)), sent)
        runOnIdle { sending = false }
        mainClock.autoAdvance = true
        field.performTextReplacement("新评论")
        field.performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.Enter) } }
        assertEquals(listOf("恰".repeat(20), "新评论"), sent)
        sending = false
    }

    @Test
    fun replyContextAndCancelRestoreTheOriginalDraft() = runComposeUiTest {
        var replying by mutableStateOf(true)
        var reply by mutableStateOf("")
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                Box(Modifier.width(325.dp)) {
                    CommentComposer(if (replying) reply else "之前的评论", { reply = it },
                        if (replying) "小云" else null, false, rememberCommentComposerFocus(),
                        { replying = false }, {}, quote = "原文")
                }
            }
        }
        onNodeWithText("原文").assertIsDisplayed()
        onNodeWithContentDescription("回复 @小云").performTextInput("回复草稿")
        onNodeWithContentDescription("取消回复").performClick()
        onNodeWithContentDescription("评论内容").assertIsFocused().assertTextContains("之前的评论")
        onNodeWithText("原文").assertDoesNotExist()
        assertEquals("回复草稿", reply)
    }

    @Test
    fun insertAtCursorAvoidsDuplicateSpacesAndSupportsHourLongVideos() {
        val value = TextFieldValue("前 后", TextRange(2))
        assertEquals("前 1:02:03 后", value.insertAtSelection(value.momentText(3723000L)).text)
        val selection = TextFieldValue("赞和花", TextRange(3, 1))
        assertEquals(TextFieldValue("赞[星星]", TextRange(5)), selection.insertAtSelection("[星星]"))
    }
}
