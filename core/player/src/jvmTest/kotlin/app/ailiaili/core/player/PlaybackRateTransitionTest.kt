package app.ailiaili.core.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackRateTransitionTest {
    @Test
    fun reachesBoostAndRestoresBaseSpeedWithSmallRateChanges() {
        for ((initial, target) in listOf(1f to 3f, 3f to 1f, 3f to 1.5f)) {
            val transition = PlaybackRateTransition(initial, target)
            val rates = listOf(initial) + (1..transition.steps).map(transition::rateAt)

            assertEquals(target, rates.last())
            assertTrue(rates.zipWithNext().all { (before, after) ->
                if (target > initial) after / before in 1f..1.03f else before / after in 1f..1.03f
            })
            assertTrue((transition.steps - 1) * PlaybackRateTransition.FRAME_INTERVAL_MS < 650)
        }
    }
}
