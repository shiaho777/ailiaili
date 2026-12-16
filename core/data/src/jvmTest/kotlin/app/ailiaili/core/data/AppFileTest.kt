package app.ailiaili.core.data

import java.io.File
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppFileTest {
    @Test
    fun atomicWriteAcceptsRelativeFileWithoutExplicitParent() {
        val path = File("ailiaili-${UUID.randomUUID()}.json")
        assertTrue(path.createNewFile())
        try {
            val file = AppFile(path.name)
            file.writeTextAtomic("初始")
            assertEquals("初始", file.readText())
            file.writeTextAtomic("已替换")
            assertEquals("已替换", path.readText())
        } finally {
            path.delete()
        }
    }
}
