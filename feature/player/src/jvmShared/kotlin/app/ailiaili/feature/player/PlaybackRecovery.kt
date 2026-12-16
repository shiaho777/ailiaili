package app.ailiaili.feature.player

import app.ailiaili.core.model.Danmaku

internal class LiveRecovery {
    private var attempts = 0
    private var rendered = false
    private var stableSince: Long? = null

    fun starting() {
        rendered = false
        stableSince = null
    }

    fun firstFrame() {
        rendered = true
    }

    fun observe(playing: Boolean, nowMs: Long) {
        if (!rendered || !playing) {
            stableSince = null
            return
        }
        val start = stableSince ?: nowMs.also { stableSince = it }
        if (nowMs - start >= 10_000) attempts = 0
    }

    fun retry(): Int? {
        starting()
        if (attempts >= Limit) return null
        return ++attempts
    }

    fun reset() {
        attempts = 0
        starting()
    }

    companion object {
        const val Limit = 3
    }
}

internal class DanmakuWindow {
    private val segments = mutableMapOf<Int, List<Danmaku>>()
    private val failures = mutableMapOf<Int, Pair<Int, Long>>()
    private var active = -1

    fun moveTo(index: Int): Boolean {
        if (index == active) return false
        active = index
        val keep = index - 1..index + 1
        segments.keys.retainAll(keep)
        failures.keys.retainAll(keep)
        return true
    }

    fun needs(index: Int, nowMs: Long): Boolean {
        if (index in segments) return false
        val (count, next) = failures[index] ?: return true
        return count < 4 && nowMs >= next
    }

    fun resetFailures() = failures.clear()

    fun failed(index: Int, nowMs: Long) {
        val count = (failures[index]?.first ?: 0) + 1
        failures[index] = count to (nowMs + (2_000L shl (count - 1)))
    }

    fun loaded(index: Int, items: List<Danmaku>) {
        failures.remove(index)
        segments[index] = items
    }

    fun merged(local: List<Danmaku>): List<Danmaku> {
        val remote = segments.values.flatten()
        val extra = local.filter { echo ->
            remote.none { it.text == echo.text && kotlin.math.abs(it.timeSec - echo.timeSec) < 1.0 }
        }
        return (remote + extra).sortedBy { it.timeSec }
    }
}
