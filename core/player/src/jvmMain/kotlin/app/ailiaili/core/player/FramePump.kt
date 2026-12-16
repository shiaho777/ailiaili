package app.ailiaili.core.player

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.BufferUtil
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger

internal class FramePump {
    private class Frame(val image: Image) {
        var readers = 0
    }

    private var staging: Bitmap? = null
    private var published: Frame? = null
    private val generation = AtomicInteger(0)
    private val gate = Any()
    @Volatile private var live = true

    val frameGeneration: Int get() = generation.get()

    fun sizeFor(sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> =
        VideoFrames.fit(sourceWidth, sourceHeight)

    @Synchronized
    fun publish(source: ByteBuffer, frameWidth: Int, frameHeight: Int, pitch: Int): Boolean {
        if (!live || !VideoFrames.fits(source, pitch, frameWidth, frameHeight)) return false
        val current = staging
        val bitmap = if (current == null || current.width != frameWidth || current.height != frameHeight) {
            val next = Bitmap()
            if (!next.allocN32Pixels(frameWidth, frameHeight, true)) {
                next.close()
                return false
            }
            current?.close()
            staging = next
            next
        } else current
        val pixmap = bitmap.peekPixels() ?: return false
        pixmap.use {
            val dest = BufferUtil.getByteBufferFromPointer(it.addr, it.computeByteSize())
            if (!VideoFrames.copyRv32(source, pitch, frameWidth, frameHeight, dest, it.rowBytes)) return false
        }
        bitmap.notifyPixelsChanged()
        replace(Frame(Image.makeFromBitmap(bitmap)))
        return true
    }

    private fun replace(next: Frame?) {
        val unused = synchronized(gate) {
            val old = published
            published = next
            if (next != null) generation.incrementAndGet()
            old?.takeIf { it.readers == 0 }
        }
        unused?.image?.close()
    }

    fun withFrame(draw: (Image) -> Unit) {
        val frame = synchronized(gate) {
            published?.also { it.readers++ }
        } ?: return
        try {
            draw(frame.image)
        } finally {
            val close = synchronized(gate) {
                frame.readers--
                frame !== published && frame.readers == 0
            }
            if (close) frame.image.close()
        }
    }

    @Synchronized
    fun snapshotCopy(): Image? {
        val bitmap = staging ?: return null
        return runCatching { Image.makeFromBitmap(bitmap) }.getOrNull()
    }

    fun halt() {
        live = false
    }

    @Synchronized
    fun release() {
        halt()
        replace(null)
        staging?.close()
        staging = null
    }
}
