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
    fun liveWindowEvictionPreservesMovingLabelsAndFilterChangesStillClearThem() = runComposeUiTest {
        lateinit var measurer: app.ailiaili.core.designsystem.DanmakuTextMeasurer
        setContent { measurer = rememberDanmakuTextMeasurer(8) }
        runOnIdle {
            for (smart in listOf(true, false)) {
                val settings = AppSettings(danmakuSmartFilter = smart, danmakuAreaPercent = 100)
                val runtime = DanmakuRuntime(live = true)
                runtime.apply(settings)
                val old = Danmaku(0.0, "moving", 1, 0xFFFFFF)
                val upcoming = Danmaku(1.0, "upcoming", 1, 0xFFFFFF)
                val latest = Danmaku(2.0, "latest", 1, 0xFFFFFF)
                fun draw(items: List<Danmaku>, time: Double) {
                    runtime.offer(items, time)
                    runtime.step(time, 1200f, 500f, 36f, 0f, 12f, measurer)
                }
                draw(listOf(old, upcoming), 0.0)
                val original = runtime.shots.single()
                draw(listOf(upcoming, latest), 0.5)
                assertTrue(runtime.shots.single() === original)
                draw(listOf(upcoming, latest), 1.0)
                assertEquals(2, runtime.shots.size)
                runtime.apply(settings.copy(danmakuBlockKeywords = "upcoming"))
                draw(listOf(upcoming, latest), 1.1)
                assertTrue(runtime.shots.isEmpty())
            }
        }
    }

    @Test
    fun simulatedTwoHourLivePlaybackKeepsTheWindowAndVisibleCountBounded() = runComposeUiTest {
        lateinit var measurer: app.ailiaili.core.designsystem.DanmakuTextMeasurer
        setContent { measurer = rememberDanmakuTextMeasurer(16) }
        runOnIdle {
            val state = PlaybackDanmaku()
            val runtime = DanmakuRuntime(live = true)
            runtime.apply(AppSettings(danmakuSmartFilter = false, danmakuMaxOnScreen = 10))
            var peak = 0
            for (second in 0 until 7200) {
                state.echoLive(app.ailiaili.core.network.LiveDanmaku("message-${second % 12}"), second.toDouble())
                runtime.offer(state.items, second.toDouble())
                runtime.step(second.toDouble(), 1280f, 720f, 36f, 0f, 12f, measurer)
                peak = maxOf(peak, runtime.shots.size)
                assertTrue(runtime.shots.all { it.expireVideoSec > second })
            }
            assertTrue(peak in 1..10)
            assertEquals(120, state.chat.size)
            assertEquals(7200L, state.chatEnd)
            assertEquals(400, state.items.size)
            assertEquals(6800.0, state.items.first().timeSec)
            assertEquals(7199.0, state.items.last().timeSec)
        }
    }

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
