package app.ailiaili.feature.player

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.formatClock
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerFeedbackTest {
    @Test
    fun returnPinFollowsThePreviousPositionAndStaysInTheLane() = runComposeUiTest {
        var position by mutableStateOf(0L)
        val returns = mutableListOf<Long>()
        val interaction = MutableInteractionSource()
        setContent {
            MaterialTheme {
                Box(Modifier.size(172.dp, 48.dp).testTag("lane")) {
                    SeekReturnPin(JumpOrigin(position, 7200000L, "video"), interaction) { returns += it }
                }
            }
        }
        val lane = onNodeWithTag("lane").fetchSemanticsNode().boundsInRoot
        val positions = listOf(0L, 58000L, 3600000L, 7199999L)
        for (time in positions) {
            runOnIdle { position = time }
            val pin = onNodeWithContentDescription("回到 ${formatClock(time)}").assertIsDisplayed()
            val bounds = pin.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.left >= lane.left && bounds.right <= lane.right)
            when (time) {
                0L -> assertEquals(lane.left, bounds.left)
                3600000L -> assertTrue(abs(lane.center.x - bounds.center.x) <= 1f)
                7199999L -> assertEquals(lane.right, bounds.right)
            }
            pin.performClick()
        }
        assertEquals(positions, returns)
    }

    @Test
    fun quickToggleReplacesThePreviousCueAndFinishesWithinHalfASecond() = runComposeUiTest {
        mainClock.autoAdvance = false
        var cue by mutableStateOf(PlaybackCue.Play)
        val finished = mutableListOf<PlaybackCue>()
        setContent {
            val current = cue
            Box(Modifier.size(300.dp, 180.dp)) {
                key(current) { PlayerFeedback(current, 10) { finished += current } }
            }
        }
        mainClock.advanceTimeBy(200)
        cue = PlaybackCue.Pause
        mainClock.advanceTimeBy(300)
        assertTrue(finished.isEmpty())
        mainClock.advanceTimeBy(200)
        assertEquals(listOf(PlaybackCue.Pause), finished)
    }
}
