package app.ailiaili.feature.player

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.Danmaku
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DanmakuRuntimeTest {
    @Test
    fun onlyEnabledNonemptyLibrariesNeedFrames() {
        val runtime = DanmakuRuntime()
        val settings = AppSettings(danmakuEnabled = true)
        runtime.apply(settings)
        assertFalse(runtime.wantsFrames)
        runtime.offer(listOf(Danmaku(1.0, "test", 1, 0xffffff)), 0.0)
        assertTrue(runtime.wantsFrames)
        runtime.apply(settings.copy(danmakuEnabled = false))
        assertFalse(runtime.wantsFrames)
        runtime.apply(settings)
        assertTrue(runtime.wantsFrames)
        runtime.offer(emptyList(), 1.0)
        assertFalse(runtime.wantsFrames)
    }

    @Test
    fun pausedClockAcceptsFirstValidPositionAfterDurationArrives() {
        val runtime = DanmakuRuntime()
        assertTrue(runtime.presentedSec(Double.NaN, false).isNaN())
        assertEquals(12.0, runtime.presentedSec(12.0, false))
        assertEquals(12.0, runtime.presentedSec(13.0, false))
    }

    @Test
    fun playingAdvancesWithWallClockWhenSampleStalls() {
        val runtime = DanmakuRuntime()
        val t0 = 1_000_000_000L
        assertEquals(10.0, runtime.presentedSec(10.0, true, t0, 1f), 0.001)
        val shown = runtime.presentedSec(10.0, true, t0 + 100_000_000L, 1f)
        assertEquals(10.1, shown, 0.005)
    }

    @Test
    fun seekSnapsWhenSampleJumps() {
        val runtime = DanmakuRuntime()
        val t0 = 1_000_000_000L
        runtime.presentedSec(10.0, true, t0, 1f)
        val shown = runtime.presentedSec(40.0, true, t0 + 16_000_000L, 1f)
        assertEquals(40.0, shown, 0.001)
    }

    @Test
    fun pauseHoldsLastPresentedEvenIfSampleCrawls() {
        val runtime = DanmakuRuntime()
        val t0 = 1_000_000_000L
        runtime.presentedSec(5.0, true, t0, 1f)
        val paused = runtime.presentedSec(5.05, false, t0 + 16_000_000L, 1f)
        val later = runtime.presentedSec(5.40, false, t0 + 200_000_000L, 1f)
        assertEquals(paused, later, 0.001)
    }

    @Test
    fun doubleSpeedAdvancesTwiceAsFast() {
        val runtime = DanmakuRuntime()
        val t0 = 1_000_000_000L
        runtime.presentedSec(1.0, true, t0, 2f)
        val shown = runtime.presentedSec(1.0, true, t0 + 100_000_000L, 2f)
        assertEquals(1.2, shown, 0.005)
    }

    @Test
    fun pinWhilePlayingJumpsToSeekTarget() {
        val runtime = DanmakuRuntime()
        val t0 = 1_000_000_000L
        runtime.presentedSec(10.0, true, t0, 1f)
        runtime.pin(40.0)
        val shown = runtime.presentedSec(10.0, true, t0 + 16_000_000L, 1f)
        assertEquals(40.0, shown, 0.05)
    }

    @Test
    fun pinDuringPauseJumpsPresentedTime() {
        val runtime = DanmakuRuntime()
        runtime.presentedSec(3.0, true, 1_000_000_000L, 1f)
        runtime.presentedSec(3.0, false, 1_016_000_000L, 1f)
        runtime.pin(12.0)
        assertEquals(12.0, runtime.presentedSec(3.0, false, 1_032_000_000L, 1f), 0.001)
    }

    @Test
    fun normalizationMergesSpamVariants() {
        val base = normalizeDanmaku("前方高能")
        assertEquals(base, normalizeDanmaku("前方高能!!!"))
        assertEquals(base, normalizeDanmaku("前方高能～"))
        assertEquals(base, normalizeDanmaku("前 方 高 能"))
        assertEquals(base, normalizeDanmaku("【前方高能】"))
        assertEquals(normalizeDanmaku("AWSL"), normalizeDanmaku("awsl"))
    }

    @Test
    fun normalizationKeepsDistinctContent() {
        assertTrue(normalizeDanmaku("前方高能") != normalizeDanmaku("前方高能为"))
        assertTrue(normalizeDanmaku("哈哈") != normalizeDanmaku("呵呵"))
        // 纯标点归一后为空，不参与合并（长度门槛在调用侧）。
        assertEquals("", normalizeDanmaku("!!!～～"))
    }
}
