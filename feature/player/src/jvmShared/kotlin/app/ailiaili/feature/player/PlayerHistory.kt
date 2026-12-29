package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import app.ailiaili.core.designsystem.stageIcon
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
        stageIcon("chevron-left"),
        "上一个视频",
        DesktopShortcut.PreviousVideo,
        onClick = { history.move(-1) },
        topControl = overVideo,
        enabled = history.canGoBack,
        overVideo = overVideo,
    )
    PlayerShortcutButton(
        stageIcon("chevron-right"),
        "下一个视频",
        DesktopShortcut.NextVideo,
        onClick = { history.move(1) },
        topControl = overVideo,
        enabled = history.canGoForward,
        overVideo = overVideo,
    )
}
