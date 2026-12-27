package app.ailiaili.core.player

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoFramesTest {
    @Test
    fun fitKeeps720() {
        assertEquals(1280 to 720, VideoFrames.fit(1280, 720, 1920))
    }

    @Test
    fun fitDownscales4kTo1080() {
        assertEquals(1920 to 1080, VideoFrames.fit(3840, 2160, 1920))
    }

    @Test
    fun copiesTightRows() {
        val src = ByteBuffer.wrap(
            byteArrayOf(
                1, 2, 3, 4, 5, 6, 7, 8,
                9, 10, 11, 12, 13, 14, 15, 16,
            ),
        )
        val dest = ByteBuffer.allocate(16)
        VideoFrames.copyRv32(src, srcPitch = 8, width = 2, height = 2, dest = dest, destPitch = 8)
        dest.clear()
        val out = ByteArray(16)
        dest.get(out)
        assertContentEquals(
            byteArrayOf(
                1, 2, 3, 4, 5, 6, 7, 8,
                9, 10, 11, 12, 13, 14, 15, 16,
            ),
            out,
        )
    }

    @Test
    fun shrinksAfterLargeFrameWithPadding() {
        val bigPitch = 8
        val big = ByteBuffer.allocate(bigPitch * 2)
        VideoFrames.copyRv32(big, srcPitch = bigPitch, width = 2, height = 2, dest = ByteBuffer.allocate(bigPitch * 2), destPitch = bigPitch)

        val src = ByteBuffer.wrap(
            byteArrayOf(
                1, 2, 3, 4, 9, 9, 9, 9,
                5, 6, 7, 8, 9, 9, 9, 9,
            ),
        )
        val dest = ByteBuffer.allocate(8)
        VideoFrames.copyRv32(src, srcPitch = 8, width = 1, height = 2, dest = dest, destPitch = 4)
        dest.clear()
        val out = ByteArray(8)
        dest.get(out)
        assertContentEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8), out)
    }

    @Test
    fun skipsSourcePaddingAndKeepsDestPacked() {
        val src = ByteBuffer.wrap(
            byteArrayOf(
                1, 2, 3, 4, 9, 9, 9, 9,
                5, 6, 7, 8, 9, 9, 9, 9,
            ),
        )
        val dest = ByteBuffer.allocate(8)
        VideoFrames.copyRv32(src, srcPitch = 8, width = 1, height = 2, dest = dest, destPitch = 4)
        dest.clear()
        val out = ByteArray(8)
        dest.get(out)
        assertContentEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8), out)
    }

    @Test
    fun handlesDifferentPitchesWithoutTrailingPadding() {
        val src = ByteBuffer.wrap(byteArrayOf(1, 2, 3, 4, 0, 5, 6, 7, 8))
        src.position(3)
        val dest = ByteBuffer.wrap(ByteArray(10) { 9 })
        assertTrue(VideoFrames.copyRv32(src, 5, 1, 2, dest, 6))
        assertEquals(3, src.position())
        assertEquals(0, dest.position())
        assertContentEquals(byteArrayOf(1, 2, 3, 4, 9, 9, 5, 6, 7, 8), dest.array())
    }

    @Test
    fun rejectsBrokenLayoutsBeforeWriting() {
        val src = ByteBuffer.allocate(16)
        val dest = ByteBuffer.wrap(ByteArray(16) { 5 })
        assertFalse(VideoFrames.copyRv32(src, 9, 2, 2, dest, 8))
        assertFalse(VideoFrames.copyRv32(src, 8, 2, 2, dest, 9))
        assertFalse(VideoFrames.copyRv32(src, 7, 2, 2, dest, 8))
        assertFalse(VideoFrames.copyRv32(src, 8, Int.MAX_VALUE, Int.MAX_VALUE, dest, 8))
        assertContentEquals(ByteArray(16) { 5 }, dest.array())
    }

    @Test
    fun snapshotOwnsItsPixelsAfterTheDecoderReusesItsBufferAndShutsDown() {
        val pump = FramePump()
        val source = ByteBuffer.allocateDirect(16)
        pump.publish(source, 2, 2, 8)
        checkNotNull(pump.snapshotCopy()).use { image ->
            val before = image.encodeToData()!!.use { it.bytes }
            repeat(4) { source.putInt(-1) }
            pump.publish(source, 2, 2, 8)
            pump.release()
            assertContentEquals(before, image.encodeToData()!!.use { it.bytes })
        }
    }

    @Test
    fun holdsIndependentFramesAndIgnoresTruncatedResizes() {
        val pump = FramePump()
        try {
            val pixels = ByteBuffer.allocateDirect(16)
            pump.publish(pixels, 2, 2, 8)
            pump.withFrame { original ->
                val before = original.encodeToData()!!.use { it.bytes }
                repeat(4) { pixels.putInt(-1) }
                pump.publish(pixels, 2, 2, 8)
                assertFalse(pump.publish(pixels, 4, 4, 16))
                assertEquals(2, pump.frameGeneration)
                assertContentEquals(before, original.encodeToData()!!.use { it.bytes })
                pump.snapshotCopy()!!.use { copy ->
                    assertEquals(2, copy.width)
                    assertFalse(before.contentEquals(copy.encodeToData()!!.use { it.bytes }))
                }
            }
        } finally {
            pump.release()
        }
    }
}
