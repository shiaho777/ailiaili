package app.ailiaili.core.player

import app.ailiaili.core.model.ioDispatcher
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object DesktopPlayback {
    private val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
    private val factories = mutableMapOf<Boolean, MediaPlayerFactory>()
    private var players = 0
    private var closing = false

    init {
        Runtime.getRuntime().addShutdownHook(Thread({ shutdown() }, "vlc-shutdown"))
    }

    fun warmUp(highQualityAudio: Boolean, hardwareDecoding: Boolean) {
        CoroutineScope(ioDispatcher).launch {
            runCatching { prepareDecoder(highQualityAudio, hardwareDecoding) }
        }
    }

    internal suspend fun prepareDecoder(highQualityAudio: Boolean, hardwareDecoding: Boolean): Boolean = withContext(ioDispatcher) {
        val engine = PlayerEngine(preview = true)
        var sample: java.nio.file.Path? = null
        try {
            engine.configureCompatibility(hardwareDecoding, highQualityAudio)
            engine.prepare()
            if (!System.getProperty("os.name").startsWith("Mac", ignoreCase = true)) return@withContext false
            val data = DesktopPlayback::class.java.getResourceAsStream("decoder-warmup.mp4")?.use { it.readBytes() }
                ?: return@withContext false
            val path = Files.createTempFile("ailiaili-decoder-", ".mp4")
            sample = path
            Files.write(path, data)
            engine.playFiles(path.toString(), null, 0L)
            withTimeoutOrNull(1_500) { engine.frames.first { it > 0 } } != null
        } finally {
            engine.release()
            sample?.let { Files.deleteIfExists(it) }
        }
    }

    @Synchronized
    internal fun acquire(highQualityAudio: Boolean): MediaPlayerFactory {
        check(!closing)
        val speex = windows && highQualityAudio
        val factory = factories.getOrPut(speex) { openFactory(speex) }
        players++
        return factory
    }

    @Synchronized
    internal fun drop(factory: MediaPlayerFactory) {
        check(players > 0 && factory in factories.values)
        players--
        if (closing && players == 0) shutdown()
    }

    @Synchronized
    private fun shutdown() {
        closing = true
        if (players > 0) return
        factories.values.forEach { runCatching { it.release() } }
        factories.clear()
    }
}

private fun openFactory(highQualityAudio: Boolean): MediaPlayerFactory {
    val discovery = VlcLocator.prepareDiscovery()
    val args = buildList {
        add(if (System.getProperty("os.name").contains("mac", ignoreCase = true)) "--avcodec-hw=videotoolbox" else "--avcodec-hw=any")
        add("--scaletempo-stride=12")
        add("--scaletempo-search=5")
        add("--no-osd")
        add("--drop-late-frames")
        add("--skip-frames")
        add("--no-video-title-show")
        if (highQualityAudio) add("--audio-resampler=speex")
    }
    return try {
        MediaPlayerFactory(discovery, *args.toTypedArray())
    } catch (failure: RuntimeException) {
        if (failure.cause is LinkageError) throw failure
        MediaPlayerFactory(discovery)
    }
}
