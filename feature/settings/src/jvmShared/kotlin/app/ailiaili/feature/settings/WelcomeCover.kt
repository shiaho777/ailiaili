package app.ailiaili.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.ailiaili.feature.settings.resources.Res
import app.ailiaili.feature.settings.resources.summer_clouds
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun WelcomeCover(dark: Boolean, modifier: Modifier) {
    val filter = if (dark) ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        .42f, 0f, 0f, 0f, -10f,
        0f, .51f, 0f, 0f, -31f,
        0f, 0f, .64f, 0f, -36f,
        0f, 0f, 0f, 1f, 0f,
    ))) else null
    Image(painterResource(Res.drawable.summer_clouds), null,
        modifier.clip(MaterialTheme.shapes.large).drawWithCache {
            val w = size.width
            val h = size.height
            val trail = Path().apply {
                moveTo(-.04f * w, .61f * h)
                cubicTo(.22f * w, .96f * h, .46f * w, .61f * h, .37f * w, .47f * h)
                cubicTo(.29f * w, .34f * h, .21f * w, .83f * h, .62f * w, .56f * h)
            }
            val dash = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx())))
            val scale = minOf(w * .25f, h * .60f)
            val nose = Offset(.64f * w + scale, .55f * h - scale * .56f)
            fun point(x: Float, y: Float) = nose + Offset(x, y) * scale
            fun fold(a: Offset, b: Offset) = Path().apply {
                moveTo(nose.x, nose.y)
                lineTo(a.x, a.y)
                lineTo(b.x, b.y)
                close()
            }
            val upper = fold(point(-1f, .32f), point(-.60f, .46f))
            val crease = fold(point(-.60f, .46f), point(-.54f, .72f))
            val corner = fold(point(-.54f, .72f), point(-.36f, .53f))
            val lower = fold(point(-.48f, .50f), point(-.13f, .76f))
            onDrawWithContent {
                drawContent()
                if (dark) {
                    fun star(x: Float, y: Float, radius: Float) {
                        val c = Offset(x * w, y * h)
                        val r = h * radius
                        drawLine(Color.White, c - Offset(r * .7f, 0f), c + Offset(r * .7f, 0f), 1.dp.toPx())
                        drawLine(Color.White, c - Offset(0f, r), c + Offset(0f, r), 1.dp.toPx())
                    }
                    star(.29f, .18f, .032f)
                    star(.52f, .32f, .022f)
                    star(.87f, .17f, .028f)
                }
                drawPath(trail, Color.White.copy(alpha = .9f), style = dash)
                drawPath(upper, Color.White)
                drawPath(crease, Color(0xFFAAC6E0))
                drawPath(corner, Color(0xFF638DB7))
                drawPath(lower, Color(0xFFF6FAFF))
            }
        }, contentScale = ContentScale.Crop, colorFilter = filter)
}
