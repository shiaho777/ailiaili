package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun rememberDanmakuTextMeasurer(cacheSize: Int, platformStyle: PlatformTextStyle? = null): DanmakuTextMeasurer {
    val fill = rememberTextMeasurer(cacheSize)
    val edge = rememberTextMeasurer(cacheSize)
    val family = LocalBiliFontFamily.current
    val width = with(LocalDensity.current) { 1.8.sp.toPx().coerceAtLeast(1.5f) }
    return remember(fill, edge, family, platformStyle, width) {
        val style = TextStyle(fontSize = 18.sp, lineHeight = 22.sp, fontFamily = family, platformStyle = platformStyle)
        DanmakuTextMeasurer(fill, edge, style, style.copy(drawStyle = Stroke(width, join = StrokeJoin.Round)))
    }
}

class DanmakuTextMeasurer internal constructor(
    private val fill: TextMeasurer,
    private val edge: TextMeasurer,
    private val style: TextStyle,
    private val outline: TextStyle,
) {
    val lineHeight by lazy { fill.measure("国", style, softWrap = false, maxLines = 1).size.height.toFloat() }

    fun measure(text: String, color: Color): DanmakuLabel {
        val contrast = if (color.luminance() < .13f) Color.White else Color.Black
        return DanmakuLabel(
            fill.measure(text, style.copy(color = color), softWrap = false, maxLines = 1),
            edge.measure(text, outline.copy(color = contrast.copy(alpha = .82f)), softWrap = false, maxLines = 1),
        )
    }
}

class DanmakuLabel internal constructor(internal val fill: TextLayoutResult, internal val edge: TextLayoutResult) {
    val size get() = fill.size
}

fun DrawScope.drawDanmaku(label: DanmakuLabel, topLeft: Offset, pill: Boolean, alpha: Float = 1f) {
    if (pill) {
        val padH = 6.dp.toPx()
        val padV = 2.dp.toPx()
        val height = label.size.height + padV * 2
        drawRoundRect(
            color = Color.Black.copy(alpha = .55f * alpha),
            topLeft = topLeft - Offset(padH, padV),
            size = Size(label.size.width + padH * 2, height),
            cornerRadius = CornerRadius(height / 2),
        )
    }
    drawText(label.edge, topLeft = topLeft, alpha = alpha, drawStyle = label.edge.layoutInput.style.drawStyle)
    drawText(label.fill, topLeft = topLeft, alpha = alpha)
}
