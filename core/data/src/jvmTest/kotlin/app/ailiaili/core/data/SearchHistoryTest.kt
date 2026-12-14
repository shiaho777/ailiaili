package app.ailiaili.core.data

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchHistoryTest {
    @Test
    fun batchRemovalRestoresOrderWithoutOverwritingNewerSpelling() {
        val directory = Files.createTempDirectory("history-undo").toFile()
        try {
            val file = AppFile(directory.resolve("history.json").absolutePath)
            val history = SearchHistory(file)
            val words = listOf("A", "B", "C", "D")
            words.reversed().forEach(history::add)
            val removed = setOf("B", "D")
            history.removeAll(removed)
            assertEquals(listOf("A", "C"), SearchHistory(file).apply { load() }.items.value)
            history.restore(words, removed)
            assertEquals(words, SearchHistory(file).apply { load() }.items.value)
            history.removeAll(removed)
            history.add("b")
            history.restore(words, removed)
            assertEquals(listOf("b", "A", "C", "D"), history.items.value)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun removesOnlyTheChosenQueryAndPersistsTheOrder() {
        val directory = Files.createTempDirectory("search-history").toFile()
        try {
            val file = AppFile(directory.resolve("search-history.json").absolutePath)
            file.writeTextAtomic("""["Compose","KOTLIN","kotlin","Android"]""")
            val history = SearchHistory(file).apply { load() }
            assertEquals(listOf("Compose", "KOTLIN", "Android"), history.items.value)

            history.add("Kotlin")
            history.remove("compose")

            assertEquals(listOf("Kotlin", "Android"), SearchHistory(file).apply { load() }.items.value)
        } finally {
            directory.deleteRecursively()
        }
    }
}
