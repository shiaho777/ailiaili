package app.ailiaili.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.ViewChapter
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class SeekGesturesTest {
    @Test
    fun burstUsesOriginalPositionAndCancelsOnOtherGesturesOrMedia() = runComposeUiTest {
        mainClock.autoAdvance = false
        lateinit var sequence: TapSeekSequence
        setContent {
            val scope = rememberCoroutineScope()
            sequence = remember { TapSeekSequence(scope, 10) }
        }
        val seeks = mutableListOf<Long>()
        fun tap(time: Long, paired: Boolean = false, direction: Int = 1, tag: String = "a", position: Long = 5000L) =
            runOnIdle {
                sequence.press(direction, time, tag)
                sequence.release(direction, time + 20, tag, paired, position, 40000L) { seeks += it }
            }
        assertEquals(10, tap(100, true))
        assertEquals(listOf(15000L), seeks)
        assertEquals(20, tap(240, position = 15000L))
        mainClock.advanceTimeBy(150)
        assertEquals(30, tap(390, position = 0L))
        mainClock.advanceTimeBy(170)
        assertEquals(listOf(15000L), seeks)
        mainClock.advanceTimeBy(80)
        assertEquals(listOf(15000L, 35000L), seeks)
        assertEquals(10, tap(700, true, position = 39000L))
        assertEquals(20, tap(800))
        assertNull(tap(910, direction = -1))
        assertEquals(10, tap(1030, true, -1))
        assertEquals(20, tap(1140, direction = -1))
        assertNull(tap(1250, direction = -1, tag = "b"))
        tap(1390, true)
        tap(1500)
        runOnIdle { sequence.cancel() }
        mainClock.advanceTimeBy(300)
        assertEquals(listOf(15000L, 35000L, 40000L, 0L, 15000L), seeks)
    }

    @Test
    fun chapterPulseRequiresTouchDragAndLimitsRapidCrossings() = runComposeUiTest {
        val chapters = listOf(0, 3, 4, 5, 8).map { ViewChapter(it, it + 1, "测试") }
        val crossings = ChapterCrossings(chapters)
        assertFalse(crossings.crossed(2500, 2999, 0))
        assertTrue(crossings.crossed(2999, 3000, 10))
        assertFalse(crossings.crossed(3000, 5500, 60))
        assertTrue(crossings.crossed(5500, 2800, 101))
        var count = 0
        setContent { Box(Modifier.size(320.dp, 40.dp).testTag("track").chapterHaptics(chapters, 10000) { count++ }) }
        val track = onNodeWithTag("track")
        track.performTouchInput { click(center) }
        track.performMouseInput { moveTo(Offset(1f, center.y)); moveTo(Offset(width - 1f, center.y)) }
        runOnIdle { assertEquals(0, count) }
        track.performTouchInput {
            down(Offset(width * .1f, center.y))
            moveTo(Offset(width * .7f, center.y))
            up()
        }
        runOnIdle { assertEquals(1, count) }
    }
}
