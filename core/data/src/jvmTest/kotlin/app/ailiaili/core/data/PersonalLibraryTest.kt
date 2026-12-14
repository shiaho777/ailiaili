package app.ailiaili.core.data

import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.VideoItem
import java.nio.file.Files
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class PersonalLibraryTest {
    private val entry = ResumePlayback(VideoItem(bvid = "BV123", cid = 1, title = "片段"), "开场", 3, 0, 30000)
    private val pin = PinnedSearch("主题曲", ContentKind.Video, "pubdate")

    @Test
    fun savesAcrossRestartsAndEditsByPartAndSecond() = withFile { file ->
        val store = PersonalLibrary(file)
        val start = TimeNote(entry, "")
        val other = TimeNote(entry.copy(video = entry.video.copy(cid = 2)), "下一段")
        val end = TimeNote(entry.copy(positionMs = 29_999), "片尾")
        val edited = TimeNote(entry.copy(positionMs = 900), "开头")
        runBlocking {
            val pinning = async { store.pin(pin, true) }
            assertTrue(store.save(start))
            assertTrue(store.save(other))
            assertTrue(store.save(end))
            assertTrue(store.save(edited))
            assertTrue(pinning.await())
            assertTrue(store.pin(pin, true))
        }
        val restored = PersonalLibrary(file)
        assertEquals(listOf(edited, end, other), restored.notes.value)
        assertEquals(listOf(pin), restored.searches.value)
        runBlocking {
            assertTrue(restored.remove(edited))
            assertTrue(restored.pin(pin, false))
        }
        assertEquals(listOf(end, other), PersonalLibrary(file).notes.value)
        assertTrue(PersonalLibrary(file).searches.value.isEmpty())
    }

    @Test
    fun preservesPinsNotesAndSearchesWithLegacyLayout() = withFile { file ->
        file.writeTextAtomic("""{"quickActions":["Later"],"pinnedFolders":["4"]}""")
        val store = PersonalLibrary(file)
        assertEquals(listOf(4L), store.pinnedFolders.value)
        val note = TimeNote(entry, "笔记")
        runBlocking {
            assertTrue(store.save(note))
            assertTrue(store.pinFolder(4, true))
            assertTrue(store.pinRegion(1008, true))
            assertTrue(store.pinRegion(1005, true))
            assertTrue(store.pinFolder(8, true))
            assertTrue(store.pinFolder(4, true))
            assertTrue(store.pin(pin, true))
        }
        val restored = PersonalLibrary(file)
        assertEquals(listOf(1005, 1008), restored.pinnedRegions.value)
        assertTrue(runBlocking { restored.pinRegion(1005, false) })
        assertEquals(listOf(1008), PersonalLibrary(file).pinnedRegions.value)
        assertEquals(listOf(4L, 8L), restored.pinnedFolders.value)
        assertEquals(listOf(note), restored.notes.value)
        assertEquals(listOf(pin), restored.searches.value)
        assertTrue(runBlocking { restored.pinFolder(4, false) })
        assertEquals(listOf(8L), PersonalLibrary(file).pinnedFolders.value)
    }

    @Test
    fun failedReadsDoNotReplaceExistingData() = withFile { file ->
        file.writeTextAtomic("bad data")
        val store = PersonalLibrary(file)
        assertFalse(runBlocking { store.pin(pin, true) })
        assertEquals("bad data", file.readText())
    }

    @Test
    fun migratesSingleCardLimitsRecentsAndRestoresOriginalSlot() = withFile { file ->
        file.writeTextAtomic("""{"_continue":{"bvid":"BV123","cid":1,"title":"片段","position":6000,"duration":30000}}""")
        val memory = PlaybackMemory(file, "a")
        assertEquals("a", memory.recent.value.single().accountKey)
        for (cid in 2L..10L) {
            val item = entry.copy(video = entry.video.copy(cid = cid), positionMs = 9000)
            memory.write("BV123", cid, 9000, item)
        }
        assertEquals((10L downTo 3L).toList(), memory.recent.value.filter { it.accountKey == null }.map { it.video.cid })
        val before = memory.recent.value
        val removed = assertNotNull(memory.dismiss("BV123", 6))
        assertFalse(memory.recent.value.contains(removed))
        assertTrue(memory.undoDismiss(removed))
        assertEquals(before, PlaybackMemory(file).recent.value)
        memory.write("BV123", 10, 30000, before.first().copy(positionMs = 30000))
        assertEquals(9L, memory.recent.value.first().video.cid)
        assertEquals("a", memory.recent.value.last().accountKey)
    }

    private fun withFile(test: (AppFile) -> Unit) {
        val dir = Files.createTempDirectory("library").toFile()
        try {
            test(AppFile(dir.resolve("data.json").absolutePath))
        } finally {
            dir.deleteRecursively()
        }
    }
}
