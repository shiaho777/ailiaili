package app.ailiaili.core.data

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PlayerVolumeStoreTest {
    @Test
    fun failedImportIsNotPublishedOrSavedLater() {
        val dir = java.nio.file.Files.createTempDirectory("settings-import").toFile()
        try {
            val path = dir.resolve("settings.json")
            val file = AppFile(path.absolutePath)
            val store = SettingsStore(file)
            store.update { it.copy(defaultQn = 80) }
            val before = store.current
            val backup = dir.resolve("before")
            check(path.renameTo(backup))
            check(path.mkdir())
            path.resolve("busy").writeText("busy")
            val result = store.importJson("""{"ailiailiSettingsBackup":1,"settings":{"defaultQn":16,"downloadDir":"other"}}""")
            check(result.isFailure)
            assertEquals(before, store.current)
            check(path.deleteRecursively())
            check(backup.renameTo(path))
            store.update { it.copy(playerVolume = 0.5f) }
            assertEquals(before.copy(playerVolume = 0.5f), SettingsStore(file).apply { load() }.current)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun writesLatestVolumeAndMuteWithoutOverwritingOtherSettings() {
        val dir = Files.createTempDirectory("player-volume").toFile()
        try {
            val file = AppFile(dir.resolve("settings.json").absolutePath)
            val store = SettingsStore(file)
            store.setPlayerVolume(82)
            store.setPlayerVolume(47)
            assertEquals(.47f, store.current.playerVolume)
            store.update { it.copy(danmakuEnabled = false) }
            store.setPlayerVolume(0)
            store.flushPlayerVolume()

            val saved = SettingsStore(file).apply { load() }.current
            assertEquals(0f, saved.playerVolume)
            assertEquals(.47f, saved.lastAudiblePlayerVolume)
            assertFalse(saved.danmakuEnabled)
        } finally {
            dir.deleteRecursively()
        }
    }
}
