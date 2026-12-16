package app.ailiaili.core.player

import java.nio.ByteBuffer
import kotlin.math.min

internal object VideoFrames {
    const val MAX_EDGE = 1920

    fun fit(srcW: Int, srcH: Int, maxEdge: Int = MAX_EDGE): Pair<Int, Int> {
        if (srcW <= 0 || srcH <= 0) return 2 to 2
        if (srcW <= maxEdge && srcH <= maxEdge) {
            return even(srcW) to even(srcH)
        }
        val scale = min(maxEdge.toDouble() / srcW, maxEdge.toDouble() / srcH)
        return even((srcW * scale).toInt()) to even((srcH * scale).toInt())
    }

    fun fits(buffer: ByteBuffer, pitch: Int, width: Int, height: Int): Boolean {
        val bytes = width * 4L
        return width > 0 && height > 0 && pitch >= bytes && (height - 1L) * pitch + bytes <= buffer.capacity()
    }

    fun copyRv32(
        source: ByteBuffer,
        srcPitch: Int,
        width: Int,
        height: Int,
        dest: ByteBuffer,
        destPitch: Int,
    ): Boolean {
        if (!fits(source, srcPitch, width, height) || !fits(dest, destPitch, width, height)) return false
        val rowBytes = width * 4
        val src = source.duplicate().apply { clear() }
        dest.clear()
        if (srcPitch == rowBytes && destPitch == rowBytes) {
            src.limit(rowBytes * height)
            dest.put(src)
        } else {
            for (row in 0 until height) {
                val offset = row * srcPitch
                src.limit(offset + rowBytes)
                src.position(offset)
                dest.position(row * destPitch)
                dest.put(src)
            }
        }
        dest.position(0)
        return true
    }

    private fun even(value: Int): Int = value.and(1.inv()).coerceAtLeast(2)
}
