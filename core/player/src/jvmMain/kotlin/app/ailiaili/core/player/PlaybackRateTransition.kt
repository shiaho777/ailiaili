package app.ailiaili.core.player

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow

internal class PlaybackRateTransition(private val initial: Float, val target: Float) {
    private val multiplier = target / initial
    val steps = ceil(abs(ln(multiplier)) / MAX_LOG_STEP).toInt().coerceIn(1, MAX_STEPS)

    fun rateAt(step: Int): Float =
        if (step == steps) target else initial * multiplier.pow(step.toFloat() / steps)

    companion object {
        const val FRAME_INTERVAL_MS = 16L
        private const val MAX_LOG_STEP = 0.028f
        private const val MAX_STEPS = 40
    }
}
