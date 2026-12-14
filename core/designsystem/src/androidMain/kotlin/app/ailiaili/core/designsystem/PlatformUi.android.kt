package app.ailiaili.core.designsystem

import android.app.Activity
import android.app.ActivityManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
actual fun platformDynamicAccent(dark: Boolean, enabled: Boolean): Color? {
    if (!enabled || Build.VERSION.SDK_INT < 31) return null
    val context = LocalContext.current
    return if (dark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
}

@Composable
actual fun PlatformThemeEffects(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val activity = view.context as? Activity ?: return
    val icon = appIconPainter(LocalSavedPalette.current)
    LaunchedEffect(activity, icon) {
        val size = activity.getSystemService(ActivityManager::class.java).launcherLargeIconSize
        val bitmap = icon.renderAppIcon(size).asAndroidBitmap()
        @Suppress("DEPRECATION")
        activity.setTaskDescription(ActivityManager.TaskDescription(activity.title.toString(), bitmap))
    }
    SideEffect {
        val window = activity.window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

actual fun decodeImageBytes(bytes: ByteArray): ImageBitmap? =
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()

private val fontCache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.text.font.FontFamily?>()

actual fun loadFontFamily(path: String): androidx.compose.ui.text.font.FontFamily? =
    fontCache.computeIfAbsent(path) {
        runCatching {
            val typeface = android.graphics.Typeface.createFromFile(java.io.File(path))
                ?: return@runCatching null
            androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Typeface(typeface))
        }.getOrNull()
    }

actual fun argbImage(width: Int, height: Int, pixels: IntArray): ImageBitmap {
    val bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    return bitmap.asImageBitmap()
}
