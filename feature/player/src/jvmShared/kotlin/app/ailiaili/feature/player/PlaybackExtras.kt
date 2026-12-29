package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.SponsorSegment
import app.ailiaili.core.model.SubtitleCue
import app.ailiaili.core.model.SubtitleTrack
import app.ailiaili.core.model.VideoShot
import app.ailiaili.core.model.ViewChapter
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal class PlaybackExtras {
    var tracks by mutableStateOf(emptyList<SubtitleTrack>())
    var cues by mutableStateOf(emptyList<SubtitleCue>())
    var chapters by mutableStateOf(emptyList<ViewChapter>())
    var shot by mutableStateOf<VideoShot?>(null)
    var retry by mutableIntStateOf(0)

    fun track(preferred: String): SubtitleTrack? =
        tracks.firstOrNull { it.lan == preferred }
            ?: tracks.firstOrNull { it.lan.startsWith("zh") }
            ?: tracks.firstOrNull()
}

@Composable
internal fun rememberPlaybackExtras(
    repo: BiliRepository,
    bvid: String?,
    cid: Long,
    language: String,
    loadTimeline: Boolean,
    onFailure: (String) -> Unit,
): PlaybackExtras {
    val extras = remember(repo, bvid, cid) { PlaybackExtras() }
    LaunchedEffect(extras) {
        if (bvid.isNullOrBlank() || cid <= 0) return@LaunchedEffect
        repo.subtitles(bvid, cid).onSuccess { extras.tracks = it }
    }
    LaunchedEffect(extras, loadTimeline) {
        if (!loadTimeline || bvid.isNullOrBlank() || cid <= 0) return@LaunchedEffect
        launch { repo.chapters(bvid, cid).onSuccess { extras.chapters = it } }
        launch { repo.videoShot(bvid, cid).onSuccess { extras.shot = it } }
    }
    val track = extras.track(language)
    LaunchedEffect(extras, track, extras.retry) {
        extras.cues = emptyList()
        if (track == null) return@LaunchedEffect
        val result = repo.subtitleCues(track.url)
        ensureActive()
        result.onSuccess { extras.cues = it }.onFailure {
            if (extras.retry > 0) onFailure(it.message ?: "字幕加载失败")
        }
    }
    return extras
}

@Composable
internal fun rememberSponsorSegments(repo: BiliRepository, bvid: String?, enabled: Boolean): List<SponsorSegment> {
    var segments by remember(repo, bvid) { mutableStateOf<List<SponsorSegment>?>(null) }
    LaunchedEffect(repo, bvid, enabled) {
        if (!enabled || bvid.isNullOrBlank() || segments != null) return@LaunchedEffect
        repo.sponsor(bvid).onSuccess { segments = it }
    }
    return segments.orEmpty()
}
