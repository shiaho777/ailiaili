package app.ailiaili.core.player

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Data
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.BufferUtil
import java.nio.ByteBuffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class FramePump {
    private class Frame(val image: Image) {
        var readers = 0
    }

    private var pixels: Data? = null
    private var layout: ImageInfo? = null
    private var published: Frame? = null
    private val generation = MutableStateFlow(0)
    val frames = generation.asStateFlow()
    private val gate = Any()
    @Volatile private var live = true

    val frameGeneration: Int get() = generation.value

    fun sizeFor(sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> =
        VideoFrames.fit(sourceWidth, sourceHeight)

    @Synchronized
    fun publish(source: ByteBuffer, frameWidth: Int, frameHeight: Int, pitch: Int): Boolean {
        if (!live || !VideoFrames.fits(source, pitch, frameWidth, frameHeight)) return false
        val info = layout?.takeIf { it.width == frameWidth && it.height == frameHeight }
            ?: ImageInfo.makeN32(frameWidth, frameHeight, ColorAlphaType.OPAQUE)
        val rowBytes = frameWidth * 4
        val size = rowBytes * frameHeight
        val data = Data.makeUninitialized(size)
        try {
            val dest = BufferUtil.getByteBufferFromPointer(data.writableData(), size)
            if (!VideoFrames.copyRv32(source, pitch, frameWidth, frameHeight, dest, rowBytes)) return false
            val next = Frame(Image.makeRaster(info, data, rowBytes))
            pixels?.close()
            pixels = data
            layout = info
            replace(next)
            return true
        } finally {
            if (pixels !== data) data.close()
        }
    }

    private fun replace(next: Frame?) {
        val unused = synchronized(gate) {
            val old = published
            published = next
            if (next != null) generation.value++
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
        val data = pixels ?: return null
        val info = layout ?: return null
        return runCatching { Image.makeRaster(info, data, info.width * 4) }.getOrNull()
    }

    fun halt() {
        live = false
    }

    @Synchronized
    fun release() {
        halt()
        replace(null)
        pixels?.close()
        pixels = null
        layout = null
    }
}
