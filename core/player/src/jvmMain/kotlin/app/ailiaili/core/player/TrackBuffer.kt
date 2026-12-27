package app.ailiaili.core.player

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

internal class TrackBuffer(
    private val input: InputStream,
    private val length: Long,
    bufferBytes: Int,
) : AutoCloseable {
    private companion object {
        const val CHUNK_BYTES = 8192
        const val MAX_SLOTS = 4 * 1024 * 1024 / CHUNK_BYTES

        fun slotsFor(bytes: Int) = (bytes / CHUNK_BYTES).coerceIn(2, MAX_SLOTS)
    }

    private class Chunk {
        val bytes = ByteArray(CHUNK_BYTES)
        var count = 0
        var error: IOException? = null

        fun read(input: InputStream, remaining: Long) {
            count = input.read(bytes, 0, minOf(bytes.size.toLong(), remaining).toInt())
            if (count <= 0) throw IOException("Replay source ended early")
        }
    }

    @Volatile private var slots = slotsFor(bufferBytes)
    private val ready = ArrayBlockingQueue<Chunk>(MAX_SLOTS)
    private val free = ArrayBlockingQueue<Chunk>(MAX_SLOTS)
    private val first = Chunk()
    private var reader: Future<*>? = null

    fun start(
        readers: ExecutorService,
        opening: CountDownLatch? = null,
        verifyPrefix: Boolean = false,
        sampleBytes: Int = 0,
        onSample: (() -> Unit)? = null,
    ): TrackBuffer {
        if (verifyPrefix) {
            val prefix = minOf(length, CHUNK_BYTES.toLong()).toInt()
            first.count = input.readNBytes(first.bytes, 0, prefix)
            if (first.count != prefix) throw IOException("Incomplete opening bytes")
        } else {
            first.read(input, length)
        }
        val target = minOf(length, sampleBytes.toLong())
        var measuring = onSample != null
        fun finishSample() {
            if (measuring) {
                measuring = false
                onSample?.invoke()
            }
        }
        if (first.count >= target) finishSample()
        if (first.count.toLong() == length) return this
        reader = try {
            readers.submit {
                var remaining = length - first.count
                var allocated = 1
                var waiting = opening
                while (remaining > 0 && !Thread.currentThread().isInterrupted) {
                    if (waiting != null && length - remaining >= 512 * 1024) {
                        waiting.await(250, TimeUnit.MILLISECONDS)
                        waiting = null
                    }
                    if (measuring && allocated >= slots && free.isEmpty()) finishSample()
                    while (allocated > slots) {
                        free.take()
                        allocated--
                    }
                    val chunk = free.poll() ?: if (allocated < slots) Chunk().also { allocated++ } else free.take()
                    try {
                        chunk.read(input, remaining)
                        remaining -= chunk.count
                        if (measuring && length - remaining >= target) finishSample()
                    } catch (error: Exception) {
                        chunk.error = error as? IOException ?: IOException(error)
                        ready.put(chunk)
                        break
                    }
                    ready.put(chunk)
                }
            }
        } catch (_: RejectedExecutionException) {
            finishSample()
            null
        }
        return this
    }

    fun transfer(output: OutputStream, bufferBytes: Int, store: (ByteArray, Int, Long) -> Unit) {
        slots = slotsFor(bufferBytes)
        try {
            var remaining = length
            while (remaining > 0) {
                val chunk = when {
                    remaining == length -> first
                    reader == null -> first.apply { read(input, remaining) }
                    else -> ready.take()
                }
                chunk.error?.let { throw it }
                store(chunk.bytes, chunk.count, length - remaining)
                output.write(chunk.bytes, 0, chunk.count)
                if (remaining == length) output.flush()
                remaining -= chunk.count
                if (reader != null) free.add(chunk)
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Replay request interrupted")
        }
    }

    override fun close() {
        reader?.cancel(true)
    }
}
