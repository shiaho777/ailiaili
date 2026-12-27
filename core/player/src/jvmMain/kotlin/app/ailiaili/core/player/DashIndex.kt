package app.ailiaili.core.player

import java.nio.ByteBuffer

internal class DashIndex private constructor(
    private val starts: LongArray,
    private val offsets: LongArray,
    private val endMs: Long,
) {
    fun offsetAt(positionMs: Long): Long? {
        if (positionMs < starts.first() || positionMs >= endMs) return null
        val index = starts.binarySearch(positionMs)
        return offsets[if (index >= 0) index else -index - 2]
    }

    companion object {
        fun parse(header: ByteBuffer, length: Long): DashIndex? {
            val data = header.slice()
            while (data.remaining() >= 8) {
                val start = data.position()
                val size = data.int
                val type = data.int
                if (size < 8 || size > data.limit() - start) return null
                val end = start + size
                if (type == 0x73696478) {
                    data.limit(end)
                    return parseIndex(data, length)
                }
                data.position(end)
            }
            return null
        }

        private fun parseIndex(data: ByteBuffer, length: Long): DashIndex? {
            if (data.remaining() < 24) return null
            val version = data.int ushr 24
            if (version > 1 || version == 1 && data.remaining() < 28) return null
            data.int
            val scale = data.int.toLong() and 0xffffffffL
            if (scale == 0L) return null
            fun number() = if (version == 1) data.long else data.int.toLong() and 0xffffffffL
            var time = number()
            val gap = number()
            if (gap < 0 || gap > length - data.limit()) return null
            var offset = data.limit() + gap
            val count = data.int and 0xffff
            if (count == 0 || count > data.remaining() / 12) return null
            val starts = LongArray(count)
            val offsets = LongArray(count)
            for (i in 0 until count) {
                val bytes = data.int
                val duration = data.int.toLong() and 0xffffffffL
                data.int
                if (bytes <= 0 || bytes > length - offset || duration == 0L ||
                    time < 0 || time > Long.MAX_VALUE / 1000 - duration
                ) return null
                starts[i] = time * 1000 / scale
                offsets[i] = offset
                time += duration
                offset += bytes
            }
            return DashIndex(starts, offsets, time * 1000 / scale)
        }
    }
}
