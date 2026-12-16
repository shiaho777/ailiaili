package app.ailiaili.core.data

import app.ailiaili.core.model.VideoItem
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlaybackMemoryTest {
    @Test
    fun twoHoursOfTicksKeepExactProgressAndOnlyPublishSecondChanges() = withMemoryFile { file ->
        val memory = PlaybackMemory(file)
        repeat(18000) { index -> memory.write("BV1", 1, 5000L + index * 400L) }
        assertEquals(7200L, memory.positionsRevision.value)
        memory.flush()
        assertEquals(7204600L, PlaybackMemory(file).read("BV1", 1))
    }

    @Test
    fun flushAfterWriteFailurePreservesNewestAccountPositions() = withMemoryFile { file ->
        val folder = java.io.File(file.absolutePath)
        folder.mkdirs()
        val memory = PlaybackMemory(file)
        memory.write("BV1", 1, 6000, accountKey = "a")
        memory.flush()
        assertEquals(true, folder.delete())
        memory.write("BV1", 1, 7100, accountKey = "a")
        repeat(80) { memory.write("BV2", it + 1L, 8000L + it, accountKey = "b") }
        memory.flush()
        val restored = PlaybackMemory(file)
        assertEquals(7100L, restored.read("BV1", 1, "a"))
        assertEquals(40, (1L..80L).count { restored.read("BV2", it, "b") > 0 })
        assertEquals(8079L, restored.read("BV2", 80, "b"))
    }

    @Test
    fun migrationUsesEachCardAndAssignsUnclaimedMarksOnlyOnce() = withMemoryFile { file ->
        val cards = app.ailiaili.core.network.JSONArray()
            .put(entry.copy(accountKey = "a").toJson())
            .put(entry.copy(accountKey = "b", positionMs = 32_000).toJson())
        file.writeTextAtomic(app.ailiaili.core.network.JSONObject().put("_continue", cards)
            .put("BV1:2", 35_000).put("BV1:3", 25_000).toString())
        val memory = PlaybackMemory(file, "a")
        assertEquals(21_000L, memory.read("BV1", 2, "a"))
        assertEquals(32_000L, memory.read("BV1", 2, "b"))
        assertEquals(0L, memory.read("BV1", 2))
        memory.write("BV1", 2, 16_000)
        memory.write("BV1", 2, 13_000, accountKey = "a")
        memory.flush()
        val restored = PlaybackMemory(file, "b")
        assertEquals(16_000L, restored.read("BV1", 2))
        assertEquals(13_000L, restored.read("BV1", 2, "a"))
        assertEquals(13_000L, restored.recent.value.single { it.accountKey == "a" }.positionMs)
        assertEquals(32_000L, restored.recent.value.single { it.accountKey == "b" }.positionMs)
        assertEquals(32_000L, restored.read("BV1", 2, "b"))
        assertEquals(25_000L, restored.read("BV1", 3, "a"))
        assertNull(restored.mark("BV1", 3, "b"))
    }

    @Test
    fun undoAfterAnotherAccountPlaysTheSamePartKeepsOriginalPosition() = withMemoryFile { file ->
        val memory = PlaybackMemory(file)
        memory.write("BV1", 2, 21_000, entry.copy(accountKey = "a"))
        val hidden = requireNotNull(memory.dismiss("BV1", 2, "a"))
        memory.write("BV1", 2, 35_000, entry.copy(positionMs = 35_000, accountKey = "b"))
        assertEquals(true, memory.undoDismiss(hidden))
        assertEquals(21_000L, memory.recent.value.single { it.accountKey == "a" }.positionMs)
    }

    @Test
    fun migratesPositionsAndRestoresTheLatestPart() = withMemoryFile { file ->
        file.writeTextAtomic("""{"BV1:1":12000,"BV1:2":{"pos":18000,"at":2}}""")
        val memory = PlaybackMemory(file)
        assertEquals(12_000L, memory.read("BV1", 1))
        assertEquals(18_000L, memory.read("BV1", 2))
        assertNull(memory.resume.value)

        memory.write("BV1", 2, 21_321, entry)
        memory.flush()

        val reloaded = PlaybackMemory(file)
        assertEquals(entry, reloaded.resume.value)
        assertEquals(21_321L, reloaded.read("BV1", 2))
        assertEquals(12_000L, reloaded.read("BV1", 1))
    }

    @Test
    fun dismissalKeepsPositionAndHidesUpdatesUntilThePartIsOpenedAgain() = withMemoryFile { file ->
        val memory = PlaybackMemory(file)
        memory.write("BV1", 2, 21_000, entry)
        memory.dismiss("BV1", 2)
        memory.write("BV1", 2, 22_000, entry.copy(positionMs = 22_000))
        memory.flush()
        assertNull(memory.resume.value)
        assertNull(PlaybackMemory(file).resume.value)
        assertEquals(22_000L, PlaybackMemory(file).read("BV1", 2))

        memory.begin("BV1", 2)
        memory.write("BV1", 2, 23_000, entry.copy(positionMs = 23_000))
        assertEquals(23_000L, memory.resume.value?.positionMs)
        memory.write("BV1", 2, 60_000, entry.copy(positionMs = 60_000))
        assertNull(memory.resume.value)
    }

    private fun withMemoryFile(test: (AppFile) -> Unit) {
        val dir = Files.createTempDirectory("playback-memory").toFile()
        try {
            test(AppFile(dir.resolve("play-memory.json").absolutePath))
        } finally {
            dir.deleteRecursively()
        }
    }

    private val entry = ResumePlayback(
        video = VideoItem(bvid = "BV1", cid = 2, title = "视频", author = "UP 主", ownerMid = 10),
        partLabel = "第二段",
        episodeId = 7,
        positionMs = 21_000,
        durationMs = 60_000,
    )
}
