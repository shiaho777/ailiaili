package app.ailiaili.core.player

internal enum class AudioRepair { ReselectTrack, RebuildInput }

internal data class AudioReading(
    val atMs: Long,
    val positionMs: Long,
    val frames: Int,
    val decoded: Int,
    val played: Int,
    val lost: Int,
)

internal class AudioRecovery {
    private val samples = ArrayDeque<AudioReading>()
    private var lastOutput: AudioReading? = null
    private var heardAudio = false
    private var repairs = 0

    fun clearWindow() {
        samples.clear()
        lastOutput = null
    }

    fun reset() {
        clearWindow()
        heardAudio = false
        repairs = 0
    }

    fun observe(sample: AudioReading): AudioRepair? {
        if (repairs >= 2) return null
        val previous = samples.lastOrNull()
        if (previous != null && (
                sample.atMs - previous.atMs !in 1..2_500 || sample.positionMs < previous.positionMs ||
                    sample.frames < previous.frames || sample.played < previous.played ||
                    sample.decoded < previous.decoded || sample.lost < previous.lost
                )
        ) clearWindow()
        heardAudio = heardAudio || sample.played > 0 || sample.decoded > 0
        if (!heardAudio) return null

        if (lastOutput?.let { sample.played > it.played } != false) lastOutput = sample
        samples.addLast(sample)
        while (samples.size > 2 && sample.atMs - samples[1].atMs >= 4_000) samples.removeFirst()

        val output = checkNotNull(lastOutput)
        val oldest = samples.first()
        val silent = sample.atMs - output.atMs >= 5_000 && sample.videoAdvancedSince(output)
        val choppy = sample.atMs - oldest.atMs >= 4_000 && sample.videoAdvancedSince(oldest) &&
            sample.lost - oldest.lost >= 8
        if (!silent && !choppy) return null
        val action = if (repairs == 0) AudioRepair.ReselectTrack else AudioRepair.RebuildInput
        repairs++
        clearWindow()
        return action
    }

    private fun AudioReading.videoAdvancedSince(older: AudioReading): Boolean =
        positionMs - older.positionMs >= 2_500 && frames - older.frames >= 6
}
