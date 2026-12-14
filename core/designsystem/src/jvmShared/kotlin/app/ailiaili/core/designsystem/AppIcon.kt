package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.ailiaili.core.designsystem.resources.Res
import app.ailiaili.core.designsystem.resources.app_icon
import org.jetbrains.compose.resources.painterResource

private val artworkPalette = AccentPalette.Ivory

internal val LocalIconPalette = compositionLocalOf { AccentPalette.Default }
internal val LocalSavedPalette = compositionLocalOf { AccentPalette.Default }

@Composable
fun appIconPainter(palette: AccentPalette = LocalIconPalette.current): Painter {
    val source = painterResource(Res.drawable.app_icon)
    return remember(source, palette) {
        if (palette == artworkPalette) source else ThemedIcon(source, palette)
    }
}

private class ThemedIcon(private val source: Painter, palette: AccentPalette) : Painter() {
    override val intrinsicSize get() = source.intrinsicSize
    private val filter = ColorFilter.colorMatrix(ColorMatrix().apply {
        fun channel(row: Int, ink: Float, paper: Float) {
            val scale = (paper - ink) / (artworkPalette.pale.red - artworkPalette.deep.red)
            this[row, 0] = scale
            this[row, 1] = 0f
            this[row, 2] = 0f
            this[row, 4] = 255f * (ink - artworkPalette.deep.red * scale)
        }
        channel(0, palette.deep.red, palette.pale.red)
        channel(1, palette.deep.green, palette.pale.green)
        channel(2, palette.deep.blue, palette.pale.blue)
    })

    override fun DrawScope.onDraw() {
        with(source) { draw(size, colorFilter = filter) }
    }
}

internal fun Painter.renderAppIcon(pixels: Int, inset: Float = 0f): ImageBitmap {
    val bitmap = ImageBitmap(pixels, pixels)
    val side = pixels - 2f * inset
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(pixels.toFloat(), pixels.toFloat())) {
        translate(inset, inset) { with(this@renderAppIcon) { draw(Size(side, side)) } }
    }
    return bitmap
}
