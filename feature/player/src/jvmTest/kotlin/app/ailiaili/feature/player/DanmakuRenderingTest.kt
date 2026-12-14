package app.ailiaili.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.drawDanmaku
import app.ailiaili.core.designsystem.rememberDanmakuTextMeasurer
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.Danmaku
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DanmakuRenderingTest {
    @Test
    fun fixedWhiteTextHasAnOutlineOnWhiteAndOnlyFillsSpacesWhenRequested() = runComposeUiTest {
        var pill by mutableStateOf(false)
        setContent {
            val measurer = rememberDanmakuTextMeasurer(4)
            val runtime = remember(pill) {
                DanmakuRuntime().apply {
                    apply(AppSettings(danmakuPillBackground = pill))
                    offer(listOf(Danmaku(0.0, "H     H", 5, 0xFFFFFF)), 1.0)
                }
            }
            Canvas(Modifier.size(160.dp, 144.dp).background(Color.White).testTag("video")) {
                runtime.step(1.0, size.width, size.height, 36.dp.toPx(), 0f, 12.dp.toPx(), measurer)
                val shot = runtime.shots.single()
                drawDanmaku(shot.layout, Offset(shot.x(1.0), shot.y), runtime.pillBackground)
            }
        }
        val video = onNodeWithTag("video")
        val plain = video.captureToImage().toPixelMap()
        val mid = plain.height / 8
        assertTrue((0 until plain.width).count { plain[it, mid].red < .75f } >= 4)
        assertEquals(Color.White, plain[plain.width / 2, mid])
        pill = true
        val backed = video.captureToImage().toPixelMap()
        assertTrue(backed[backed.width / 2, mid].red in 0.4f..0.5f)
    }

    @Test
    fun cachedLabelsKeepTheirOwnColorsOnDarkFootage() = runComposeUiTest {
        setContent {
            val measurer = rememberDanmakuTextMeasurer(4)
            val labels = remember(measurer) {
                listOf(Color.White, Color.Yellow).map { measurer.measure("HHH", it) }
            }
            Canvas(Modifier.size(100.dp, 64.dp).background(Color.Black).testTag("video")) {
                labels.forEachIndexed { i, label ->
                    drawDanmaku(label, Offset(8.dp.toPx(), i * size.height / 2), pill = false)
                }
            }
        }
        val pixels = onNodeWithTag("video").captureToImage().toPixelMap()
        fun ink(row: Int) = (0 until pixels.height / 2).flatMap { y ->
            (0 until pixels.width).map { x -> pixels[x, y + row * pixels.height / 2] }
        }.filter { it.red > .8f && it.green > .8f }
        assertTrue(ink(0).any { it.blue > .8f })
        assertTrue(ink(1).any { it.blue < .1f })
    }
}
