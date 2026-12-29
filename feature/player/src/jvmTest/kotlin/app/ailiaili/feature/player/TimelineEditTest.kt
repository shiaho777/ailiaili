package app.ailiaili.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.ShotFrame
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class TimelineEditTest {
    @Test
    fun previewUsesTheActualCellAndFitsInsideNarrowBounds() {
        val bounds = IntSize(160, 90)
        assertEquals(IntSize(51, 90), IntSize(90, 160).fitInside(bounds))
        assertEquals(IntSize(120, 90), IntSize(320, 240).fitInside(bounds))
        assertEquals(bounds, IntSize(320, 180).fitInside(bounds))
        assertEquals(IntSize(80, 45), bounds.fitInside(IntSize(80, 90)))
        val frame = ShotFrame("sheet", 2, 1, 0, 0, 3, 2)
        assertEquals(ShotCrop(IntOffset(180, 160), IntSize(90, 160)), frame.crop(270, 320))
        val clipped = frame.copy(cellWidth = 160, cellHeight = 90)
        assertEquals(IntSize(120, 90), clipped.crop(440, 180)?.size)
        assertNull(clipped.crop(320, 180))
    }

    @Test
    fun handlesPreviewWithoutSeekingAndCommitOnlyOnce() = runComposeUiTest {
        val original = 10000L to 50000L
        var range by mutableStateOf(original)
        var edit by mutableStateOf<LoopEdit?>(null)
        val changes = mutableListOf<Pair<Long, Long>>()
        setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp)) {
                    LoopEditor(range, 60000L, edit, { edit = it }) {
                        changes += it
                        range = it
                    }
                }
            }
        }
        val a = onNodeWithContentDescription("循环 A 点")
        val b = onNodeWithContentDescription("循环 B 点")
        a.performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(center.x + 45f, center.y))
        }
        runOnIdle {
            assertTrue(checkNotNull(edit).position > original.first)
            assertTrue(changes.isEmpty())
        }
        a.performMouseInput { release() }
        runOnIdle {
            assertNull(edit)
            assertEquals(range, changes.single())
            assertEquals(original.second, range.second)
        }
        b.performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(center.x - 10f, center.y))
            moveTo(Offset(center.x, height * 4f))
            release()
        }
        runOnIdle {
            assertNull(edit)
            assertEquals(1, changes.size)
        }
        b.performSemanticsAction(SemanticsActions.RequestFocus)
        b.performKeyInput { pressKey(Key.DirectionLeft) }
        runOnIdle { assertEquals(49000L, changes.last().second) }
    }

    @Test
    fun resizingCancelsLoopDragAndLeavesTheOverlappingPlayheadUsable() = runComposeUiTest {
        val progress = TransportProgress().apply {
            duration = 60000L
            position = 30000L
        }
        var width by mutableStateOf(560.dp)
        val seeks = mutableListOf<Long>()
        val edits = mutableListOf<Pair<Long, Long>>()
        var scrubbing = false
        setContent {
            MaterialTheme {
                Box(Modifier.size(width, 220.dp), contentAlignment = Alignment.BottomCenter) {
                    PlayerTransport(
                        progress, live = false, playing = false, ended = false,
                        onScrubbing = { scrubbing = it }, onSeek = { seeks += it },
                        returnOrigin = null, onReturn = {}, onTogglePlay = {}, volumeControl = {},
                        fullscreen = false, compact = false, mediaKey = "test", speed = 1f,
                        notes = emptyList(), onJump = {}, theater = false, onTheater = null,
                        actions = {}, onToggleFullscreen = {}, abRange = 30000L to 45000L,
                        onLoopChange = { edits += it },
                    )
                }
            }
        }
        val handle = onNodeWithContentDescription("循环 A 点")
        handle.performMouseInput { moveTo(center); press() }
        onNodeWithText("A  0:30").assertIsDisplayed()
        runOnIdle {
            assertTrue(scrubbing)
            width = 340.dp
        }
        handle.performMouseInput { release() }
        runOnIdle {
            assertFalse(scrubbing)
            assertTrue(edits.isEmpty())
            assertTrue(seeks.isEmpty())
        }
        onNodeWithContentDescription("播放进度").performMouseInput { click(center) }
        runOnIdle {
            assertEquals(listOf(30000L), seeks)
            assertTrue(edits.isEmpty())
        }
    }

    @Test
    fun endpointsKeepTheStrictMinimumGap() {
        val range = 1000L to 3000L
        val a = LoopEdit(true, range)
        val b = LoopEdit(false, range)
        assertEquals(1999L, a.move(2000, 4000).position)
        assertEquals(2001L, b.move(-2000, 4000).position)
        assertEquals(0L, a.move(-4000, 4000).position)
        assertEquals(4000L, b.move(4000, 4000).position)
    }
}
