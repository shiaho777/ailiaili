package app.ailiaili.core.network

internal class RouteTimings(private val now: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private data class Sample(
        val latency: Long,
        val reusableCost: Long,
        val at: Long,
        val failed: Boolean,
        val validated: Boolean,
    )
    private data class Track(val host: String, val audio: Boolean)
    private val samples = LinkedHashMap<Track, Sample>()
    private var generation = 0L

    @Synchronized
    fun reset() {
        generation++
        samples.clear()
    }

    @Synchronized
    fun generation(): Long = generation

    @Synchronized
    fun record(
        host: String,
        elapsed: Long,
        failed: Boolean,
        epoch: Long,
        overtaken: Boolean = false,
        audio: Boolean = false,
        setupMs: Long = 0,
    ) {
        if (epoch != generation || host.isBlank()) return
        val track = Track(host, audio)
        val previous = recent(track)
        val latency = elapsed.coerceIn(1, 8_000)
        if (overtaken && previous?.failed == true) return
        val estimate = when {
            overtaken -> maxOf(latency, previous?.latency ?: 0)
            failed || previous == null || previous.failed -> latency
            else -> (previous.latency + 2 * latency) / 3
        }
        val reusable = if (!failed && !overtaken && setupMs in 1..latency) {
            minOf(estimate, latency - setupMs * 3 / 4)
        } else estimate
        samples.remove(track)
        samples[track] = Sample(estimate, reusable, now(), failed, !failed && !overtaken)
        if (samples.size > 64) samples.remove(samples.keys.first())
    }

    private fun recent(track: Track): Sample? = samples[track]?.takeIf {
        now() - it.at < if (it.failed) 60_000L else 180_000L
    }

    private fun estimate(host: String, audio: Boolean) =
        recent(Track(host, audio)) ?: recent(Track(host, !audio))

    @Synchronized
    fun validated(host: String, audio: Boolean = false): Boolean = estimate(host, audio)?.validated == true

    @Synchronized
    fun cost(host: String, audio: Boolean = false): Long {
        val sample = estimate(host, audio) ?: return 150
        if (sample.failed) return 10_000
        return if (now() - sample.at < 30_000) sample.reusableCost else sample.latency
    }

    @Synchronized
    fun standbyDelay(host: String, audio: Boolean = false): Long = when (val sample = estimate(host, audio)) {
        null -> 15
        else -> when {
            sample.failed -> 0
            !sample.validated || sample.latency >= 180 -> 25
            sample.latency >= 90 -> 40
            else -> (sample.latency * 3 / 2).coerceIn(50, 70)
        }
    }

    @Synchronized
    fun reconnectDelay(host: String, audio: Boolean): Long {
        val sample = estimate(host, audio) ?: return 240
        if (sample.failed || sample.latency >= 250) return 180
        return (sample.latency * 3 / 2 + 90).coerceIn(185, 290)
    }
}
