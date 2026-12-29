package app.ailiaili.core.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.PlayerScale
import kotlinx.coroutines.delay

interface PlaybackListener {
    fun onError() {}
    fun onEnded(ended: Boolean) {}
    fun onIsPlayingChanged(isPlaying: Boolean) {}
    fun onFirstFrame() {}
    fun onPositionJump() {}
}

/**
 * 播放器。Android 用 Media3，桌面用系统里的 VLC。界面只看见这一层。
 */
expect class PlayerEngine(preview: Boolean = false) {
    val currentPosition: Long
    val duration: Long
    val videoAspectRatio: Float?
    val bufferedPositionMs: Long?
    val isPlaying: Boolean
    val isBuffering: Boolean
    val isSeekPending: Boolean
    val playbackSpeed: Float
    var volume: Float

    /** 网络预读缓冲（毫秒）。桌面端映射到 VLC :network-caching；Android 端暂存。 */
    var networkCachingMs: Int

    /**
     * 当前加载媒体的标识（主媒体 URL）。同一条流上切音质/听视频不改变它；
     * 换片、故障切换、直播、本地文件都会变。上层用它核对"引擎在播的还是不是
     * 我记录的那条媒体"，避免换片瞬间把旧片进度写到新片名下。未加载时为空串。
     */
    val diagnostics: PlaybackDiagnostics
    val waitingToPlay: Boolean
    val mediaTag: String

    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setPlaybackSpeed(speed: Float)
    fun addListener(listener: PlaybackListener)
    fun removeListener(listener: PlaybackListener)
    suspend fun prefetch(info: PlayInfo, refresh: OpeningRefresh? = null)
    fun prepare()
    fun prepareVod()
    fun configureCompatibility(hardwareDecoding: Boolean, highQualityAudio: Boolean)
    fun freeze()

    /**
     * 媒体元数据（标题/作者）：Android 供媒体通知与锁屏显示；桌面 Windows
     * 起播时登记全局媒体键。起播前调用。
     */
    fun setMediaInfo(title: String, artist: String)

    /**
     * 登记全局媒体键的上一曲/下一曲回调（1=下一条 2=上一条）。
     * 桌面 Windows 生效；Android 由 MediaSession 处理、其他桌面平台空实现。
     * 传 null 注销（离开播放页时调用）。
     */
    fun setMediaKeyNav(nav: ((Int) -> Unit)?)

    suspend fun play(info: PlayInfo, positionMs: Long = 0, audioOnly: Boolean = false, refresh: OpeningRefresh? = null)
    fun playAudioOnly(positionMs: Long): Boolean
    fun restoreVideo(positionMs: Long)
    suspend fun failOver(positionMs: Long): Boolean
    suspend fun playLive(url: String)
    suspend fun playFiles(videoPath: String, audioPath: String?, positionMs: Long = 0L)
    fun release()
    internal fun dispose()

    /**
     * 截取当前视频画面并保存到系统图片目录。
     * 返回给用户看的结果文案；失败返回 null。
     * 桌面从帧泵取现成帧；Android 用 PixelCopy 抓 PlayerView。
     */
    suspend fun snapshot(displayName: String): String?
}

internal class PlayerLifetime(private val engine: PlayerEngine) : RememberObserver {
    override fun onRemembered() = Unit
    override fun onForgotten() = engine.dispose()
    override fun onAbandoned() = engine.dispose()
}

@Composable
fun ReleasePlayerOnDispose(engine: PlayerEngine) {
    remember(engine) { PlayerLifetime(engine) }
}

@Composable
expect fun rememberPlayerEngine(configure: PlayerEngine.() -> Unit): PlayerEngine

class OpeningRedraw internal constructor(private val render: () -> Unit) {
    suspend fun ifDelayed(pending: () -> Boolean) {
        if (!pending()) return
        delay(16)
        if (pending()) render()
    }
}

@Composable
expect fun rememberPlaybackRedraw(): OpeningRedraw?

@Composable
expect fun VideoSurface(engine: PlayerEngine, modifier: Modifier = Modifier, scale: PlayerScale = PlayerScale.Fit)

typealias OpeningRefresh = suspend () -> Map<String, String>
