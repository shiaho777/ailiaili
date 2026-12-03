package app.ailiaili.core.player

fun playbackSeekTarget(positionMs: Long, durationMs: Long): Long {
    val target = positionMs.coerceAtLeast(0L)
    if (durationMs <= 0L || target < durationMs) return target
    return durationMs - (durationMs / 10).coerceIn(1L, 1_000L)
}

fun playbackResumePosition(positionMs: Long, durationMs: Long): Long =
    app.ailiaili.core.model.playbackResumePosition(positionMs, durationMs)
