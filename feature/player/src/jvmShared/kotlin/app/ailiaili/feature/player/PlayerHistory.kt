package app.ailiaili.feature.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.VideoDetail

data class PlayerHistoryControls(
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val move: (Int) -> Boolean,
)

data class PlayedVideo(
    val video: VideoDetail,
    val episodeId: Long,
    val queueIndex: Int,
)

internal data class PendingPlaybackVisit(
    val tag: String, val video: PlayedVideo? = null, val local: app.ailiaili.core.model.CacheEntry? = null,
)

@Composable
fun PlayerHistoryButtons(history: PlayerHistoryControls, overVideo: Boolean = false) {
    PlayerShortcutButton(
        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
        "上一个视频",
        DesktopShortcut.PreviousVideo,
        onClick = { history.move(-1) },
        topControl = overVideo,
        enabled = history.canGoBack,
        overVideo = overVideo,
    )
    PlayerShortcutButton(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        "下一个视频",
        DesktopShortcut.NextVideo,
        onClick = { history.move(1) },
        topControl = overVideo,
        enabled = history.canGoForward,
        overVideo = overVideo,
    )
}
