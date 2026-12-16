package app.ailiaili.core.data

import android.app.Activity
import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import android.provider.OpenableColumns
import app.ailiaili.core.model.ioDispatcher
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

interface PipHost {
    fun updatePip(playing: Boolean, bounds: PipBounds?)
    fun enterPlayerPip(): Boolean
}

object AndroidHost {
    lateinit var context: Application
    var activity: Activity? = null
    /** Activity 在 onCreate 注册的系统选图回调；由 MainActivity 安装。 */
    var imagePicker: (suspend () -> Uri?)? = null
    /** 系统文件选择器选字体文件；由 MainActivity 安装。 */
    var fontPicker: (suspend () -> Uri?)? = null
    var backupPicker: (suspend () -> Uri?)? = null
    /** SAF 目录选择（下载导出目录）；由 MainActivity 安装，返回 tree Uri 字符串。 */
    var directoryPicker: (suspend () -> String?)? = null
    /** 画中画模式标记；由 MainActivity 的模式回调维护。 */
    val pipActive = kotlinx.coroutines.flow.MutableStateFlow(false)

    fun install(app: Application) {
        context = app
    }
}

actual fun pipSupported(): Boolean =
    Build.VERSION.SDK_INT >= 26 &&
        AndroidHost.context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)

actual val pipMode: kotlinx.coroutines.flow.StateFlow<Boolean> get() = AndroidHost.pipActive

actual fun enterPip(): Boolean {
    if (!pipSupported()) return false
    return (AndroidHost.activity as? PipHost)?.enterPlayerPip() == true
}

actual fun updatePipPlayback(playing: Boolean, bounds: PipBounds?) {
    (AndroidHost.activity as? PipHost)?.updatePip(playing, bounds)
}

actual fun hostKind(): HostKind = HostKind.Android

actual val searchShortcutHint: String? = null

actual fun canControlBrightness(): Boolean = true

actual fun canFollowSystemAccent(): Boolean = Build.VERSION.SDK_INT >= 31

actual fun appStorageDir(): AppFile = AppFile(File(AndroidHost.context.filesDir, "ailiaili").also { it.mkdirs() }.absolutePath)

actual fun imageCacheDirs(): List<AppFile> {
    val cache = AndroidHost.context.cacheDir
    return listOf(
        AppFile(File(cache, "image_cache").absolutePath),
        AppFile(File(cache, "coil").absolutePath),
        AppFile(File(cache, "coil3_disk_cache").absolutePath),
    )
}

actual fun openUrl(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val host = AndroidHost.activity
    if (host != null) host.startActivity(intent) else AndroidHost.context.startActivity(intent)
}

actual fun shareText(title: String, text: String): String {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val host = AndroidHost.activity
    if (host != null) host.startActivity(chooser) else AndroidHost.context.startActivity(chooser)
    return ""
}

actual suspend fun chooseDirectory(): String? = AndroidHost.directoryPicker?.invoke()

actual suspend fun exportCacheFiles(files: List<CacheExportFile>, dest: String): Int {
    if (files.isEmpty() || !dest.startsWith("content://")) return 0
    return kotlinx.coroutines.withContext(app.ailiaili.core.model.ioDispatcher) {
        runCatching {
            val resolver = AndroidHost.context.contentResolver
            val tree = androidx.documentfile.provider.DocumentFile.fromTreeUri(
                AndroidHost.context,
                Uri.parse(dest),
            ) ?: return@runCatching 0
            val created = mutableListOf<androidx.documentfile.provider.DocumentFile>()
            try {
                for (file in files) {
                    val src = File(file.path)
                    val size = src.length()
                    check(src.isFile && size > 0)
                    val target = checkNotNull(tree.createFile(file.mimeType, file.name))
                    created += target
                    val written = checkNotNull(resolver.openOutputStream(target.uri)).use { out ->
                        src.inputStream().use { it.copyTo(out, 1 shl 20) }
                    }
                    check(written == size)
                }
                created.size
            } catch (failure: Exception) {
                created.forEach { runCatching { it.delete() } }
                throw failure
            }
        }.getOrDefault(0)
    }
}

private suspend fun readPicked(uri: Uri, kind: ImportKind, fallback: String): PickedImage = runInterruptible(ioDispatcher) {
    val resolver = AndroidHost.context.contentResolver
    val fields = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    val metadata = runCatching {
        resolver.query(uri, fields, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val name = cursor.getColumnIndex(fields[0]).takeIf { it >= 0 }?.let(cursor::getString)
            val size = cursor.getColumnIndex(fields[1]).takeIf { it >= 0 && !cursor.isNull(it) }?.let(cursor::getLong)
            name to size
        }
    }.getOrNull()
    val length = metadata?.second ?: -1L
    kind.validate(length)
    val bytes = resolver.openInputStream(uri)?.use { it.readLimited(kind, length) } ?: error("无法打开文件")
    PickedImage(metadata?.first?.takeIf { it.isNotBlank() } ?: fallback, bytes)
}

actual suspend fun pickImage(): PickedImage? =
    AndroidHost.imagePicker?.invoke()?.let { readPicked(it, ImportKind.Image, "image.jpg") }

actual fun systemFontFiles(): List<String> = emptyList()

actual suspend fun pickFontFile(): PickedImage? =
    AndroidHost.fontPicker?.invoke()?.let { readPicked(it, ImportKind.Font, "font.ttf") }

actual suspend fun saveTextFile(suggestedName: String, text: String): String? {
    // 安卓没有通用保存对话框：写到应用存储的固定备份文件，再拉起分享，
    // 用户可发到网盘/聊天/文件应用保存。
    val file = withContext(ioDispatcher) {
        runCatching {
            AppFile(appStorageDir(), SETTINGS_BACKUP_NAME).also { it.writeTextAtomic(text) }
        }.getOrNull()
    } ?: return null
    val host = AndroidHost.activity ?: return file.absolutePath
    runCatching {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            host,
            "${host.packageName}.fileprovider",
            File(file.absolutePath),
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        host.startActivity(Intent.createChooser(send, "导出设置").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    return file.absolutePath
}

actual suspend fun readTextFile(): String? {
    val uri = AndroidHost.backupPicker?.invoke() ?: return null
    return withContext(ioDispatcher) {
        readPicked(uri, ImportKind.Backup, SETTINGS_BACKUP_NAME).bytes.decodeToString()
    }
}

actual fun saveImageBytes(bytes: ByteArray, displayName: String): String {
    val resolver = AndroidHost.context.contentResolver
    // 按真实字节格式定扩展名/MIME：播放器截图是 PNG，不能一律标成 .jpg。
    val isPng = bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() &&
        bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte()
    val ext = if (isPng) "png" else "jpg"
    val mime = if (isPng) "image/png" else "image/jpeg"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.$ext")
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ailiaili")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return "没有写入相册的权限"
    resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return "没有写入相册的权限"
    if (Build.VERSION.SDK_INT >= 29) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    return "图片已保存到相册"
}

actual fun exitApp() {
    AndroidHost.activity?.finish()
}

actual fun windowBrightness(): Float {
    val activity = AndroidHost.activity ?: return 0.5f
    val current = activity.window.attributes.screenBrightness
    if (current >= 0f) return current
    val system = runCatching {
        Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrNull()
    return system?.coerceIn(0.02f, 1f) ?: 0.5f
}

actual fun setWindowBrightness(value: Float) {
    val window = AndroidHost.activity?.window ?: return
    val attrs = window.attributes
    attrs.screenBrightness = value
    window.attributes = attrs
}

actual fun setFullscreen(on: Boolean) {
    val activity = AndroidHost.activity ?: return
    val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    if (on) {
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        bars.show(WindowInsetsCompat.Type.systemBars())
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
    }
    activity.requestedOrientation = if (on) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    } else {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}

interface NotificationPermissionHost {
    suspend fun requestNotificationPermission(firstUseOnly: Boolean): Boolean
}

actual fun notificationsEnabled(): Boolean =
    AndroidHost.context.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()

actual suspend fun requestNotifications(firstUseOnly: Boolean): Boolean {
    if (notificationsEnabled()) return true
    if (Build.VERSION.SDK_INT < 33) return false
    return (AndroidHost.activity as? NotificationPermissionHost)?.requestNotificationPermission(firstUseOnly) ?: false
}

actual fun notifyUser(title: String, message: String): Boolean = runCatching {
    val context = AndroidHost.context
    val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE)
        as android.app.NotificationManager
    val channelId = "ailiaili-live"
    if (Build.VERSION.SDK_INT >= 26) {
        val channel = android.app.NotificationChannel(
            channelId,
            "开播提醒",
            android.app.NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager.createNotificationChannel(channel)
    }
    val intent = android.content.Intent(context, Class.forName("app.ailiaili.MainActivity"))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    val pending = android.app.PendingIntent.getActivity(
        context,
        0,
        intent,
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = android.app.Notification.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(message)
        .setAutoCancel(true)
        .setContentIntent(pending)
        .build()
    manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    true
}.getOrDefault(false)

actual fun traySupported(): Boolean = false

actual fun hideAppWindow() = Unit
