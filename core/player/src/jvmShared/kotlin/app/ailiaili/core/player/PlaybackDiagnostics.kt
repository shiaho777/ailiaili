package app.ailiaili.core.player

enum class PlaybackStall { WaitingForData, Buffering, Video, Unknown }
enum class PlaybackRecovery { Backup, Refetch, SoftwareDecoder, Reopen, AudioTrack }

internal data class FirstPacket(val elapsedMs: Long, val alternate: Boolean = false)

internal class MediaOpening {
    @Volatile var packet: FirstPacket? = null
}

class PlaybackDiagnostics internal constructor() {
    private val started = System.nanoTime()
    @Volatile internal var opening = MediaOpening()
    val firstPacketMs: Long? get() = opening.packet?.elapsedMs
    val alternateStart: Boolean get() = opening.packet?.alternate == true
    @Volatile var firstFrameMs: Long? = null
        private set
    @Volatile var stall: PlaybackStall? = null
        internal set
    @Volatile var recovery: PlaybackRecovery? = null
        internal set

    internal fun rendered() {
        if (firstFrameMs == null) firstFrameMs = (System.nanoTime() - started) / 1_000_000
    }

    fun refetched() {
        recovery = PlaybackRecovery.Refetch
    }

    fun stoppedAdvancing(buffering: Boolean, bufferedMs: Long?, positionMs: Long) {
        stall = when {
            !buffering -> PlaybackStall.Unknown
            bufferedMs != null && bufferedMs in 0..positionMs -> PlaybackStall.WaitingForData
            else -> PlaybackStall.Buffering
        }
    }
}
