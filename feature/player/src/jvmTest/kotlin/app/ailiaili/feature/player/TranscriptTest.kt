package app.ailiaili.feature.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.model.SubtitleCue
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class TranscriptTest {
    private val cues = listOf(SubtitleCue(0.1, 1.0, "序幕"), SubtitleCue(3.4, 5.0, "海岸线"), SubtitleCue(6.0, 8.0, "灯塔"))

    @Test
    fun locatesCueWithOffsetAndClampsAtStart() {
        assertEquals(0L, cues.first().displayAt(-1.0))
        assertEquals(0, transcriptIndex(cues, 3000, 0.5))
        assertEquals(1, transcriptIndex(cues, 3900, 0.5))
        assertEquals(2, transcriptIndex(cues, 9900, -1.0))
    }

    @Test
    fun searchJumpAndNoteUseTheSameDisplayedTime() = runComposeUiTest {
        var jumped = -1L
        var saved = -1L to ""
        setContent {
            MaterialTheme {
                Transcript(cues, 0.4, { 0L }, { jumped = it }, { position, line -> saved = position to line }, {})
            }
        }
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索字幕"))).performTextInput("岸")
        onNodeWithText("灯塔").assertDoesNotExist()
        onNodeWithContentDescription("保存 0:03 的台词").performClick()
        runOnIdle { assertEquals(3800L to "海岸线", saved); assertEquals(-1L, jumped) }
        onNodeWithText("海岸线").performClick()
        runOnIdle { assertEquals(3800L, jumped) }
        onNodeWithText("定位当前").performClick()
        onNodeWithText("灯塔").assertIsDisplayed()
    }
}
