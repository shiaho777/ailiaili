package app.ailiaili

import android.Manifest
import android.app.PictureInPictureParams
import android.graphics.Rect
import android.util.Rational
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.ailiaili.core.data.AndroidHost
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.PipBounds
import app.ailiaili.core.data.PipHost
import app.ailiaili.core.data.DownloadNetwork
import app.ailiaili.core.data.DownloadPhase
import app.ailiaili.core.data.NotificationPermissionHost
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.InstallBiliImages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), NotificationPermissionHost, PipHost {
    private var pendingNotification: CompletableDeferred<Boolean>? = null
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingNotification?.complete(granted)
        pendingNotification = null
    }

    override suspend fun requestNotificationPermission(firstUseOnly: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        pendingNotification?.let { return it.await() }
        val prefs = getPreferences(MODE_PRIVATE)
        if (firstUseOnly && prefs.getBoolean("askedForNotifications", false)) return false
        val result = CompletableDeferred<Boolean>()
        pendingNotification = result
        try {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            prefs.edit { putBoolean("askedForNotifications", true) }
        } catch (e: IllegalStateException) {
            pendingNotification = null
            return false
        }
        return result.await()
    }

    private var showDownloads by mutableStateOf(false)
    private class Picker {
        private var pending: CompletableDeferred<Uri?>? = null

        suspend fun pick(open: () -> Unit): Uri? {
            if (pending != null) return null
            val result = CompletableDeferred<Uri?>()
            pending = result
            try {
                open()
            } catch (_: Exception) {
                finish(null)
            }
            return result.await()
        }

        fun finish(uri: Uri?) {
            val result = pending
            pending = null
            result?.complete(uri)
        }
    }

    private val image = Picker()
    private val font = Picker()
    private val backup = Picker()
    private val directory = Picker()
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia(), image::finish)
    private val pickFont = registerForActivityResult(ActivityResultContracts.OpenDocument(), font::finish)
    private val pickBackup = registerForActivityResult(ActivityResultContracts.OpenDocument(), backup::finish)
    private val pickDirectory = registerForActivityResult(ActivityResultContracts.OpenDocumentTree(), directory::finish)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showDownloads = savedInstanceState?.getBoolean(DownloadService.SHOW_DOWNLOADS)
            ?: (intent.action == DownloadService.SHOW_DOWNLOADS)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                combine(AppGraph.downloads.tasks, AppGraph.downloads.network, AppGraph.repo.settings) { tasks, network, settings ->
                    settings.backgroundDownloads && tasks.any {
                        it.phase.isWorking || it.phase == DownloadPhase.Queued && network == DownloadNetwork.Available
                    }
                }.distinctUntilChanged().collect { active ->
                    if (active) DownloadService.start(this@MainActivity)
                }
            }
        }
        AndroidHost.activity = this
        AndroidHost.pipActive.value = isInPictureInPictureMode
        AndroidHost.backupPicker = {
            backup.pick { pickBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        }
        AndroidHost.directoryPicker = {
            directory.pick { pickDirectory.launch(null) }?.let { uri ->
                kotlinx.coroutines.withContext(app.ailiaili.core.model.ioDispatcher) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                        )
                    }
                    uri.toString()
                }
            }
        }
        AndroidHost.fontPicker = {
            font.pick { pickFont.launch(arrayOf("font/ttf", "font/otf", "font/collection", "application/x-font-ttf", "application/octet-stream")) }
        }
        AndroidHost.imagePicker = {
            image.pick { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        }
        enableEdgeToEdge()
        setContent {
            InstallBiliImages()
            val settings by AppGraph.repo.settings.collectAsState()
            BiliTheme(settings.theme, settings.accentHex, settings.accentFollowSystem, settings.fontPath, settings.backgroundTint) {
                AppRoot(openDownloads = showDownloads, onDownloadsOpened = { showDownloads = false })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AndroidHost.activity = this
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(DownloadService.SHOW_DOWNLOADS, showDownloads)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == DownloadService.SHOW_DOWNLOADS) showDownloads = true
    }

    private var pipPlaying = false
    private var pipBounds: PipBounds? = null

    private fun pipParams(): PictureInPictureParams = PictureInPictureParams.Builder().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(pipPlaying)
        pipBounds?.let {
            setSourceRectHint(Rect(it.left, it.top, it.right, it.bottom))
            setAspectRatio(Rational(it.width, it.height).coerceIn(Rational(100, 238), Rational(238, 100)))
        }
    }.build()

    override fun updatePip(playing: Boolean, bounds: PipBounds?) {
        val source = bounds?.takeIf { it.valid }
        val enabled = playing && source != null
        if (pipPlaying == enabled && pipBounds == source) return
        pipPlaying = enabled
        pipBounds = source
        runCatching { setPictureInPictureParams(pipParams()) }
    }

    override fun enterPlayerPip(): Boolean = runCatching {
        enterPictureInPictureMode(pipParams())
    }.getOrDefault(false)

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && pipPlaying && !isInPictureInPictureMode) {
            enterPlayerPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (AndroidHost.activity === this) AndroidHost.pipActive.value = isInPictureInPictureMode
    }

    override fun onDestroy() {
        // 静态持有必须随销毁清空：否则进程存活期间泄漏整个 Activity，
        // openUrl/亮度调节还可能作用于已销毁的窗口。只清自己安装的引用。
        if (AndroidHost.activity === this) {
            AndroidHost.pipActive.value = false
            AndroidHost.activity = null
            AndroidHost.imagePicker = null
            AndroidHost.fontPicker = null
            AndroidHost.backupPicker = null
            AndroidHost.directoryPicker = null
        }
        pendingNotification?.complete(false)
        pendingNotification = null
        image.finish(null)
        font.finish(null)
        backup.finish(null)
        directory.finish(null)
        super.onDestroy()
    }
}
