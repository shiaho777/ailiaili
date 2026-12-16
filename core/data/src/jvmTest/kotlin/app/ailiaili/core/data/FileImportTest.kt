package app.ailiaili.core.data

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking

class FileImportTest {
    @Test
    fun oversizedStreamsStopAfterOneExtraByteEvenWithWrongMetadata() {
        val kind = ImportKind.Image
        val stream = object : InputStream() {
            var count = 0
            override fun read(): Int {
                count++
                return 7
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                count += length
                return length
            }
        }
        assertFailsWith<ImportTooLarge> { stream.readLimited(kind, Long.MAX_VALUE) }
        assertEquals(0, stream.count)
        assertFailsWith<ImportTooLarge> { stream.readLimited(kind, 1) }
        assertEquals(kind.limit + 1, stream.count)
    }

    @Test
    fun unknownSizesShortReadsAndInaccurateLengthsPreserveEveryByte() {
        val bytes = ByteArray(131_071) { it.toByte() }
        for (length in listOf(-1L, 0L, 2L, 65536L, bytes.size.toLong(), 150000L)) {
            val stream = object : ByteArrayInputStream(bytes) {
                override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(len, 79))
            }
            assertContentEquals(bytes, stream.readLimited(ImportKind.Font, length))
        }
        assertFailsWith<IOException> { ByteArrayInputStream(byteArrayOf()).readLimited(ImportKind.Image) }
    }

    @Test
    fun acceptsExactLimitAndRejectsLargerFiles() = runBlocking {
        val file = Files.createTempFile("file-import", ".json").toFile()
        try {
            val data = ByteArray(ImportKind.Backup.limit) { it.toByte() }
            file.writeBytes(data)
            assertContentEquals(data, readImportFile(file, ImportKind.Backup))
            file.appendBytes(byteArrayOf(1))
            assertFailsWith<ImportTooLarge> { readSettingsBackup(file) }
            file.writeText("配置")
            assertEquals("配置", readSettingsBackup(file))
        } finally {
            file.delete()
        }
    }
}
