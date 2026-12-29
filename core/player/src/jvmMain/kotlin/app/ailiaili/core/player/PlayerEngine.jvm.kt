package app.ailiaili.core.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.LocalAwtWindow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.PlayerScale
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.playbackDispatcher
import app.ailiaili.core.network.CdnPicker
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.media.TrackType
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat
import java.awt.EventQueue
import java.awt.Frame
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.cbrt
import kotlin.math.roundToInt

actual class PlayerEngine actual constructor(private val preview: Boolean) {
    @Volatile private var metrics = PlaybackDiagnostics()
    actual val diagnostics: PlaybackDiagnostics get() = metrics
    actual val waitingToPlay: Boolean get() = !paused && !finished

    private val listeners = CopyOnWriteArraySet<PlaybackListener>()
    private var backups: List<String> = emptyList()
    @Volatile private var audioUrl: String? = null
    @Volatile private var videoUrl: String? = null
    @Volatile private var audioOnly = false
    @Volatile private var live = false
    private var speed = 1f
    private var rateTransition: PlaybackRateTransition? = null
    private var splitAudioDelayUs = 0L
    private var splitRatePrimed = false
    @Volatile private var volumeLevel = 1f

    /** 已自然播完：此时对 input 发 seek 无效（只改 Time 不重建画面），必须重建 Media。 */
    @Volatile private var finished = false

    private enum class SeekStage { Initial, Retried, Rebuilt, Failed }

    private data class SeekAttempt(
        val target: Long,
        val stage: SeekStage,
        val confirmedPosition: Long,
        val landing: SeekLanding,
    )

    private data class QueuedSeek(val mediaTag: String, val target: Long)

    private var pausedSplitTarget: Long? = null
    private val pendingSeek = AtomicReference<SeekAttempt?>()
    private val playbackWorker = ScheduledThreadPoolExecutor(1) { runnable ->
        Thread(runnable, "vlc-playback").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
    private val seekCommand = LatestPlaybackCommand(playbackWorker, ::applySeek)
    private val speedCommand = LatestPlaybackCommand(playbackWorker, ::changePlaybackSpeed)
    private val volumeCommand = LatestPlaybackCommand<Unit>(playbackWorker) {
        synchronized(gate) { if (!dead) applyVolume() }
    }
    private var volumeRetry: ScheduledFuture<*>? = null
    private val audioRecovery = AudioRecovery()
    private var healthWatchScheduled = false
    private var audioWatchResumeAt = 0L
    private var monitoredAudioSources: Pair<String, String>? = null
    private var lastAudioTrack: Int? = null

    @Volatile private var videoWatch: VideoWatchdog? = null
    @Volatile private var paused = false
    @Volatile private var softwareRecovery = false
    @Volatile private var hardwareDecoding = true
    @Volatile private var highQualityAudio = false

    actual fun configureCompatibility(hardwareDecoding: Boolean, highQualityAudio: Boolean) {
        this.hardwareDecoding = hardwareDecoding
        this.highQualityAudio = highQualityAudio
    }

    private val pump = FramePump()
    private val firstFrameDelivered = AtomicBoolean(false)
    @Volatile private var decodedAspectRatio: Float? = null
    private val clock = PlaybackClock()
    val frameGeneration: Int get() = pump.frameGeneration
    internal val frames get() = pump.frames

    private val gate = Any()
    @Volatile private var dead = false
    private var factory: MediaPlayerFactory? = null
    private var media: EmbeddedMediaPlayer? = null
    @Volatile private var replayCache: ReplayCache? = null
    private val cacheLock = Any()
    @Volatile private var usingReplayCache = false
    @Volatile private var bypassReplayCacheFor: String? = null

    // vlcj/JNA 不会替我们强引用这些回调；只把对象传给 native 的话，
    // 播放一段时间后 JVM GC 掉回调，native 再调就会 SIGTRAP。
    // 必须持有到 release() 为止。
    private var bufferFormatCallback: BufferFormatCallback? = null
    private var renderCallback: RenderCallback? = null
    private var videoSurface: VideoSurface? = null
    private var eventAdapter: MediaPlayerEventAdapter? = null

    private val queuedSeek: QueuedSeek? get() = seekCommand.latest?.takeIf { it.mediaTag == loadedTag }
    actual val currentPosition: Long get() = queuedSeek?.target ?: clock.positionMs
    actual val duration: Long get() = clock.durationMs
    actual val videoAspectRatio: Float? get() = decodedAspectRatio
    actual val bufferedPositionMs: Long?
        get() = clock.durationMs.takeIf { videoUrl?.startsWith("file:") == true && it > 0L }
    actual val isPlaying: Boolean get() = clock.playing
    actual val isSeekPending: Boolean get() = queuedSeek != null || pendingSeek.get() != null
    actual val isBuffering: Boolean
        get() = clock.buffering || queuedSeek != null || pendingSeek.get()?.let { it.stage != SeekStage.Failed } == true ||
            !paused && videoWatch?.initialFrame == pump.frameGeneration
    actual val playbackSpeed: Float get() = clock.speed
    actual var volume: Float
        get() = volumeLevel
        set(value) {
            val next = value.coerceIn(0f, 1f)
            if (volumeLevel == next) return
            volumeLevel = next
            requestVolumeUpdate()
        }

    @Volatile
    private var networkCaching = app.ailiaili.core.model.NETWORK_CACHING_DEFAULT_MS

    actual var networkCachingMs: Int
        get() = networkCaching
        set(value) {
            networkCaching = value.coerceIn(
                app.ailiaili.core.model.NETWORK_CACHING_MIN_MS,
                app.ailiaili.core.model.NETWORK_CACHING_MAX_MS,
            )
        }

    private val mediaKeys = object : DesktopMediaKeys.Handler {
        override fun onMediaKey(action: Int) {
            if (dead || DesktopMediaKeys.handler !== this) return
            when (action) {
                0 -> if (isPlaying) pause() else play()
                3 -> pause()
                else -> mediaKeyNav?.invoke(action)
            }
        }
    }

    @Synchronized
    actual fun setMediaInfo(title: String, artist: String) {
        if (preview || dead) return
        DesktopMediaKeys.start()
        DesktopMediaKeys.bind(mediaKeys)
    }

    @Volatile
    private var mediaKeyNav: ((Int) -> Unit)? = null

    @Synchronized
    actual fun setMediaKeyNav(nav: ((Int) -> Unit)?) {
        if (preview || dead) return
        mediaKeyNav = nav
        if (nav == null) DesktopMediaKeys.unbind(mediaKeys)
    }

    actual fun play() {
        enqueuePlayback {
            val target = pausedSplitTarget
            pausedSplitTarget = null
            media?.controls()?.play()
            if (target != null && queuedSeek == null && !finished) seekInput(target)
        }
    }

    actual fun pause() {
        enqueuePlayback { media?.controls()?.setPause(true) }
    }

    actual fun seekTo(positionMs: Long) {
        val tag = loadedTag
        if (dead || tag.isBlank()) return
        seekCommand.submit(QueuedSeek(tag, playbackSeekTarget(positionMs, clock.durationMs)))
    }

    private fun applySeek(seek: QueuedSeek) {
        synchronized(gate) {
            if (dead || seek.mediaTag != loadedTag || seekCommand.latest !== seek) return
            splitRatePrimed = false
            setSplitAudioDelay(media, 0L)
            suspendAudioObservation()
            audioRecovery.reset()
            videoWatch?.seek(paused)
            val target = playbackSeekTarget(seek.target, clock.durationMs)
            pausedSplitTarget = target.takeIf { paused && monitoredAudioSources != null }
            if (finished && !live && !(if (audioOnly) audioUrl else videoUrl).isNullOrBlank()) {
                runCatching { rebuildAt(target, SeekStage.Initial) }
            } else {
                seekInput(target)
            }
        }
        notify { it.onPositionJump() }
    }

    private fun seekInput(target: Long) {
        val confirmed = pendingSeek.get()?.confirmedPosition ?: clock.positionMs
        val attempt = SeekAttempt(target, SeekStage.Initial, confirmed, newSeekLanding(target))
        pendingSeek.set(attempt)
        clock.acceptSeek(target)
        if (usingReplayCache && !live) {
            runCatching {
                if (!audioOnly) replayCache?.prepareSeek(videoUrl, target)
                replayCache?.prepareSeek(audioUrl, target)
            }
        }
        runCatching { media?.controls()?.setTime(target) }
        scheduleSeekCheck(attempt, 2_500)
    }

    private fun scheduleSeekCheck(attempt: SeekAttempt, delayMs: Long) {
        runCatching {
            playbackWorker.schedule({ recoverSeek(attempt, endedEarly = false) }, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    private fun recoverSeek(attempt: SeekAttempt, endedEarly: Boolean) {
        synchronized(gate) {
            if (dead || queuedSeek != null || pendingSeek.get() !== attempt || attempt.stage == SeekStage.Failed) return
            if (!endedEarly) {
                val actual = runCatching { media?.status()?.time() }.getOrNull()
                if (actual != null && attempt.landing.confirms(actual, attempt.target, pump.frameGeneration, clock.playing)) {
                    if (pendingSeek.compareAndSet(attempt, null)) clock.acceptTime(actual)
                    return
                }
            }
            val missingFrame = clock.playing && attempt.landing.missingFrame(pump.frameGeneration)
            if (attempt.stage == SeekStage.Initial && !endedEarly) {
                val retry = attempt.copy(stage = SeekStage.Retried, landing = SeekLanding(attempt.landing.needsVideoFrame))
                if (!pendingSeek.compareAndSet(attempt, retry)) return
                runCatching { media?.controls()?.setTime(attempt.target) }
                scheduleSeekCheck(retry, 2_000)
                return
            }
            val url = if (audioOnly) audioUrl else videoUrl
            val localEarlyEnd = endedEarly && url?.startsWith("file:") == true
            if (attempt.stage != SeekStage.Rebuilt && !live && (url?.startsWith("http") == true || missingFrame || localEarlyEnd)) {
                if (pendingSeek.get() !== attempt) return
                if (missingFrame || localEarlyEnd) softwareRecovery = true
                runCatching { rebuildAt(attempt.target, SeekStage.Rebuilt) }
                    .onFailure { notify { listener -> listener.onError() } }
                return
            }
            val requiresRecovery = endedEarly || missingFrame || !live && url?.startsWith("http") == true
            val failed = if (requiresRecovery) attempt.copy(stage = SeekStage.Failed) else null
            if (pendingSeek.compareAndSet(attempt, failed)) {
                clock.acceptSeek(if (requiresRecovery) attempt.target else attempt.confirmedPosition)
                if (requiresRecovery) {
                    clock.acceptPlaying(false)
                    notify { it.onError() }
                }
            }
        }
    }

    actual fun setPlaybackSpeed(speed: Float) {
        if (!dead) speedCommand.submit(speed)
    }

    private fun changePlaybackSpeed(speed: Float) {
        synchronized(gate) {
            if (dead || this.speed == speed) return
            this.speed = speed
            rateTransition = null
            suspendAudioObservation()
            val player = media
            if (player == null || !clock.playing || live || isSeekPending || volumeLevel <= 0f) {
                setSplitAudioDelay(player, 0L)
                applyPlaybackRate(player, speed)
                return
            }
            val transition = PlaybackRateTransition(clock.speed, speed)
            rateTransition = transition
            advancePlaybackRate(player, transition, step = 1)
        }
    }

    private fun advancePlaybackRate(player: EmbeddedMediaPlayer, transition: PlaybackRateTransition, step: Int) {
        val continuous = clock.playing && !isSeekPending && volumeLevel > 0f
        val finished = step == transition.steps || !continuous
        val next = if (finished) transition.target else transition.rateAt(step)
        if (continuous && monitoredAudioSources != null) {
            val change = splitTrackLookaheadUs(next) - splitTrackLookaheadUs(clock.speed)
            val adjustment = if (splitRatePrimed) change.coerceAtMost(0L) else change
            val delayUs = splitAudioDelayUs + adjustment
            setSplitAudioDelay(player, delayUs.coerceAtLeast(0L))
        } else setSplitAudioDelay(player, 0L)
        applyPlaybackRate(player, next)
        if (finished) {
            if (splitAudioDelayUs > 0L) settleSplitAudioDelay(player, transition, splitAudioDelayUs, 1)
            else rateTransition = null
            suspendAudioObservation()
        } else {
            playbackWorker.schedule({
                synchronized(gate) {
                    if (!dead && rateTransition === transition) advancePlaybackRate(player, transition, step + 1)
                }
            }, PlaybackRateTransition.FRAME_INTERVAL_MS, TimeUnit.MILLISECONDS)
        }
    }

    private fun setSplitAudioDelay(player: EmbeddedMediaPlayer?, delayUs: Long) {
        if (delayUs == splitAudioDelayUs) return
        player?.audio()?.setDelay(delayUs)
        splitAudioDelayUs = delayUs
    }

    private fun settleSplitAudioDelay(
        player: EmbeddedMediaPlayer,
        transition: PlaybackRateTransition,
        initialUs: Long,
        step: Int,
    ) {
        playbackWorker.schedule({
            synchronized(gate) {
                if (dead || rateTransition !== transition) return@synchronized
                val t = if (clock.playing && !isSeekPending && volumeLevel > 0f) step / 100.0 else 1.0
                setSplitAudioDelay(player, (initialUs * (1.0 - t * t * (3.0 - 2.0 * t))).toLong())
                if (splitAudioDelayUs == 0L) {
                    if (step == 100 && transition.target >= 2f) splitRatePrimed = true
                    rateTransition = null
                } else settleSplitAudioDelay(player, transition, initialUs, step + 1)
            }
        }, if (step == 1) 1_200L else 110L, TimeUnit.MILLISECONDS)
    }

    private fun applyPlaybackRate(player: EmbeddedMediaPlayer?, speed: Float) {
        player?.controls()?.setRate(speed)
        clock.acceptSpeed(speed)
    }

    @Synchronized
    actual fun addListener(listener: PlaybackListener) {
        if (!dead) listeners.add(listener)
    }

    actual fun removeListener(listener: PlaybackListener) {
        listeners.remove(listener)
    }

    actual fun prepareVod() {
        if (!preview) cache()
        prepare()
    }

    actual fun prepare() {
        synchronized(gate) {
            if (dead || media != null) return
            val (created, player) = runCatching { openPlayer() }.getOrElse {
                throw IllegalStateException(VlcLocator.friendlyError(it.message, VlcLocator.locate() != null), it)
            }
            factory = created
            media = player
        }
    }

    private fun cache(): ReplayCache? = synchronized(cacheLock) {
        if (dead) return null
        replayCache ?: runCatching {
            if (preview) ReplayCache.open(maxStoredOffset = 8L * 1024 * 1024) else ReplayCache.open()
        }.getOrNull()?.also { replayCache = it }
    }

    actual suspend fun prefetch(info: PlayInfo, refresh: OpeningRefresh?) {
        if (preview || dead || loadedTag.isNotEmpty() || !info.videoUrl.startsWith("http")) return
        withContext(playbackDispatcher) {
            synchronized(cacheLock) {
                if (dead || loadedTag.isNotEmpty()) return@synchronized
                val cache = cache() ?: return@synchronized
                cache.retain(listOfNotNull(info.videoUrl, info.audioUrl).toSet())
                val fraction = if (info.durationMs > 0) networkCaching.toDouble() / info.durationMs else 0.0
                cache.wrapPair(info.videoUrl, info.audioUrl, fraction, true, info.videoStandby, info.audioStandby, info.retrySlowConnection, refresh)
            }
        }
    }

    actual fun freeze() {
        clock.acceptPlaying(false)
        pump.halt()
        runCatching { pause() }
    }

    actual suspend fun play(info: PlayInfo, positionMs: Long, audioOnly: Boolean, refresh: OpeningRefresh?) = withPlaybackLock {
        if (dead) return@withPlaybackLock
        metrics = PlaybackDiagnostics()
        live = false
        if (loadedTag != info.videoUrl) softwareRecovery = false
        backups = info.backupUrls
        audioUrl = info.audioUrl
        videoUrl = info.videoUrl
        loadedTag = info.videoUrl
        this.audioOnly = audioOnly && !info.audioUrl.isNullOrBlank()
        val url = if (this.audioOnly) info.audioUrl.orEmpty() else info.videoUrl
        start(
            url, if (this.audioOnly) null else info.audioUrl, positionMs, expectedDuration = info.durationMs,
            opening = info.takeUnless { preview || this.audioOnly },
            refresh = refresh,
        )
        if (!preview && info.retrySlowConnection && info.audioUrl != null) {
            CdnPicker.playbackStarted(info.videoUrl, info.backupUrls)
        }
    }

    actual fun playAudioOnly(positionMs: Long): Boolean {
        val audio = audioUrl?.takeIf { it.isNotBlank() } ?: return false
        live = false
        audioOnly = true
        val expectedTag = loadedTag
        val knownLength = clock.durationMs
        return enqueuePlayback {
            if (loadedTag != expectedTag || !audioOnly) return@enqueuePlayback
            runCatching { start(audio, null, positionMs, expectedDuration = knownLength) }
                .onFailure { notify { listener -> listener.onError() } }
        }
    }

    actual fun restoreVideo(positionMs: Long) {
        val video = videoUrl?.takeIf { it.isNotBlank() } ?: return
        live = false
        audioOnly = false
        val expectedTag = loadedTag
        val knownLength = clock.durationMs
        enqueuePlayback {
            if (loadedTag != expectedTag || audioOnly) return@enqueuePlayback
            runCatching { start(video, audioUrl, positionMs, expectedDuration = knownLength) }
                .onFailure { notify { listener -> listener.onError() } }
        }
    }

    actual suspend fun failOver(positionMs: Long): Boolean {
        val tag = loadedTag
        return withPlaybackLock {
            if (dead || loadedTag != tag) return@withPlaybackLock false
            val next = backups.firstOrNull() ?: return@withPlaybackLock false
            live = false
            backups = backups.drop(1)
            videoUrl = next
            metrics.recovery = PlaybackRecovery.Backup
            start(next, audioUrl, positionMs, expectedDuration = clock.durationMs)
            true
        }
    }

    actual suspend fun playLive(url: String) = withPlaybackLock {
        if (dead) return@withPlaybackLock
        metrics = PlaybackDiagnostics()
        live = true
        softwareRecovery = false
        audioOnly = false
        audioUrl = null
        videoUrl = url
        loadedTag = url
        start(url, null, 0)
    }

    actual suspend fun playFiles(videoPath: String, audioPath: String?, positionMs: Long) = withPlaybackLock {
        if (dead) return@withPlaybackLock
        metrics = PlaybackDiagnostics()
        live = false
        audioOnly = false
        backups = emptyList()
        videoUrl = localMediaUri(videoPath)
        if (loadedTag != videoUrl) softwareRecovery = false
        loadedTag = videoUrl.orEmpty()
        audioUrl = audioPath?.let(::localMediaUri)
        start(videoUrl.orEmpty(), audioUrl, positionMs)
    }

    @Synchronized
    private fun beginRelease(): Boolean {
        if (dead) return false
        dead = true
        DesktopMediaKeys.unbind(mediaKeys)
        mediaKeyNav = null
        listeners.clear()
        pump.halt()
        return true
    }

    internal actual fun dispose() {
        if (beginRelease()) {
            ioDispatcher.dispatch(kotlin.coroutines.EmptyCoroutineContext) { releaseResources() }
        }
    }

    actual fun release() {
        if (beginRelease()) releaseResources()
    }

    private fun releaseResources() {
        synchronized(gate) {
            playbackWorker.shutdownNow()
            synchronized(cacheLock) {
                runCatching { replayCache?.close() }
                replayCache = null
            }
            runCatching { media?.release() }
            factory?.let(DesktopPlayback::drop)
            media = null
            factory = null
            bufferFormatCallback = null
            renderCallback = null
            videoSurface = null
            eventAdapter = null
            pump.release()
        }
    }

    private suspend fun <T> withPlaybackLock(block: () -> T): T = withContext(playbackDispatcher) {
        synchronized(gate) {
            ensureActive()
            block()
        }
    }

    private fun enqueuePlayback(block: () -> Unit): Boolean = runCatching {
        playbackWorker.execute {
            synchronized(gate) {
                if (!dead) block()
            }
        }
    }.isSuccess

    private fun requestVolumeUpdate() {
        if (!dead) volumeCommand.submit(Unit)
    }

    private fun applyVolume(attempt: Int = 0) {
        volumeRetry?.cancel(false)
        volumeRetry = null
        val player = media ?: return
        val applied = player.audio().setVolume(vlcVolumePercent(volumeLevel, isMac))
        if (applied || loadedTag.isBlank() || attempt >= 8) return
        volumeRetry = playbackWorker.schedule({
            synchronized(gate) {
                if (!dead) applyVolume(attempt + 1)
            }
        }, 150, TimeUnit.MILLISECONDS)
    }

    internal fun withFrame(draw: (org.jetbrains.skia.Image) -> Unit) = pump.withFrame(draw)

    internal suspend fun redrawLateOpening(redraw: OpeningRedraw) {
        if (preview || dead || firstFrameDelivered.get()) return
        pump.frames.first { it > 0 }
        val watch = videoWatch ?: return
        redraw.ifDelayed { !dead && videoWatch === watch && !firstFrameDelivered.get() }
    }

    internal fun frameDrawn() {
        if (firstFrameDelivered.get()) return
        val watch = videoWatch ?: return
        if (pump.frameGeneration != watch.initialFrame && firstFrameDelivered.compareAndSet(false, true)) {
            metrics.rendered()
            notify { it.onFirstFrame() }
        }
    }

    actual suspend fun snapshot(displayName: String): String? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                // 独立副本：编码期间播放侧换分辨率/释放不会关掉它；
                // 也不把截图误标成「正在显示」干扰帧槽位选择。
                val image = pump.snapshotCopy() ?: return@runCatching null
                val data = image.use { it.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG) }
                    ?: return@runCatching null
                val safe = displayName.ifBlank { "snapshot" }.replace(Regex("""[\\/:*?"<>|]"""), "_")
                val dir = File(System.getProperty("user.home"), "Pictures/ailiaili").also { it.mkdirs() }
                val file = File(dir, "$safe-${System.currentTimeMillis() / 1000}.png")
                file.writeBytes(data.bytes)
                "截图已保存到 ${file.absolutePath}"
            }.getOrNull()
        }

    @Volatile private var loadedTag = ""

    actual val mediaTag: String get() = loadedTag

    private fun start(
        url: String,
        slave: String?,
        positionMs: Long,
        seekStage: SeekStage = SeekStage.Initial,
        expectedDuration: Long = 0,
        opening: PlayInfo? = null,
        refresh: OpeningRefresh? = null,
    ) = synchronized(gate) {
        val player = checkNotNull(media) { "播放器尚未初始化，请重试" }
        check(url.isNotBlank()) { "播放地址为空，请重试" }
        rateTransition = null
        splitRatePrimed = false
        setSplitAudioDelay(player, 0L)
        val sources = slave?.takeIf { !preview && !live && !audioOnly && it.isNotBlank() }?.let { url to it }
        pausedSplitTarget = null
        if (sources != monitoredAudioSources) {
            audioRecovery.reset()
            lastAudioTrack = null
            monitoredAudioSources = sources
        }
        suspendAudioObservation()
        videoWatch = null
        if (!preview && !live && !audioOnly && !healthWatchScheduled) {
            playbackWorker.scheduleWithFixedDelay({ runCatching { checkPlaybackHealth() } }, 1, 1, TimeUnit.SECONDS)
            healthWatchScheduled = true
        }
        firstFrameDelivered.set(false)
        decodedAspectRatio = null
        paused = false
        val confirmed = pendingSeek.get()?.confirmedPosition ?: clock.positionMs
        val attempt = positionMs.takeIf { it > 0 && !live }?.let { target ->
            val landing = if (seekStage == SeekStage.Rebuilt) newSeekLanding(target) else SeekLanding(false)
            SeekAttempt(target, seekStage, confirmed, landing)
        }
        pendingSeek.set(attempt)
        finished = false
        if (seekStage != SeekStage.Rebuilt) clock.acceptPlaying(false)
        clock.resetLength(expectedDuration)
        val cache = if (!live && url.startsWith("http") && loadedTag != bypassReplayCacheFor) {
            cache()
        } else null
        val prebufferFraction = if (expectedDuration > 0) networkCaching.toDouble() / expectedDuration else 0.0
        val retrySlowConnection = opening?.retrySlowConnection == true
        val prime = !live && seekStage == SeekStage.Initial &&
            (!slave.isNullOrBlank() || opening?.videoStandby != null || retrySlowConnection)
        val (input, audio) = cache?.wrapPair(
            url, slave, prebufferFraction, prime, opening?.videoStandby, opening?.audioStandby, retrySlowConnection, refresh,
        ) ?: (url to slave)
        usingReplayCache = input != url || audio != slave
        if (input != url && metrics.firstPacketMs == null) cache?.opening(url)?.let { metrics.opening = it }
        val options = buildList {
            add(if (live) ":http-referrer=https://live.bilibili.com/" else ":http-referrer=https://www.bilibili.com/")
            add(":http-user-agent=${app.ailiaili.core.model.effectiveUserAgent()}")
            val bufferedTracks = input != url && (slave == null || audio != slave) && prebufferFraction > 0
            val software = softwareRecovery || !hardwareDecoding
            val clockBuffer = BufferPolicy.desktopPresentationMs(software, isMac)
            add(":network-caching=${if (bufferedTracks) clockBuffer else networkCaching}")
            if (!live) add(":file-caching=$clockBuffer")
            if (software) {
                add(":avcodec-hw=none")
                if (isMac) add(":codec=avcodec,all")
            }
            // libvlc 自带的 mp4 解复用器读不出 B 站 fMP4 的最后一个分片，
            // 长视频片尾最后 1~2 秒会没有声音；avformat 能完整读到 sidx 末段。
            add(":demux=avformat")
            if (!audio.isNullOrBlank()) add(":input-slave=$audio")
            if (positionMs > 0) add(":start-time=${positionMs / 1000.0}")
        }
        clock.acceptSeek(positionMs.coerceAtLeast(0L))
        clock.acceptSpeed(speed)
        if (!preview && !live && !audioOnly) videoWatch = VideoWatchdog(pump.frameGeneration)
        applyVolume()
        try {
            check(player.media().play(input, *options.toTypedArray())) { "VLC 无法打开这条媒体" }
        } catch (failure: Throwable) {
            videoWatch = null
            pendingSeek.set(null)
            throw failure
        }
        replayCache?.retain(if (cache == null) emptySet() else listOfNotNull(videoUrl, audioUrl).toSet())
        applyVolume()
        player.controls().setRate(speed)
        if (attempt != null) scheduleSeekCheck(attempt, if (seekStage == SeekStage.Rebuilt) 6_000 else 4_000)
        Unit
    }

    private fun notify(block: (PlaybackListener) -> Unit) {
        if (dead || listeners.isEmpty()) return
        val copy = listeners.toList()
        EventQueue.invokeLater {
            for (listener in copy) {
                if (!dead && listener in listeners) block(listener)
            }
        }
    }

    private fun openPlayer(): Pair<MediaPlayerFactory, EmbeddedMediaPlayer> {
        val created = DesktopPlayback.acquire(highQualityAudio)
        try {
            val player = created.mediaPlayers().newEmbeddedMediaPlayer()
            try {
                installCallbacks(created, player)
                return created to player
            } catch (failure: Throwable) {
                runCatching { player.release() }
                throw failure
            }
        } catch (failure: Throwable) {
            DesktopPlayback.drop(created)
            throw failure
        }
    }

    private fun installCallbacks(created: MediaPlayerFactory, player: EmbeddedMediaPlayer) {
        val formatCallback = object : BufferFormatCallback {
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                if (sourceWidth > 0 && sourceHeight > 0) decodedAspectRatio = sourceWidth.toFloat() / sourceHeight
                val (width, height) = pump.sizeFor(sourceWidth, sourceHeight)
                return RV32BufferFormat(width, height)
            }

            override fun allocatedBuffers(buffers: Array<out ByteBuffer>) = Unit
        }
        val render = object : RenderCallback {
            override fun display(mediaPlayer: MediaPlayer, nativeBuffers: Array<out ByteBuffer>, bufferFormat: BufferFormat) {
                val source = nativeBuffers.firstOrNull() ?: return
                val width = bufferFormat.width
                val height = bufferFormat.height
                if (width <= 0 || height <= 0) return
                val pitch = bufferFormat.pitches.firstOrNull() ?: return
                if (!pump.publish(source, width, height, pitch)) return
                val seek = pendingSeek.get()
                if (seek != null && seek.stage != SeekStage.Failed) {
                    val time = seek.landing.renderedTime(pump.frameGeneration)
                    if (time != null && pendingSeek.compareAndSet(seek, null)) clock.acceptTime(time)
                }
                if ((preview || live) && !firstFrameDelivered.get() && firstFrameDelivered.compareAndSet(false, true)) {
                    notify { it.onFirstFrame() }
                }
            }
        }
        val surface = created.videoSurfaces().newVideoSurface(formatCallback, render, true)
        bufferFormatCallback = formatCallback
        renderCallback = render
        videoSurface = surface
        player.videoSurface().set(surface)
        val events = object : MediaPlayerEventAdapter() {
            override fun error(mediaPlayer: MediaPlayer) {
                videoWatch = null
                finished = false
                if (usingReplayCache) bypassReplayCacheFor = loadedTag
                clock.acceptPlaying(false)
                val attempt = pendingSeek.get()
                if (attempt != null && attempt.stage in listOf(SeekStage.Initial, SeekStage.Retried) &&
                    (if (audioOnly) audioUrl else videoUrl)?.startsWith("file:") == true
                ) {
                    runCatching { playbackWorker.execute { recoverSeek(attempt, endedEarly = true) } }
                    return
                }
                attempt?.let {
                    pendingSeek.compareAndSet(attempt, attempt.copy(stage = SeekStage.Failed))
                    clock.acceptSeek(attempt.target)
                }
                notify { it.onError() }
            }

            override fun finished(mediaPlayer: MediaPlayer) {
                val attempt = pendingSeek.get()
                if (attempt != null) {
                    val time = mediaPlayer.status().time()
                    if (attempt.stage != SeekStage.Failed && isCrediblePlaybackEnd(time, clock.durationMs) &&
                        isSeekSettled(time, attempt.target) && pendingSeek.compareAndSet(attempt, null)
                    ) {
                        clock.acceptTime(time)
                    } else {
                        runCatching { playbackWorker.execute { recoverSeek(attempt, endedEarly = true) } }
                        return
                    }
                }
                clock.acceptPlaying(false)
                videoWatch = null
                if (!live && videoUrl?.startsWith("http") == true && !isCrediblePlaybackEnd(clock.positionMs, clock.durationMs)) {
                    notify { it.onError() }
                    return
                }
                finished = true
                notify { it.onEnded(true) }
            }

            override fun playing(mediaPlayer: MediaPlayer) {
                finished = false
                clock.acceptBuffering(false)
                clock.acceptPlaying(true)
                acceptTime(mediaPlayer.status().time())
                clock.acceptLength(mediaPlayer.status().length())
                requestVolumeUpdate()
                paused = false
                notify {
                    it.onEnded(false)
                    it.onIsPlayingChanged(true)
                }
            }

            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                val wasBuffering = clock.buffering
                clock.acceptBuffering(newCache < 100f)
                if (wasBuffering && !clock.buffering) requestVolumeUpdate()
            }

            override fun elementaryStreamSelected(mediaPlayer: MediaPlayer, type: TrackType, id: Int) {
                if (type == TrackType.AUDIO && id >= 0) requestVolumeUpdate()
            }

            override fun audioDeviceChanged(mediaPlayer: MediaPlayer, device: String) {
                requestVolumeUpdate()
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                paused = true
                clock.acceptPlaying(false)
                notify { it.onIsPlayingChanged(false) }
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                clock.acceptPlaying(false)
                notify { it.onIsPlayingChanged(false) }
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                acceptTime(newTime)
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                clock.acceptLength(newLength)
            }

            override fun forward(mediaPlayer: MediaPlayer) {
                notify { it.onPositionJump() }
            }

            override fun backward(mediaPlayer: MediaPlayer) {
                notify { it.onPositionJump() }
            }
        }
        eventAdapter = events
        player.events().addMediaPlayerEventListener(events)
    }

    private fun acceptTime(newTime: Long) {
        val attempt = pendingSeek.get()
        if (attempt != null) {
            if (attempt.stage == SeekStage.Failed ||
                !attempt.landing.confirms(newTime, attempt.target, pump.frameGeneration, clock.playing)
            ) return
            if (!pendingSeek.compareAndSet(attempt, null)) return
        }
        clock.acceptTime(newTime)
    }

    private fun newSeekLanding(target: Long): SeekLanding {
        val duration = clock.durationMs
        return SeekLanding(!audioOnly && pump.frameGeneration > 0 && (duration <= 0 || !isCrediblePlaybackEnd(target, duration)))
    }

    private fun rebuildAt(positionMs: Long, stage: SeekStage) {
        if (audioOnly) {
            start(audioUrl.orEmpty(), null, positionMs, stage, clock.durationMs)
        } else {
            start(videoUrl.orEmpty(), audioUrl, positionMs, stage, clock.durationMs)
        }
    }

    private fun suspendAudioObservation() {
        audioRecovery.clearWindow()
        audioWatchResumeAt = TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) + 1_500
    }

    private fun checkPlaybackHealth() = synchronized(gate) {
        val player = media ?: return@synchronized
        val now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())
        val position = clock.positionMs
        val duration = clock.durationMs
        if (dead || live || audioOnly || finished) return@synchronized
        val watch = videoWatch ?: return@synchronized
        val nearEnd = duration > 0 && isCrediblePlaybackEnd(position, duration)
        val stall = watch.observe(now, position, pump.frameGeneration, paused, isSeekPending, clock.playing && !clock.buffering && !nearEnd)
        if (stall != null && watch === videoWatch && !paused && !isSeekPending) {
            metrics.stall = PlaybackStall.Video
            videoWatch = null
            if (stall == VideoStall.StalledResume || stall == VideoStall.NoFrames && hardwareDecoding && !softwareRecovery) {
                if (stall == VideoStall.NoFrames) softwareRecovery = true
                metrics.recovery = if (stall == VideoStall.NoFrames) PlaybackRecovery.SoftwareDecoder else PlaybackRecovery.Reopen
                runCatching { rebuildAt(position, SeekStage.Rebuilt) }
                    .onSuccess { return@synchronized }
            }
            if (usingReplayCache) bypassReplayCacheFor = loadedTag
            clock.acceptPlaying(false)
            runCatching { player.controls().setPause(true) }
            notify { it.onError() }
            return@synchronized
        }
        if (monitoredAudioSources == null || !clock.playing || isBuffering || isSeekPending ||
            now < audioWatchResumeAt || clock.speed !in .75f..1.5f || volumeLevel <= 0f ||
            duration > 0 && duration - position < 6_000
        ) {
            audioRecovery.clearWindow()
            return@synchronized
        }

        val audio = player.audio()
        audio.track().takeIf { it >= 0 }?.let { lastAudioTrack = it }
        val stats = player.media().info().statistics()
        val reading = AudioReading(now, position, pump.frameGeneration, stats.decodedAudio(), stats.audioBuffersPlayed(), stats.audioBuffersLost())
        when (audioRecovery.observe(reading, canReselect = lastAudioTrack != null)) {
            AudioRepair.ReselectTrack -> {
                metrics.recovery = PlaybackRecovery.AudioTrack
                suspendAudioObservation()
                lastAudioTrack?.let { track ->
                    audio.setTrack(-1)
                    audio.setTrack(track)
                }
            }
            AudioRepair.RebuildInput -> runCatching {
                metrics.recovery = PlaybackRecovery.Reopen
                rebuildAt(position, SeekStage.Rebuilt)
            }.onFailure { notify { it.onError() } }
            null -> Unit
        }
    }

}

internal fun localMediaUri(path: String): String = Path.of(path).toUri().toASCIIString()

@Composable
actual fun rememberPlayerEngine(configure: PlayerEngine.() -> Unit): PlayerEngine =
    androidx.compose.runtime.remember { PlayerEngine().apply(configure) }

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
actual fun rememberPlaybackRedraw(): OpeningRedraw? {
    if (!isMac) return null
    val window = LocalAwtWindow.current as? ComposeWindow ?: return null
    return remember(window) {
        OpeningRedraw {
            if (window.isShowing && window.extendedState and Frame.ICONIFIED == 0) window.renderImmediately()
        }
    }
}

@Composable
actual fun VideoSurface(engine: PlayerEngine, modifier: Modifier, scale: PlayerScale) {
    val redraw = rememberPlaybackRedraw()
    if (redraw != null) LaunchedEffect(engine, redraw) { engine.redrawLateOpening(redraw) }
    Box(
        modifier
            .clipToBounds()
            .background(Color.Black)
            .then(VideoFrameElement(engine, scale)),
    )
}

private class VideoFrameElement(
    private val engine: PlayerEngine,
    private val scale: PlayerScale,
) : ModifierNodeElement<VideoFrameNode>() {
    override fun create() = VideoFrameNode(engine, scale)

    override fun update(node: VideoFrameNode) {
        node.rebind(engine)
        node.scale = scale
        node.invalidateDraw()
    }

    override fun equals(other: Any?): Boolean =
        other is VideoFrameElement && other.engine === engine && other.scale == scale

    override fun hashCode(): Int = 31 * engine.hashCode() + scale.hashCode()
}

private class VideoFrameNode(
    var engine: PlayerEngine,
    var scale: PlayerScale,
) : Modifier.Node(), DrawModifierNode {
    private var updates: Job? = null
    private val sampling = FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE)

    override fun onAttach() = observeFrames()

    private fun observeFrames() {
        updates?.cancel()
        val source = engine
        updates = coroutineScope.launch {
            source.frames.collect { if (isAttached && engine === source) invalidateDraw() }
        }
    }

    override fun onDetach() {
        updates?.cancel()
        updates = null
    }

    fun rebind(next: PlayerEngine) {
        if (engine === next) return
        engine = next
        if (isAttached) observeFrames()
    }

    override fun ContentDrawScope.draw() = engine.withFrame { image ->
        val srcW = image.width.toFloat()
        val srcH = image.height.toFloat()
        if (srcW < 1f || srcH < 1f) return@withFrame
        val horizontal = size.width / srcW
        val vertical = size.height / srcH
        val factor = if (scale == PlayerScale.Crop) maxOf(horizontal, vertical) else minOf(horizontal, vertical)
        val dw = if (scale == PlayerScale.Stretch) size.width else srcW * factor
        val dh = if (scale == PlayerScale.Stretch) size.height else srcH * factor
        val left = (size.width - dw) / 2f
        val top = (size.height - dh) / 2f
        drawIntoCanvas { canvas ->
            canvas.skiaCanvas.drawImageRect(
                image,
                Rect.makeXYWH(0f, 0f, srcW, srcH),
                Rect.makeXYWH(left, top, dw, dh),
                sampling,
                null,
                true,
            )
        }
        engine.frameDrawn()
    }
}

private const val SPLIT_TRACK_LOOKAHEAD_US = 110_000L

private fun splitTrackLookaheadUs(rate: Float): Long =
    ((rate - 1f).coerceAtLeast(0f) * (rate / 2f).coerceAtLeast(1f) * SPLIT_TRACK_LOOKAHEAD_US).toLong()

internal fun vlcVolumePercent(level: Float, mac: Boolean): Int {
    val volume = level.coerceIn(0f, 1f)
    return if (mac && volume < .5f) (50 * cbrt(volume * 2)).roundToInt() else (volume * 100).roundToInt()
}

private val isMac = System.getProperty("os.name").orEmpty().contains("mac", ignoreCase = true)
