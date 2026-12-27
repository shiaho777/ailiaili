package app.ailiaili.core.data

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.network.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsStore(private val file: AppFile) {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings
    val current: AppSettings get() = _settings.value
    private val stateLock = Any()
    private val diskLock = Any()
    private val saveScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var volumeSave: Job? = null

    fun load() {
        _settings.value = runCatching {
            if (!file.exists()) return@runCatching AppSettings(accentFollowSystem = canFollowSystemAccent())
            decodeAppSettings(JSONObject(file.readText()))
        }.getOrDefault(AppSettings())
    }

    fun update(block: (AppSettings) -> AppSettings) {
        synchronized(stateLock) {
            val next = block(current)
            _settings.value = next.copy(playerVolume = next.playerVolume.coerceIn(0f, 1f))
            volumeSave?.cancel()
        }
        runCatching { persist() }
    }

    fun setPlayerVolume(percent: Int) {
        val volume = percent.coerceIn(0, 100) / 100f
        synchronized(stateLock) {
            val settings = current
            if (settings.playerVolume == volume) return
            _settings.value = settings.copy(
                playerVolume = volume,
                lastAudiblePlayerVolume = if (volume > 0f) volume else {
                    settings.playerVolume.takeIf { it > 0f } ?: settings.lastAudiblePlayerVolume
                },
            )
            volumeSave?.cancel()
            volumeSave = saveScope.launch {
                delay(180)
                runCatching { persist() }
            }
        }
    }

    fun flushPlayerVolume() {
        val pending = synchronized(stateLock) {
            volumeSave?.takeIf { it.isActive }?.also { it.cancel() }
        }
        if (pending != null) runCatching { persist() }
    }

    private fun persist() = synchronized(diskLock) { writeSettings(current) }

    private fun writeSettings(value: AppSettings) {
        file.parentFile?.mkdirs()
        file.writeTextAtomic(encodeAppSettings(value).toString(2))
    }

    fun exportJson(): String = JSONObject()
        .put("ailiailiSettingsBackup", 1)
        .put("settings", encodeAppSettings(current))
        .toString(2)

    fun importJson(text: String): Result<Unit> = runCatching {
        val next = previewSettingsBackup(text)
        synchronized(stateLock) {
            synchronized(diskLock) {
                writeSettings(next)
                volumeSave?.cancel()
                _settings.value = next
            }
        }
    }
}
