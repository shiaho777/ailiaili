package app.ailiaili.core.data

import app.ailiaili.core.model.MESSAGE_IMAGE_LIMIT
import app.ailiaili.core.model.ioDispatcher
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

enum class ImportKind(val limit: Int, private val label: String) {
    Image(MESSAGE_IMAGE_LIMIT, "图片"),
    Font(64 * 1024 * 1024, "字体"),
    Backup(4 * 1024 * 1024, "设置备份");

    internal fun validate(size: Long) {
        if (size > limit) throw ImportTooLarge("$label 文件超过 ${limit / 1024 / 1024} MB，请选择较小的文件")
    }
}

class ImportTooLarge internal constructor(message: String) : IOException(message)

internal fun InputStream.readLimited(kind: ImportKind, length: Long = -1): ByteArray {
    kind.validate(length)
    val chunks = ArrayList<ByteArray>()
    var size = 0
    var next = -1
    while (size < kind.limit) {
        val capacity = if (size == 0 && length > 0) length.toInt() else minOf(64 * 1024, kind.limit - size)
        val chunk = ByteArray(capacity)
        var used = 0
        if (next >= 0) chunk[used++] = next.toByte()
        while (used < capacity) {
            if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
            val count = read(chunk, used, capacity - used)
            if (count < 0) break
            if (count == 0) throw IOException("无法读取文件")
            used += count
        }
        size += used
        if (size == 0) throw IOException("文件为空")
        next = if (used == capacity) read() else -1
        if (next < 0 && chunks.isEmpty()) return if (used == capacity) chunk else chunk.copyOf(used)
        chunks += chunk
        if (next < 0) break
        kind.validate(size.toLong() + 1)
    }
    val result = ByteArray(size)
    var offset = 0
    for (chunk in chunks) {
        val count = minOf(chunk.size, size - offset)
        chunk.copyInto(result, offset, 0, count)
        offset += count
    }
    return result
}

suspend fun readImportFile(file: File, kind: ImportKind): ByteArray = runInterruptible(ioDispatcher) {
    file.inputStream().use { it.readLimited(kind, file.length()) }
}

suspend fun readSettingsBackup(file: File): String = withContext(ioDispatcher) {
    readImportFile(file, ImportKind.Backup).decodeToString()
}
