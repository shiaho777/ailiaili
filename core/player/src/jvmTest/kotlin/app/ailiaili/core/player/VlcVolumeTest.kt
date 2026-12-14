package app.ailiaili.core.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VlcVolumeTest {
    @Test
    fun macLowLevelsCompensateForCubicAttenuationAndKeepMute() {
        assertEquals(0, vlcVolumePercent(0f, mac = true))
        assertEquals(14, vlcVolumePercent(.01f, mac = true))
        assertEquals(23, vlcVolumePercent(.05f, mac = true))
        val levels = (0..100).map { vlcVolumePercent(it / 100f, mac = true) }
        assertTrue(levels.zipWithNext().all { (a, b) -> a <= b })
        assertEquals((50..100).toList(), levels.drop(50))
    }

    @Test
    fun otherOutputsKeepTheOriginalScale() {
        for (percent in 0..100) assertEquals(percent, vlcVolumePercent(percent / 100f, mac = false))
    }
}
