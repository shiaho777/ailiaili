package app.ailiaili.core.data

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PlayerVolumeStoreTest {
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
