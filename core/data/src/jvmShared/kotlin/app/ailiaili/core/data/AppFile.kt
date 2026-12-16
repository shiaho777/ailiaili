package app.ailiaili.core.data

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

expect class AppFile {
    constructor(path: String)
    constructor(parent: AppFile, child: String)

    val name: String
    val absolutePath: String
    val parentFile: AppFile?

    fun exists(): Boolean
    fun isFile(): Boolean
    fun mkdirs()
    fun readText(): String
    fun writeText(text: String)

    /** 先写临时文件再原子替换，避免进程中断留下半个 JSON。 */
    fun writeTextAtomic(text: String)
    fun writeBytes(bytes: ByteArray)
    fun listFiles(): List<AppFile>
    fun walkFiles(): List<AppFile>
    fun deleteRecursively()
    fun lastModified(): Long
    fun length(): Long
}

internal fun File.replaceTextAtomically(text: String) {
    val target = absoluteFile
    val directory = target.parentFile ?: throw IOException("无法确定保存目录")
    directory.mkdirs()
    val tmp = Files.createTempFile(directory.toPath(), target.name + ".", ".tmp")
    try {
        tmp.toFile().writeText(text)
        try {
            Files.move(tmp, target.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp, target.toPath(), REPLACE_EXISTING)
        }
    } finally {
        tmp.toFile().delete()
    }
}
