package app.ailiaili.core.player

import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class FramePumpHaltTest {
    @Test
    fun redrawOnlyWhileTheSameOpeningIsStillWaiting() = runBlocking {
        var rendered = 0
        val redraw = OpeningRedraw { rendered++ }
        var active = true
        val ready = launch(start = CoroutineStart.UNDISPATCHED) { redraw.ifDelayed { active } }
        active = false
        ready.join()
        val disposed = launch(start = CoroutineStart.UNDISPATCHED) { redraw.ifDelayed { true } }
        disposed.cancelAndJoin()
        redraw.ifDelayed { false }
        assertEquals(0, rendered)
        redraw.ifDelayed { true }
        assertEquals(1, rendered)
    }

    @Test
    fun publisherDoesNotWaitForDrawOrCloseItsImage() {
        val pump = FramePump()
        val buffer = ByteBuffer.allocateDirect(64)
        val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
        try {
            pump.publish(buffer, 2, 2, 8)
            pump.withFrame { held ->
                val task = worker.submit {
                    repeat(250) { index ->
                        val size = if (index % 3 == 0) 4 else 2
                        pump.publish(buffer.clear(), size, size, size * 4)
                    }
                    pump.release()
                }
                task.get(5, java.util.concurrent.TimeUnit.SECONDS)
                assertFalse(held.isClosed)
                assertEquals(2, held.width)
            }
            assertEquals(251, pump.frameGeneration)
        } finally {
            worker.shutdownNow()
            pump.release()
        }
    }

    @Test
    fun resizeAndReleaseDeferClosingUntilTheLastDrawFinishes() {
        val pump = FramePump()
        val buffer = ByteBuffer.allocateDirect(64)
        pump.publish(buffer, 2, 2, 8)
        lateinit var first: org.jetbrains.skia.Image
        pump.withFrame { image ->
            first = image
            pump.withFrame {
                pump.publish(buffer.clear(), 4, 4, 16)
                assertFalse(it.isClosed)
                assertEquals(2, it.width)
            }
            assertFalse(image.isClosed)
            pump.withFrame {
                pump.release()
                assertEquals(4, it.width)
                assertFalse(it.isClosed)
            }
            assertFalse(image.isClosed)
        }
        assertTrue(first.isClosed)
        pump.withFrame { error("frame survived release") }
    }

    @Test
    fun failedDrawReturnsItsFrame() {
        val pump = FramePump()
        pump.publish(ByteBuffer.allocateDirect(16), 2, 2, 8)
        lateinit var frame: org.jetbrains.skia.Image
        assertFailsWith<IllegalStateException> {
            pump.withFrame { frame = it; error("draw interrupted") }
        }
        pump.release()
        assertTrue(frame.isClosed)
    }

    @Test
    fun haltDropsLaterFrames() {
        val pump = FramePump()
        pump.halt()
        val source = ByteBuffer.allocate(16)
        pump.publish(source, 2, 2, 8)
        assertEquals(0, pump.frameGeneration)
    }
}
