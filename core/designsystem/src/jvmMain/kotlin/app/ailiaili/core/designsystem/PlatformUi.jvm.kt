package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.awt.Taskbar
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Composable
actual fun platformDynamicAccent(dark: Boolean, enabled: Boolean): Color? = null

@Composable
actual fun PlatformThemeEffects(dark: Boolean) {
    val icon = appIconPainter(LocalSavedPalette.current)
    LaunchedEffect(icon) {
        if (!System.getProperty("os.name").startsWith("Mac") || !Taskbar.isTaskbarSupported()) return@LaunchedEffect
        val dock = Taskbar.getTaskbar()
        if (dock.isSupported(Taskbar.Feature.ICON_IMAGE)) {
            dock.iconImage = icon.renderAppIcon(512, 43.5f).toAwtImage()
        }
    }
}

actual fun decodeImageBytes(bytes: ByteArray): ImageBitmap? = runCatching {
    Image.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

private val fontCache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.text.font.FontFamily?>()

actual fun loadFontFamily(path: String): androidx.compose.ui.text.font.FontFamily? =
    fontCache.computeIfAbsent(path) {
        runCatching {
            if (!java.io.File(path).isFile) return@runCatching null
            val typeface = org.jetbrains.skia.FontMgr.default.makeFromFile(path)
                ?: return@runCatching null
            androidx.compose.ui.text.font.FontFamily(
                androidx.compose.ui.text.platform.Typeface(typeface),
            )
        }.getOrNull()
    }

actual fun argbImage(width: Int, height: Int, pixels: IntArray): ImageBitmap {
    val info = ImageInfo.makeN32Premul(width, height)
    val bitmap = Bitmap()
    bitmap.allocPixels(info)
    val buffer = ByteBuffer.allocate(pixels.size * 4).order(ByteOrder.LITTLE_ENDIAN)
    for (pixel in pixels) {
        val a = (pixel ushr 24) and 0xFF
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        buffer.put(b.toByte())
        buffer.put(g.toByte())
        buffer.put(r.toByte())
        buffer.put(a.toByte())
    }
    buffer.flip()
    bitmap.installPixels(buffer.array())
    return Image.makeFromBitmap(bitmap).toComposeImageBitmap()
}
