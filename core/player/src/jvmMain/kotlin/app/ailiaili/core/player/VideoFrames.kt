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
        val src = if (source.limit() == source.capacity()) source else source.duplicate().clear()
        dest.clear()
        if (srcPitch == rowBytes && destPitch == rowBytes) {
            dest.put(0, src, 0, rowBytes * height)
        } else {
            for (row in 0 until height) dest.put(row * destPitch, src, row * srcPitch, rowBytes)
        }
        return true
    }

    private fun even(value: Int): Int = value.and(1.inv()).coerceAtLeast(2)
}
