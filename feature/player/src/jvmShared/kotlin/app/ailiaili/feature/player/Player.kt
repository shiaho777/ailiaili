package app.ailiaili.feature.player

import app.ailiaili.core.model.QUEUE_COUNTDOWN_SECONDS
import androidx.compose.foundation.lazy.rememberLazyListState
import app.ailiaili.core.designsystem.CommentComposer
import app.ailiaili.core.designsystem.rememberCommentComposerFocus
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import app.ailiaili.core.model.Quality
import app.ailiaili.core.designsystem.AliStageMenuOption
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.AliTabContent
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import app.ailiaili.core.model.formatClock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.filled.Visibility
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import app.ailiaili.core.designsystem.AliColors
import androidx.compose.material3.FilledTonalButton
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePanel
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.BiliFilterChip
import app.ailiaili.core.designsystem.DanmakuAppearanceControls
import app.ailiaili.core.designsystem.aliMaterial
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.CachedPlayback
import app.ailiaili.core.data.readCachedPlayback
import androidx.compose.runtime.produceState
import app.ailiaili.core.data.HistorySync
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.TimeNoteEditor
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.BookmarkAdd
import app.ailiaili.core.data.canControlBrightness
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.data.openUrl
import app.ailiaili.core.designsystem.rememberExternalLinkOpener
import app.ailiaili.core.data.setFullscreen
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliLoadingState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.CircularProgressIndicator
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.aliSpring
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledIconButton
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.automirrored.filled.Send
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.MetaRow
import app.ailiaili.core.designsystem.MetaSpec
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.rememberCommentDeletion
import app.ailiaili.core.designsystem.desktopShortcut
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.shortcutLabel
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.network.CdnPicker
import app.ailiaili.core.player.BufferMediaKind
import app.ailiaili.core.player.BufferPolicy
import app.ailiaili.core.data.setWindowBrightness
import app.ailiaili.core.data.shareText
import app.ailiaili.core.data.windowBrightness
import app.ailiaili.core.designsystem.BiliContentTabs
import app.ailiaili.core.designsystem.BiliSectionTitle
import app.ailiaili.core.designsystem.LocalWindowForm
import app.ailiaili.core.designsystem.LocalWindowSize
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.toggleReaction
import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.SponsorCategories
import app.ailiaili.core.model.SponsorSegment
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoPage
import app.ailiaili.core.model.VideoShot
import app.ailiaili.core.model.videoMomentUrl
import app.ailiaili.core.model.ViewChapter
import app.ailiaili.core.model.epochMs
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.qnLabel
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.network.LiveDanmaku
import app.ailiaili.core.model.LiveRoomInfo
import app.ailiaili.core.player.PlaybackListener
import app.ailiaili.core.player.playbackResumePosition
import app.ailiaili.core.player.PlayerEngine
import app.ailiaili.core.player.playbackSeekTarget
import app.ailiaili.core.model.PlayerScale
import androidx.compose.material.icons.filled.Lock
import app.ailiaili.core.player.VideoSurface
import coil3.compose.AsyncImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private data class SeekNotice(val message: String, val action: String, val position: Long)

private data class SeekRequest(val mediaTag: String, val positionMs: Long, val started: TimeSource.Monotonic.ValueTimeMark)

private data class PlaybackRefetch(val bvid: String, val cid: Long, val positionMs: Long, val forceDash: Boolean = false)

@Composable
internal fun PlayerChromeAutoHide(
    active: Boolean,
    desktop: Boolean,
    idleMs: () -> Long,
    onHide: () -> Unit,
) {
    val idle by rememberUpdatedState(idleMs)
    val hide by rememberUpdatedState(onHide)
    LaunchedEffect(active, desktop) {
        if (!active) return@LaunchedEffect
        val timeout = if (desktop) 1200L else 3500L
        var wait = timeout
        do {
            delay(wait)
            wait = timeout - idle()
        } while (wait > 0)
        hide()
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerRoute(
    bvid: String?,
    liveRoom: Long?,
    liveTitle: String,
    localPlaylist: List<CacheEntry> = emptyList(),
    onBack: () -> Unit,
    onSpace: (Long) -> Unit,
    seedCid: Long = 0,
    seedAid: Long = 0,
    seedTitle: String = "",
    seedCover: String = "",
    seedAuthor: String = "",
    seedOwnerMid: Long = 0,
    seedDurationSec: Int = 0,
    seedViewCount: Long = 0,
    seedLikeCount: Long = 0,
    seedDanmakuCount: Long = 0,
    seedCoinCount: Long = 0,
    seedFavoriteCount: Long = 0,
    seedOwnerFace: String = "",
    seedPubdate: Long = 0,
    /** 番剧集 id：>0 时取流优先走 PGC 链路，失败回退 UGC。 */
    seedEpId: Long = 0,
    /** 列表「播放全部」带入的顺序连播队列。 */
    queue: List<app.ailiaili.core.model.QueueItem> = emptyList(),
    queueIndex: Int = 0,
    stopAfterQueue: Boolean = false,
    startAtMs: Long? = null,
    startPage: Int? = null,
    onOpenVideo: (VideoItem) -> Unit = {},
    onTag: (String) -> Unit = {},
    onOpenCommentDetail: (aid: Long, comment: Comment) -> Unit = { _, _ -> },
    onOpenDownloads: () -> Unit = {},
    onOpenOriginal: ((CacheEntry, Long) -> Unit)? = null,
    onLocalStarted: (CacheEntry) -> Unit = {},
    playbackHistory: PlayerHistoryControls? = null,
    onPlaybackStarted: (PlayedVideo?) -> Unit = {},
) {
    val playQueue = remember {
        if (localPlaylist.isEmpty()) queue else localPlaylist.map {
            app.ailiaili.core.model.QueueItem(it.bvid, it.cid, it.title, it.cover, durationSec = (it.durationMs / 1000).toInt())
        }
    }
    var curQueueIndex by remember { mutableIntStateOf(queueIndex.coerceIn(0, (playQueue.size - 1).coerceAtLeast(0))) }
    val local = localPlaylist.getOrNull(curQueueIndex)
    val recordLocal by rememberUpdatedState(onLocalStarted)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val engine = remember {
        val settings = AppGraph.repo.settings.value
        PlayerEngine().apply {
            configureCompatibility(settings.desktopHardwareDecoding, settings.desktopHighQualityAudio)
        }
    }
    fun leavePlayer() {
        engine.freeze()
        onBack()
    }
    var detail by remember { mutableStateOf<VideoDetail?>(null) }
    val openVideoPage = rememberExternalLinkOpener("分享视频", detail?.bvid)
    val openCommentLink = rememberExternalLinkOpener("视频评论", detail?.bvid)
    var page by remember { mutableStateOf<VideoPage?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<PlayInfo?>(null) }
    var pendingPlaybackVisit by remember { mutableStateOf<PendingPlaybackVisit?>(null) }
    val downloadFeedback = remember(bvid) { SnackbarHostState() }
    val recordPlayback by rememberUpdatedState(onPlaybackStarted)
    fun recordStartedPlayback() {
        val visit = pendingPlaybackVisit ?: return
        if (!engine.isPlaying || visit.tag != engine.mediaTag) return
        pendingPlaybackVisit = null
        if (visit.local != null) recordLocal(visit.local) else recordPlayback(visit.video)
    }
    // 引擎实际起播的媒体身份。进度只写给这套身份，且要 engine.mediaTag 仍一致：
    // 换片瞬间 detail/page 已切新片而引擎还在播旧片，不能拿 detail 当进度归属。
    var startedBvid by remember { mutableStateOf<String?>(null) }
    var startedCid by remember { mutableLongStateOf(0L) }
    var startedTag by remember { mutableStateOf("") }
    var startedResume by remember { mutableStateOf<ResumePlayback?>(null) }
    var livePlayInfo by remember { mutableStateOf<LivePlayInfo?>(null) }
    var liveRoomInfo by remember { mutableStateOf<LiveRoomInfo?>(null) }
    var liveChat by remember { mutableStateOf<List<LiveDanmaku>>(emptyList()) }
    var listening by remember { mutableStateOf(false) }
    var listenSwitching by remember { mutableStateOf(false) }
    var listenBuffering by remember { mutableStateOf(false) }
    var listenClock by remember { mutableStateOf("00:00") }
    var avatarPreview by remember { mutableStateOf<String?>(null) }
    var commentImagePreview by remember { mutableStateOf<Triple<List<String>, Int, String>?>(null) }
    var danmaku by remember { mutableStateOf<List<Danmaku>>(emptyList()) }
    var related by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var relatedRetry by remember { mutableIntStateOf(0) }
    var relatedLoading by remember { mutableStateOf(false) }
    var relatedError by remember { mutableStateOf(false) }
    var tags by remember(detail?.bvid) { mutableStateOf<List<String>>(emptyList()) }
    var onlineText by remember(detail?.bvid, detail?.cid) { mutableStateOf<String?>(null) }
    var panel by remember { mutableStateOf("intro") }
    var descOpen by remember(detail?.bvid) { mutableStateOf(false) }
    var descReady by remember(detail?.bvid) { mutableStateOf(false) }
    var descFailed by remember(detail?.bvid) { mutableStateOf(false) }
    var descRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(detail?.bvid, descRetry) {
        val id = detail?.bvid ?: return@LaunchedEffect
        descFailed = false
        descReady = !detail?.desc.isNullOrBlank()
        AppGraph.repo.description(id).onSuccess { text ->
            if (text.isNotBlank() && detail?.bvid == id) detail = detail?.copy(desc = text)
        }.onFailure { descFailed = detail?.desc.isNullOrBlank() }
        descReady = true
    }
    LaunchedEffect(detail?.bvid) {
        val id = detail?.bvid ?: return@LaunchedEffect
        AppGraph.repo.tags(id).onSuccess { tags = it }
    }
    LaunchedEffect(detail?.bvid, detail?.cid) {
        val source = detail ?: return@LaunchedEffect
        if (source.cid > 0) AppGraph.repo.online(source.bvid, source.cid).onSuccess { onlineText = it }
    }
    var chrome by remember { mutableStateOf(true) }
    var topControlFocused by remember { mutableStateOf(false) }
    var bottomControlFocused by remember { mutableStateOf(false) }
    val keyboardMode = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    var pointerAtTop by remember { mutableStateOf(false) }
    val pointerClock = remember { TimeSource.Monotonic.markNow() }
    var lastPointerMotion by remember { mutableLongStateOf(0L) }
    var touchingStage by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    val endedState = remember { mutableStateOf(false) }
    var ended by endedState
    val settings by AppGraph.repo.settings.collectAsState()
    val keyboardSeekMs = (settings.seekStepSeconds.takeIf { it > 0 } ?: 5) * 1000L
    val gestureSeekSeconds = settings.seekStepSeconds.takeIf { it > 0 } ?: 10
    val clipboard = LocalClipboardManager.current
    val volumePercent = playerVolumePercent(settings.playerVolume)
    val volumeInteraction = remember { MutableInteractionSource() }
    val volumeDragging by volumeInteraction.collectIsDraggedAsState()
    val volumeWheel = remember { PlayerVolumeWheel() }
    var volumeFeedbackTick by remember { mutableIntStateOf(0) }
    fun setVolume(percent: Int, showFeedback: Boolean = false) {
        val clamped = percent.coerceIn(0, 100)
        AppGraph.repo.setPlayerVolume(clamped)
        val gain = clamped / 100f
        if (engine.volume != gain) engine.volume = gain
        if (showFeedback) volumeFeedbackTick++
    }
    fun stepVolume(notches: Int) {
        val current = playerVolumePercent(AppGraph.repo.settings.value.playerVolume)
        setVolume(current + notches.coerceIn(-20, 20) * PlayerVolumeStep, showFeedback = true)
    }
    fun toggleMute(showFeedback: Boolean = true) {
        val volume = AppGraph.repo.settings.value
        val next = if (playerVolumePercent(volume.playerVolume) > 0) 0 else {
            playerVolumePercent(volume.lastAudiblePlayerVolume).takeIf { it > 0 } ?: 80
        }
        setVolume(next, showFeedback = showFeedback)
    }
    LaunchedEffect(engine, volumePercent) {
        val gain = playerVolumePercent(AppGraph.repo.settings.value.playerVolume) / 100f
        if (engine.volume != gain) engine.volume = gain
    }
    LaunchedEffect(volumeFeedbackTick) {
        if (volumeFeedbackTick != 0) {
            delay(1_100)
            volumeFeedbackTick = 0
        }
    }
    DisposableEffect(Unit) { onDispose { AppGraph.settings.flushPlayerVolume() } }
    var volumeMenuOpen by remember { mutableStateOf(false) }
    var seekNotice by remember { mutableStateOf<SeekNotice?>(null) }
    fun showResume(position: Long) {
        seekNotice = SeekNotice("已续播至 ${formatClock(position)}", "从头播放", 0L)
    }
    val skippedState = remember { mutableStateOf(setOf<Double>()) }
    var skippedStarts by skippedState
    var baseSpeed by remember { mutableFloatStateOf(settings.playbackSpeed.coerceIn(0.25f, 4f)) }
    var rawSegments by remember { mutableStateOf<List<SponsorSegment>>(emptyList()) }
    var chapters by remember { mutableStateOf<List<ViewChapter>>(emptyList()) }
    var chaptersOpen by remember { mutableStateOf(false) }
    var shot by remember { mutableStateOf<VideoShot?>(null) }
    var feedback by remember(startedTag) { mutableStateOf<PlaybackCue?>(null) }
    var feedbackTick by remember { mutableIntStateOf(0) }
    fun showFeedback(cue: PlaybackCue) {
        feedback = cue
        feedbackTick++
    }
    var subtitleTracks by remember { mutableStateOf<List<app.ailiaili.core.model.SubtitleTrack>>(emptyList()) }
    var subtitleCues by remember { mutableStateOf<List<app.ailiaili.core.model.SubtitleCue>>(emptyList()) }
    var subtitleLan by remember { mutableStateOf("") }
    var subtitleOpen by remember { mutableStateOf(false) }
    var transcriptOpen by remember { mutableStateOf(false) }
    val cachedPlayback by key(local?.videoPath) {
        produceState(CachedPlayback()) {
            if (local != null) value = withContext(ioDispatcher) { readCachedPlayback(local) }
        }
    }
    val subtitleChoices = if (local == null) subtitleTracks else cachedPlayback.subtitles.map { it.track }
    val selectedCachedSubtitle = cachedPlayback.subtitles.firstOrNull { it.track.lan == settings.subtitleLan }
        ?: cachedPlayback.subtitles.firstOrNull { it.track.lan.startsWith("zh") }
        ?: cachedPlayback.subtitles.firstOrNull()
    val laterSession by AppGraph.repo.session.collectAsState()
    val personal = remember(laterSession.accountKey) { AppGraph.library(laterSession.accountKey) }
    var editingNote by remember(personal) { mutableStateOf<TimeNote?>(null) }
    val laterAid = detail?.aid ?: 0L
    val ownerId = detail?.let { source -> source.ownerMid.takeIf { it > 0 } ?: seedOwnerMid.takeIf { source.bvid == bvid } } ?: 0L
    var followed by remember(ownerId, personal) { mutableStateOf(false) }
    var followBusy by remember(ownerId, personal) { mutableStateOf(false) }
    var fans by remember(ownerId) { mutableStateOf<Long?>(null) }
    var liked by remember(laterAid, personal) { mutableStateOf(false) }
    var coined by remember(laterAid, personal) { mutableStateOf(detail?.coined == true) }
    var supportOpen by remember(laterAid, personal) { mutableStateOf<SupportMode?>(null) }
    var supportBusy by remember(laterAid, personal) { mutableStateOf(false) }
    var favored by remember(laterAid, personal) { mutableStateOf(false) }
    val inLater = laterAid in app.ailiaili.core.designsystem.LocalWatchLaterAids.current
    var changingLater by remember(laterAid, laterSession.accountKey) { mutableStateOf(false) }
    LaunchedEffect(laterAid, laterSession.accountKey) {
        if (laterAid > 0 && laterSession.loggedIn) AppGraph.repo.inWatchLater(laterAid)
    }
    var favBusy by remember(laterAid, personal) { mutableStateOf(false) }
    var favOpen by remember(laterAid, personal) { mutableStateOf(false) }
    var supportError by remember(laterAid, personal) { mutableStateOf<String?>(null) }
    LaunchedEffect(ownerId) {
        if (ownerId > 0) AppGraph.repo.relationStat(ownerId).onSuccess { fans = it.second }
    }
    LaunchedEffect(ownerId, personal) {
        if (ownerId > 0 && laterSession.loggedIn && ownerId != laterSession.dedeUserId?.toLongOrNull()) {
            followBusy = true
            AppGraph.repo.relation(ownerId).onSuccess { followed = it }
            followBusy = false
        }
    }
    LaunchedEffect(laterAid, personal) {
        if (laterAid <= 0 || !laterSession.loggedIn) return@LaunchedEffect
        launch {
            supportBusy = true
            AppGraph.repo.hasLiked(laterAid).onSuccess { liked = it }
            supportBusy = false
        }
        launch {
            favBusy = true
            AppGraph.repo.videoFavFolders(laterAid).onSuccess { folders ->
                favored = folders.any { it.favored }
            }
            favBusy = false
        }
    }
    val commentAid = detail?.aid ?: 0L
    val discussion = key(commentAid, laterSession.accountKey) {
        val discussionScope = rememberCoroutineScope()
        remember {
            PlayerDiscussion(discussionScope,
                comments = { mode, cursor -> AppGraph.repo.comments(commentAid, cursor, mode) },
                replies = { root, number -> AppGraph.repo.replies(commentAid, root, number) },
            )
        }
    }
    val browser = remember(detail?.bvid) { RelatedBrowser() }
    val commentDeletion = rememberCommentDeletion(commentAid)
    val deletedCommentIds = commentDeletion?.deletedIds.orEmpty()
    val remainingCommentTotal = ((discussion.feed.total.takeIf { it > 0 }?.toLong() ?: detail?.replyCount ?: 0L)
        - discussion.feed.items.count { it.rpid in deletedCommentIds }).coerceAtLeast(0L)
    LaunchedEffect(discussion, deletedCommentIds) {
        if (discussion.threadId in deletedCommentIds) discussion.back()
        if (discussion.replyRoot in deletedCommentIds || discussion.target?.rpid in deletedCommentIds) discussion.select()
    }
    val playingState = remember { mutableStateOf(false) }
    var playing by playingState
    var buffering by remember { mutableStateOf(false) }
    // seek 落点确认期间 VLC 会短暂停住；这段时间不要误判成网络缓冲弹「正在缓冲」。
    var seekGraceUntil by remember { mutableLongStateOf(0L) }
    var singleStreamSeek by remember { mutableStateOf<SeekRequest?>(null) }
    fun seekTo(ms: Long) {
        seekNotice = null
        val target = if (isDesktopHost()) playbackSeekTarget(ms, engine.duration) else ms
        seekGraceUntil = epochMs() + 1_800
        if (isDesktopHost() && local == null && liveRoom == null && info?.audioUrl == null && engine.mediaTag.isNotBlank()) {
            singleStreamSeek = SeekRequest(engine.mediaTag, target, TimeSource.Monotonic.markNow())
        }
        engine.seekTo(target)
    }
    fun seekByKeyboard(deltaMs: Long) {
        if (liveRoom != null || engine.mediaTag.isBlank()) return
        val position = engine.currentPosition
        val target = playbackSeekTarget(position + deltaMs, engine.duration)
        if ((deltaMs < 0 && target < position) || (deltaMs > 0 && target > position)) seekTo(target)
    }
    var qualityOpen by remember { mutableStateOf(false) }
    var speedOpen by remember { mutableStateOf(false) }
    var audioOpen by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(settings.playbackSpeed.coerceIn(0.25f, 4f)) }
    var heldSeekKey by remember { mutableStateOf<Key?>(null) }
    var heldSeekDelta by remember { mutableLongStateOf(0L) }
    var holdSeekJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var holdBoost by remember { mutableStateOf(false) }
    fun cancelSeekHold() {
        holdSeekJob?.cancel()
        holdSeekJob = null
        heldSeekKey = null
        if (holdBoost) {
            holdBoost = false
            speed = baseSpeed
            hint = null
        }
    }
    fun applyHoldSpeed(): Float =
        AppGraph.repo.settings.value.holdPlaybackSpeed.factor.also { speed = it }
    fun changeHoldSpeed(direction: Int): String {
        AppGraph.repo.updateSettings { it.copy(holdPlaybackSpeed = it.holdPlaybackSpeed.step(direction)) }
        return holdSpeedHint(applyHoldSpeed())
    }
    fun beginSeekHold(key: Key, deltaMs: Long) {
        if (liveRoom != null || heldSeekKey != null || engine.mediaTag.isBlank()) return
        heldSeekKey = key
        heldSeekDelta = deltaMs
        holdSeekJob = scope.launch {
            delay(450)
            holdBoost = true
            hint = holdSpeedHint(applyHoldSpeed())
        }
    }
    var fullscreen by remember { mutableStateOf(false) }
    var miniPlayer by remember { mutableStateOf(false) }
    var controlsLocked by remember { mutableStateOf(false) }
    var scaleOpen by remember { mutableStateOf(false) }
    fun unlockControls() {
        controlsLocked = false
        chrome = true
    }
    LaunchedEffect(fullscreen) {
        if (!fullscreen && controlsLocked) unlockControls()
    }
    var theater by remember { mutableStateOf(false) }
    var stagePanel by remember { mutableStateOf<String?>(null) }
    var jumpOrigin by remember { mutableStateOf<JumpOrigin?>(null) }
    var seekReturn by remember { mutableStateOf<JumpOrigin?>(null) }
    var findingInPanel by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var playbackOptionsOpen by remember { mutableStateOf(false) }
    var playbackInfoOpen by remember { mutableStateOf(false) }
    var danmakuSettingsOpen by remember { mutableStateOf(false) }
    val commentFocus = rememberCommentComposerFocus()
    // 弹幕发送：输入条开合、草稿、类型/颜色、在途标记。
    var dmBarOpen by remember { mutableStateOf(false) }
    var clearScreen by remember { mutableStateOf(false) }
    fun toggleClearScreen() {
        clearScreen = !clearScreen
        if (clearScreen) {
            dmBarOpen = false
            danmakuSettingsOpen = false
        }
        toast = if (clearScreen) "清屏已开启 · 保留字幕" else "已退出清屏"
    }
    fun toggleDanmaku() {
        if (clearScreen) toggleClearScreen()
        else AppGraph.repo.updateSettings { it.copy(danmakuEnabled = !it.danmakuEnabled) }
    }
    var dmDraft by remember(bvid, page?.cid) { mutableStateOf("") }
    var dmMode by remember { mutableIntStateOf(1) }
    var dmColor by remember { mutableIntStateOf(0xFFFFFF) }
    var dmSending by remember { mutableStateOf(false) }
    // 本地发送成功的弹幕单独维护：分段轮询重建列表时并回去，不被网络数据冲掉。
    var localDanmaku by remember { mutableStateOf<List<Danmaku>>(emptyList()) }
    // 直播间发言：草稿、在途标记、本人昵称（回显用，懒取一次）。
    var liveMsgDraft by remember { mutableStateOf("") }
    var liveMsgSending by remember { mutableStateOf(false) }
    var myLiveName by remember { mutableStateOf("") }
    // 睡眠定时器：-1 关闭；0 播完当前；>0 分钟后暂停。页面级状态，离开播放页即失效。
    var sleepOpen by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableIntStateOf(-1) }
    var sleepDeadline by remember { mutableLongStateOf(0L) }
    var sleepRemainText by remember { mutableStateOf("") }
    LaunchedEffect(sleepMinutes, sleepDeadline, ended) {
        if (sleepMinutes < 0) return@LaunchedEffect
        while (true) {
            val now = epochMs()
            if (app.ailiaili.core.model.sleepTimerDue(sleepMinutes, true, sleepDeadline, now, ended, liveRoom != null)) {
                engine.pause()
                sleepMinutes = -1
                sleepDeadline = 0L
                sleepRemainText = ""
                toast = "定时时间到，已暂停播放"
                return@LaunchedEffect
            }
            sleepRemainText = if (sleepMinutes == 0) "播完当前" else app.ailiaili.core.model.sleepTimerClock(sleepDeadline - now)
            delay(1_000)
        }
    }
    var cacheOpen by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var liveRetries by remember { mutableIntStateOf(0) }
    var refetchRetries by remember { mutableIntStateOf(0) }
    var refetchRequest by remember { mutableStateOf<PlaybackRefetch?>(null) }
    // 当前媒体的番剧集号（PGC 取流用）；换片时随 start 更新。
    var currentEpId by remember { mutableLongStateOf(seedEpId) }
    // 顺序连播队列：列表页带入；curQueueIndex 指向正在播的条目。
    var queuePanelOpen by remember { mutableStateOf(false) }
    var nextPlayback by remember { mutableStateOf<NextPlayback?>(null) }
    var nextSeconds by remember { mutableIntStateOf(QUEUE_COUNTDOWN_SECONDS) }
    var advanceNow by remember { mutableStateOf(false) }
    var relatedQueue by remember { mutableStateOf<List<VideoItem>?>(null) }
    var relatedIndex by remember { mutableIntStateOf(-1) }
    var visitedVideos by remember { mutableStateOf(setOf<String>()) }
    val seasonQueue = remember(playQueue) { playQueue.isNotEmpty() && playQueue.all { it.epId > 0 } }
    // A-B 循环：-1 未设置；两点齐备后播放到 B 自动回 A。换片清除。
    var abA by remember { mutableLongStateOf(-1L) }
    var abB by remember { mutableLongStateOf(-1L) }
    var abOpen by remember { mutableStateOf(false) }
    val abAState = rememberUpdatedState(abA)
    val abBState = rememberUpdatedState(abB)
    val form = LocalWindowForm.current
    val desktop = isDesktopHost()
    val brightnessOk = canControlBrightness()
    val expandedStage = fullscreen || theater
    val splitPlayer = form.splitPlayer && !expandedStage
    fun toggleTheater() {
        dmBarOpen = false
        theater = !theater
        stagePanel = null
        queuePanelOpen = false
        chrome = true
    }
    var detailsReady by remember { mutableStateOf(false) }
    var gesturesReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(48)
        gesturesReady = true
        delay(132)
        detailsReady = true
    }
    val focus = remember { FocusRequester() }
    var composing by remember { mutableStateOf(false) }
    fun closeComposer() {
        dmBarOpen = false
        composing = false
        focus.requestFocus()
    }
    LaunchedEffect(miniPlayer, expandedStage, fullscreen) {
        if (!miniPlayer) runCatching { focus.requestFocus() }
    }
    val reportAid = rememberUpdatedState(detail?.aid ?: seedAid)
    val reportCid = rememberUpdatedState(page?.cid ?: detail?.cid ?: seedCid)
    val reportBvid = rememberUpdatedState(detail?.bvid ?: bvid)
    fun fireHistory(now: Boolean) {
        if (engine.isSeekPending) return
        val aid = reportAid.value
        val cid = reportCid.value
        val id = reportBvid.value
        if (cid != startedCid || id != startedBvid || engine.mediaTag != startedTag) return
        val sec = runCatching { engine.currentPosition / 1000 }.getOrDefault(0L)
        scope.launch(ioDispatcher) {
            if (now) HistorySync.reportNow(aid, cid, sec, id)
            else HistorySync.report(aid, cid, sec, id)
        }
    }
    fun rememberProgress(position: Long, finished: Boolean = false) {
        val id = startedBvid ?: return
        val cid = startedCid
        if (cid <= 0 || engine.isSeekPending || engine.mediaTag != startedTag) return
        val recent = startedResume?.let { playback ->
            val duration = playback.durationMs.takeIf { it > 0 } ?: engine.duration
            playback.copy(
                positionMs = if (finished) duration else position / 1_000 * 1_000,
                durationMs = duration,
            )
        }
        val savedPosition = if (finished && recent != null) maxOf(position, recent.durationMs) else position
        AppGraph.playbackMemory.write(id, cid, savedPosition, recent)
    }
    fun currentVideo(aid: Long, account: String?) =
        detail?.aid == aid && AppGraph.repo.session.value.accountKey == account

    fun toggleLike() {
        val source = detail ?: return
        val account = laterSession.accountKey
        if (!laterSession.loggedIn) {
            toast = "点赞需要先登录"
            return
        }
        if (supportBusy || supportOpen != null) return
        val next = !liked
        supportBusy = true
        scope.launch {
            val result = AppGraph.repo.like(source.bvid, next)
            supportBusy = false
            if (!currentVideo(source.aid, account)) return@launch
            result.onSuccess {
                liked = next
                detail = detail?.let { it.copy(likeCount = (it.likeCount + if (next) 1 else -1).coerceAtLeast(0)) }
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                toast = if (next) "已点赞" else "已取消点赞"
            }.onFailure { toast = it.message ?: "点赞失败" }
        }
    }

    fun openSupport(mode: SupportMode) {
        if (!laterSession.loggedIn) toast = "请先登录后再投币"
        else if (laterAid <= 0) toast = "暂无稿件信息"
        else if (!supportBusy && !favBusy) {
            supportError = null
            supportOpen = mode
        }
        else toast = "正在同步互动状态，请稍后再试"
    }

    fun submitSupport(plan: SupportPlan) {
        val source = detail ?: return
        val account = laterSession.accountKey
        if (supportBusy || supportOpen == null || !currentVideo(source.aid, account)) return
        supportBusy = true
        scope.launch {
            val results = mutableListOf<String>()
            var failed = false
            try {
                if (plan.like) {
                    val result = AppGraph.repo.like(source.bvid, true)
                    if (!currentVideo(source.aid, account)) return@launch
                    result.onSuccess {
                        if (!liked) detail = detail?.let { it.copy(likeCount = it.likeCount + 1) }
                        liked = true
                        results += "已点赞"
                    }.onFailure { failed = true; results += "点赞失败" }
                }
                if (plan.coins > 0) {
                    val result = AppGraph.repo.coin(source.aid, source.bvid, plan.coins)
                    if (!currentVideo(source.aid, account)) return@launch
                    result.onSuccess {
                        coined = true
                        detail = detail?.let { it.copy(coinCount = it.coinCount + plan.coins, coined = true) }
                        results += "已投 ${plan.coins} 枚"
                    }.onFailure { failed = true; results += it.message ?: "投币失败" }
                }
                plan.folder?.let { target ->
                    val result = AppGraph.repo.dealFavorite(source.aid, setOf(target.id), emptySet())
                    if (!currentVideo(source.aid, account)) return@launch
                    result.onSuccess {
                        if (!favored) detail = detail?.let { it.copy(favoriteCount = it.favoriteCount + 1) }
                        favored = true
                        results += "已收藏"
                    }.onFailure { failed = true; results += "收藏失败" }
                }
                if (failed) supportError = results.joinToString("，")
                else {
                    supportOpen = null
                    toast = results.joinToString("，")
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }
            } finally {
                supportBusy = false
            }
        }
    }

    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        delay(1600)
        if (toast == message) toast = null
    }

    DisposableEffect(engine) {
        val listener = object : PlaybackListener {
            private var recovering = false
            private var retryAfterRecovery = false

            override fun onError() {
                if (refetchRequest != null) return
                if (recovering) {
                    retryAfterRecovery = true
                    return
                }
                playing = false
                val pos = engine.currentPosition
                val tag = engine.mediaTag
                val id = detail?.bvid ?: bvid
                val cidNow = page?.cid ?: detail?.cid ?: 0L
                val seek = singleStreamSeek?.takeIf {
                    it.mediaTag == engine.mediaTag && it.started.elapsedNow() < 15.seconds
                }
                if (seek != null && !id.isNullOrBlank() && id == startedBvid && cidNow == startedCid && refetchRetries < 2) {
                    singleStreamSeek = null
                    refetchRetries += 1
                    toast = "单流跳转失败，正在切换音视频线路"
                    refetchRequest = PlaybackRefetch(id, cidNow, seek.positionMs, forceDash = true)
                    return
                }
                recovering = true
                scope.launch {
                    val switched = runCatching { engine.failOver(pos) }.getOrDefault(false)
                    ensureActive()
                    recovering = false
                    val retry = retryAfterRecovery
                    retryAfterRecovery = false
                    if (tag != engine.mediaTag || id != (detail?.bvid ?: bvid) ||
                        cidNow != (page?.cid ?: detail?.cid ?: 0L)
                    ) return@launch
                    if (switched) {
                        if (retry && !engine.isPlaying) onError()
                        return@launch
                    }
                    if (liveRoom != null && liveRetries < 3) {
                        liveRetries += 1
                        toast = "直播断流，正在重连（$liveRetries/3）"
                        attempt += 1
                        return@launch
                    }
                    if (liveRoom == null && local == null && !id.isNullOrBlank() && cidNow > 0 && refetchRetries < 2) {
                        refetchRetries += 1
                        toast = "播放链接可能已过期，正在重新取流（$refetchRetries/2）"
                        refetchRequest = PlaybackRefetch(id, cidNow, pos, forceDash = desktop && info?.audioUrl != null)
                        return@launch
                    }
                    error = "播放失败，线路都不可用"
                }
            }

            override fun onEnded(endedNow: Boolean) {
                if (endedNow && ended) return
                ended = endedNow
                if (!endedNow) {
                    nextPlayback = null
                    return
                }
                playing = false
                rememberProgress(engine.currentPosition, finished = true)
                fireHistory(now = true)
                val currentSettings = AppGraph.repo.settings.value
                if (!currentSettings.autoPlayNext || sleepMinutes == 0 || liveRoom != null || engine.isSeekPending) return
                if (localPlaylist.isNotEmpty()) {
                    val index = curQueueIndex + 1
                    if (engine.mediaTag != startedTag || localPlaylist[curQueueIndex].cid != startedCid) return
                    nextSeconds = QUEUE_COUNTDOWN_SECONDS
                    advanceNow = false
                    nextPlayback = playQueue.getOrNull(index)?.let { NextPlayback.Queue(index, it) }
                    return
                }
                val current = detail ?: return
                val partIndex = current.pages.indexOfFirst { it.cid == (page?.cid ?: current.cid) }
                val planned = playQueue.getOrNull(curQueueIndex)?.plannedStartMs != null
                val nextPart = if (!planned && partIndex >= 0) current.pages.getOrNull(partIndex + 1) else null
                val queueItem = playQueue.getOrNull(curQueueIndex + 1)
                val episodeIndex = current.episodes.indexOfFirst { it.bvid == current.bvid }
                val nextEpisode = if (episodeIndex >= 0) current.episodes.getOrNull(episodeIndex + 1) else null
                val relatedItems = relatedQueue.orEmpty()
                val recommendedIndex = if (currentSettings.autoPlayRelated) {
                    relatedItems.indices.firstOrNull { index ->
                        val video = relatedItems[index]
                        index > relatedIndex && video.bvid !in visitedVideos &&
                            app.ailiaili.core.designsystem.ContentFilter.allows(video)
                    }
                } else {
                    null
                }
                nextSeconds = QUEUE_COUNTDOWN_SECONDS
                advanceNow = false
                nextPlayback = when {
                    nextPart != null -> NextPlayback.Part(nextPart)
                    queueItem != null -> NextPlayback.Queue(curQueueIndex + 1, queueItem)
                    stopAfterQueue -> null
                    nextEpisode != null -> NextPlayback.Collection(nextEpisode)
                    recommendedIndex != null -> NextPlayback.Related(recommendedIndex, relatedItems[recommendedIndex])
                    else -> null
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) {
                    ended = false
                    nextPlayback = null
                    recordStartedPlayback()
                } else {
                    fireHistory(now = true)
                }
            }
        }
        engine.addListener(listener)
        onDispose {
            runCatching { engine.currentPosition }.getOrNull()?.let { rememberProgress(it, finished = ended) }
            AppGraph.playbackMemory.flush()
            fireHistory(now = true)
            engine.removeListener(listener)
            engine.freeze()
            // ExoPlayer 必须在主线程 release；VLC 的 release 可能阻塞，放 IO。
            if (isDesktopHost()) {
                CoroutineScope(ioDispatcher).launch { engine.release() }
            } else {
                engine.release()
            }
        }
    }

    DisposableEffect(fullscreen) {
        if (!fullscreen && !theater) stagePanel = null
        setFullscreen(fullscreen)
        onDispose { setFullscreen(false) }
    }

    // 画中画：登记「正在播放」查询，Home 键由 Activity 自动进小窗；
    // 小窗期间返回键不弹页（引擎保持存活），退出小窗回到全屏播放页。
    val pipOk = app.ailiaili.core.data.pipSupported()
    DisposableEffect(engine, pipOk) {
        if (pipOk) app.ailiaili.core.data.registerPipPlayback { engine.isPlaying }
        onDispose { if (pipOk) app.ailiaili.core.data.registerPipPlayback(null) }
    }

    fun closeSidebarView(): Boolean {
        val active = if (expandedStage) stagePanel else panel
        if (active == "comments") return discussion.back()
        if (active != "intro" || !browser.searching) return false
        browser.closeSearch()
        return true
    }

    BackHandler {
        when {
            app.ailiaili.core.data.inPip() -> Unit
            miniPlayer -> miniPlayer = false
            controlsLocked -> unlockControls()
            dmBarOpen -> closeComposer()
            queuePanelOpen -> queuePanelOpen = false
            closeSidebarView() -> Unit
            stagePanel != null -> stagePanel = null
            fullscreen -> fullscreen = false
            theater -> toggleTheater()
            else -> leavePlayer()
        }
    }

    fun playingCid(): Long = page?.cid?.takeIf { it > 0 } ?: detail?.cid ?: 0L

    fun canSeekCurrent(): Boolean =
        liveRoom == null && startedTag.isNotBlank() && engine.mediaTag == startedTag &&
            (if (local != null) local.cid == startedCid && local.bvid == startedBvid
            else startedCid == playingCid() && startedBvid == detail?.bvid)

    fun openJump() {
        if (!canSeekCurrent() || engine.duration <= 0 || engine.isSeekPending) {
            toast = "请等画面就绪后再跳转"
            return
        }
        nextPlayback = null
        jumpOrigin = JumpOrigin(engine.currentPosition.coerceAtLeast(0), engine.duration, startedTag)
    }

    fun userSeek(position: Long, rememberOrigin: Boolean = true) {
        if (!canSeekCurrent()) {
            toast = "请等画面就绪后再跳转"
            return
        }
        val from = engine.currentPosition.coerceAtLeast(0)
        val target = playbackSeekTarget(position, engine.duration)
        seekReturn = if (rememberOrigin && !ended && !engine.isSeekPending && kotlin.math.abs(target - from) >= 10000) {
            JumpOrigin(from, engine.duration, startedTag)
        } else null
        if (seekReturn != null) {
            lastPointerMotion = pointerClock.elapsedNow().inWholeMilliseconds
            chrome = true
        }
        seekTo(target)
        if (ended) {
            nextPlayback = null
            engine.play()
            ended = false
        }
    }

    fun markMoment(positionMs: Long? = null, line: String = "") {
        val current = startedResume
        if (current == null || current.video.bvid != detail?.bvid || current.video.cid != playingCid() ||
            engine.mediaTag != startedTag || engine.isSeekPending || current.accountKey != laterSession.accountKey
        ) {
            toast = "请等画面就绪后再记录"
            return
        }
        val position = positionMs ?: engine.currentPosition.coerceAtLeast(0L)
        editingNote = TimeNote(current.copy(positionMs = position), line.take(500))
    }

    fun sendDanmakuNow() {
        if (dmSending) return
        val text = dmDraft.trim()
        if (text.isEmpty()) return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "请先登录后再发弹幕"
            return
        }
        val aid = detail?.aid ?: seedAid
        val cid = playingCid()
        if (aid <= 0 || cid <= 0) {
            toast = "视频信息还没就绪，稍后再发"
            return
        }
        val posMs = runCatching { engine.currentPosition }.getOrDefault(0L)
        val mode = dmMode
        val color = dmColor
        dmSending = true
        scope.launch {
            AppGraph.repo.sendDanmaku(aid, cid, text, posMs, mode, color)
                .onSuccess {
                    if (cid != playingCid()) return@onSuccess
                    dmDraft = ""
                    if (dmBarOpen) closeComposer()
                    // 本地回显：时间取当前播放位置；若早于列表末尾则贴到末尾，
                    // 保证 Runtime 走追加路径不清屏（暂停时发送也能立刻看到）。
                    val sec = posMs / 1000.0
                    val tail = danmaku.lastOrNull()?.timeSec ?: 0.0
                    val echo = Danmaku(maxOf(sec, tail), text, mode, color)
                    localDanmaku = localDanmaku + echo
                    danmaku = (danmaku + echo).sortedBy { it.timeSec }
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    toast = "弹幕已发送"
                }
                .onFailure { toast = it.message ?: "弹幕发送失败" }
            dmSending = false
        }
    }

    fun sendLiveMsgNow() {
        val room = liveRoom ?: return
        if (liveMsgSending) return
        val text = liveMsgDraft.trim()
        if (text.isEmpty()) return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "请先登录后再发言"
            return
        }
        liveMsgSending = true
        scope.launch {
            if (myLiveName.isBlank()) {
                myLiveName = AppGraph.repo.userState().getOrNull()?.name.orEmpty()
            }
            AppGraph.repo.sendLiveMsg(room, text)
                .onSuccess {
                    liveMsgDraft = ""
                    // 本地回显：WS 也会推回自己这条，按 uid+文本去重由列表上限自然收敛。
                    val uid = AppGraph.repo.session.value.dedeUserId?.toLongOrNull() ?: 0L
                    val echo = LiveDanmaku(text = text, user = myLiveName.ifBlank { "我" }, uid = uid)
                    liveChat = (liveChat + echo).takeLast(120)
                    val sec = runCatching { engine.currentPosition / 1000.0 }.getOrDefault(0.0)
                    danmaku = (danmaku + Danmaku(sec, text, 1, 0xFFFFFF)).takeLast(400)
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }
                .onFailure { toast = it.message ?: "发言失败" }
            liveMsgSending = false
        }
    }

    var qualityMedia by remember { mutableStateOf<Triple<String, Long, Long>?>(null) }
    var fetchedQualityCatalog by remember { mutableStateOf(false) }
    var catalogQualities by remember { mutableStateOf<List<app.ailiaili.core.model.Quality>>(emptyList()) }
    var loadMedia by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun start(
        targetBvid: String,
        cid: Long,
        seek: Long? = null,
        durationSec: Int = 0,
        forceDash: Boolean = false,
        epId: Long = currentEpId,
        requestAudioOnly: Boolean = listening,
        changingQuality: Boolean = false,
    ) {
        // 换片复位重取流额度；同片重取流（seek>0 的错误恢复）保留计数防死循环。
        if (targetBvid != startedBvid || cid != startedCid) refetchRetries = 0
        jumpOrigin = null
        seekReturn = null
        singleStreamSeek = null
        currentEpId = epId
        val mediaKey = Triple(targetBvid, cid, epId)
        if (qualityMedia != mediaKey) {
            qualityMedia = mediaKey
            catalogQualities = emptyList()
            fetchedQualityCatalog = false
        }
        val requestedQuality = AppGraph.repo.settings.value.defaultQn
        loadMedia?.cancel()
        nextPlayback = null
        ended = false
        skippedStarts = emptySet()
        seekNotice = null
        if (!changingQuality) {
            abA = -1L
            abB = -1L
        }
        danmaku = emptyList()
        rawSegments = emptyList()
        chapters = emptyList()
        chaptersOpen = false
        shot = null
        transcriptOpen = false
        subtitleTracks = emptyList()
        subtitleCues = emptyList()
        scope.launch {
            AppGraph.repo.subtitles(targetBvid, cid).onSuccess { got ->
                if (playingCid() != cid) return@onSuccess
                subtitleTracks = got
                if (got.isNotEmpty()) {
                    val preferred = settings.subtitleLan
                    val pick = got.firstOrNull { it.lan == preferred }
                        ?: got.firstOrNull { it.lan.startsWith("zh") }
                        ?: got.first()
                    subtitleLan = pick.lan
                    AppGraph.repo.subtitleCues(pick.url).onSuccess { cues ->
                        if (playingCid() == cid && subtitleLan == pick.lan) subtitleCues = cues
                    }
                }
            }
        }
        loadMedia = scope.launch {
            error = null
            // 番剧集优先 PGC 取流（大会员/付费内容只有这条链路给源）；
            // 失败回退 UGC bvid——限免集两边都能播，回退保证不因 PGC 风控断播。
            val play = if (epId > 0) {
                AppGraph.repo.pgcPlay(epId, detail?.aid ?: seedAid, cid, requestedQuality)
                    .recoverCatching { AppGraph.repo.play(targetBvid, cid, forceDash).getOrThrow() }
            } else {
                AppGraph.repo.play(targetBvid, cid, forceDash)
            }
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@launch
            play.onSuccess { got ->
                catalogQualities = mergeQualityCatalog(catalogQualities, got.qualities)
                info = got.copy(qualities = catalogQualities)
                if (got.audioUrl.isNullOrBlank() && epId <= 0 && !forceDash && !fetchedQualityCatalog) {
                    fetchedQualityCatalog = true
                    scope.launch {
                        val catalog = kotlinx.coroutines.withTimeoutOrNull(3_000) {
                            AppGraph.repo.playAt(targetBvid, cid, requestedQuality, forceDash = true).getOrNull()
                        }
                        if (qualityMedia == mediaKey && catalog?.audioUrl != null) {
                            catalogQualities = mergeQualityCatalog(catalogQualities, catalog.qualities)
                            info = info?.copy(qualities = catalogQualities)
                        }
                    }
                }
                val audioOnly = requestAudioOnly && !got.audioUrl.isNullOrBlank()
                if (requestAudioOnly && !audioOnly) {
                    toast = "这条视频没有可用的音轨"
                }
                val durationMs = (durationSec * 1000L).takeIf { it > 0 } ?: got.durationMs
                val remembered = if (seek == null) AppGraph.playbackMemory.read(targetBvid, cid) else 0L
                val resume = playbackResumePosition(remembered, durationMs)
                val startAt = if (changingQuality) playbackSeekTarget(engine.currentPosition, durationMs)
                    else seek?.let { playbackSeekTarget(it, durationMs) } ?: resume
                if (resume > 0 && seek == null) {
                    showResume(resume)
                }
                val kind = if (got.audioUrl.isNullOrBlank()) {
                    BufferMediaKind.VodSingle
                } else {
                    BufferMediaKind.VodDash
                }
                val mediaUrl = if (audioOnly) got.audioUrl.orEmpty() else got.videoUrl
                engine.networkCachingMs = BufferPolicy.resolve(
                    kind = kind,
                    shortVideo = durationMs in 1..180_000,
                    userMs = settings.networkCachingMs,
                    auto = settings.bufferAuto,
                    measuredBytesPerSecond = CdnPicker.lastMeasuredBytesPerSecond,
                    stallBoostMs = CdnPicker.stallBoostMs(mediaUrl),
                )
                engine.setMediaInfo(detail?.title.orEmpty(), detail?.owner.orEmpty())
                app.ailiaili.core.data.Diagnostics.lastPlayInfo =
                    "$targetBvid cid=$cid 请求画质=${settings.defaultQn} 实际=${got.actualQn} " +
                        "编码=${got.videoCodecs.ifBlank { "?" }} 音质=${got.audioQn} " +
                        "起播=${startAt}ms 听视频=$audioOnly"
                val keepPaused = changingQuality && !engine.isPlaying && !engine.isBuffering
                val started = runCatching {
                    engine.play(got, startAt, audioOnly = audioOnly)
                    if (keepPaused) engine.pause()
                }
                ensureActive()
                started
                    .onSuccess {
                        listening = audioOnly
                        if (targetBvid != startedBvid || cid != startedCid) AppGraph.playbackMemory.begin(targetBvid, cid)
                        startedBvid = targetBvid
                        visitedVideos = visitedVideos + targetBvid
                        startedCid = cid
                        startedTag = engine.mediaTag
                        detail?.takeIf { it.bvid == targetBvid }?.let { video ->
                            pendingPlaybackVisit = PendingPlaybackVisit(
                                startedTag,
                                PlayedVideo(video.copy(cid = cid, durationSec = durationSec), epId, curQueueIndex),
                            )
                        }
                        startedResume = detail?.takeIf { it.bvid == targetBvid && it.title.isNotBlank() }?.let { video ->
                            ResumePlayback(
                                video = VideoItem(
                                    bvid = targetBvid, cid = cid, title = video.title, cover = video.pic,
                                    author = video.owner, ownerMid = video.ownerMid,
                                ),
                                partLabel = video.pages.firstOrNull { it.cid == cid && video.pages.size > 1 }?.part.orEmpty(),
                                episodeId = epId,
                                accountKey = laterSession.accountKey,
                                positionMs = 0,
                                durationMs = durationMs,
                            )
                        }
                        recordStartedPlayback()
                        listenSwitching = false
                    }
                    .onFailure {
                        error = it.message ?: "播放失败"
                        listenSwitching = false
                    }
            }.onFailure {
                error = it.message
                listenSwitching = false
            }
        }
        scope.launch {
            if (!settings.sponsorBlock) return@launch
            AppGraph.repo.sponsor(targetBvid).onSuccess { got ->
                if (detail?.bvid == targetBvid) rawSegments = got
            }
        }
        scope.launch {
            AppGraph.repo.chapters(targetBvid, cid).onSuccess { got ->
                if (playingCid() == cid) chapters = got
            }
        }
        scope.launch {
            AppGraph.repo.videoShot(targetBvid, cid).onSuccess { got ->
                if (playingCid() == cid) shot = got
            }
        }
    }

    // 取流过期的自动恢复：onError 里不能前向引用 start，用状态触发。
    LaunchedEffect(refetchRequest) {
        val req = refetchRequest ?: return@LaunchedEffect
        refetchRequest = null
        start(
            req.bvid,
            req.cid,
            seek = req.positionMs,
            durationSec = page?.durationSec ?: detail?.durationSec ?: 0,
            forceDash = req.forceDash,
        )
    }

    var selectionJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun openPart(next: VideoPage) {
        val current = detail ?: return
        if (playingCid() == next.cid || current.pages.none { it.cid == next.cid }) return
        selectionJob?.cancel()
        rememberProgress(engine.currentPosition, finished = ended)
        page = next
        detail = current.copy(cid = next.cid)
        start(current.bvid, next.cid, durationSec = next.durationSec.takeIf { it > 0 } ?: current.durationSec)
    }

    fun applyDetail(d: VideoDetail, epId: Long = seedEpId, seek: Long? = null) {
        nextPlayback = null
        detail = d
        stagePanel = null
        if (panel != "season" || d.episodes.size < 2) panel = "intro"
        cacheOpen = false
        page = d.pages.firstOrNull { it.cid == d.cid } ?: d.pages.firstOrNull()
        val cid = page?.cid ?: d.cid
        if (cid > 0) start(d.bvid, cid, seek = seek, durationSec = page?.durationSec?.takeIf { it > 0 } ?: d.durationSec, epId = epId)
        else error = "没有可播放的分P"
        related = emptyList()
    }

    fun reactComment(target: Comment, like: Boolean) {
        val aid = detail?.aid ?: 0L
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = if (like) "请先登录后再点赞" else "请先登录后再点踩"
            return
        }
        if (aid <= 0 || target.rpid <= 0 || !discussion.reacting.add(target.rpid)) return
        val updated = target.toggleReaction(like)
        val turningOn = if (like) updated.liked else updated.disliked
        discussion.react(updated)
        scope.launch {
            val result = if (like) {
                AppGraph.repo.commentLike(aid, target.rpid, turningOn)
            } else {
                AppGraph.repo.commentDislike(aid, target.rpid, turningOn)
            }
            result.onFailure {
                if (detail?.aid == aid) {
                    discussion.react(target)
                    toast = it.message ?: "操作失败"
                }
            }
            discussion.reacting.remove(target.rpid)
        }
    }

    fun openEpisode(ep: app.ailiaili.core.model.Episode) {
        nextPlayback = null
        selectionJob?.cancel()
        selectionJob = scope.launch {
            val next = AppGraph.repo.video(ep.bvid).getOrNull()
            if (!isActive) return@launch
            if (next != null) {
                toast = null
                applyDetail(next.copy(cid = ep.cid.takeIf { it > 0 } ?: next.cid), epId = 0)
            } else {
                val cid = ep.cid.takeIf { it > 0 }
                    ?: AppGraph.repo.pages(ep.bvid).getOrNull()?.firstOrNull()?.cid
                    ?: 0L
                if (!isActive) return@launch
                if (cid <= 0) {
                    error = "这一集暂时打不开"
                } else {
                    applyDetail(
                        fallbackDetail(
                            bvid = ep.bvid,
                            cid = cid,
                            aid = 0,
                            title = ep.title,
                            cover = ep.cover,
                            author = detail?.owner.orEmpty(),
                            ownerMid = detail?.ownerMid ?: 0,
                            ownerFace = detail?.ownerFace.orEmpty(),
                            durationSec = 0,
                            pages = emptyList(),
                        ),
                        epId = 0,
                    )
                }
            }
        }
    }

    /** 队列条目换片：带番剧集号的走 PGC，普通条目走 UGC；详情失败用种子兜底。 */
    fun openQueueItem(item: app.ailiaili.core.model.QueueItem, index: Int? = null) {
        nextPlayback = null
        selectionJob?.cancel()
        if (localPlaylist.isNotEmpty()) {
            if (index == null || index !in localPlaylist.indices || index == curQueueIndex) return
            rememberProgress(engine.currentPosition, finished = ended)
            pendingPlaybackVisit = null
            jumpOrigin = null
            seekReturn = null
            ended = false
            error = null
            abA = -1L
            abB = -1L
            seekNotice = null
            transcriptOpen = false
            chaptersOpen = false
            subtitleOpen = false
            curQueueIndex = index
            return
        }
        selectionJob = scope.launch {
            val next = AppGraph.repo.video(item.bvid).getOrNull()
            if (!isActive) return@launch
            if (next != null) {
                if (index != null) curQueueIndex = index
                val target = item.cid.takeIf { it > 0 } ?: next.cid
                val seek = item.plannedStartMs?.takeIf { next.pages.isEmpty() || next.pages.any { part -> part.cid == target } }
                applyDetail(next.copy(cid = target), epId = item.epId, seek = seek)
            } else {
                val cid = item.cid.takeIf { it > 0 }
                    ?: AppGraph.repo.pages(item.bvid).getOrNull()?.firstOrNull()?.cid
                    ?: 0L
                if (!isActive) return@launch
                if (cid <= 0) {
                    toast = "这一条暂时打不开"
                } else {
                    if (index != null) curQueueIndex = index
                    applyDetail(
                        fallbackDetail(
                            bvid = item.bvid,
                            cid = cid,
                            aid = 0,
                            title = item.title,
                            cover = item.cover,
                            author = item.author,
                            ownerMid = item.ownerMid,
                            durationSec = item.durationSec,
                            pages = emptyList(),
                        ),
                        epId = item.epId,
                        seek = item.plannedStartMs,
                    )
                }
            }
        }
    }

    LaunchedEffect(detail?.bvid, settings.showRelated, settings.autoPlayNext, settings.autoPlayRelated, relatedRetry) {
        val current = detail?.bvid ?: return@LaunchedEffect
        if (!settings.showRelated && !(settings.autoPlayNext && settings.autoPlayRelated && relatedQueue == null)) return@LaunchedEffect
        relatedLoading = true
        relatedError = false
        AppGraph.repo.related(current).onSuccess { videos ->
            if (detail?.bvid != current) return@onSuccess
            related = videos.filter { it.bvid.isNotBlank() && it.bvid != current }.distinctBy { it.stableKey }
            if (relatedQueue == null) {
                relatedQueue = related.filterNot { it.isLive }
            }
        }.onFailure {
            if (detail?.bvid == current) relatedError = true
        }
        if (detail?.bvid == current) relatedLoading = false
    }

    LaunchedEffect(nextPlayback, advanceNow, settings.autoPlayNext, settings.autoPlayRelated) {
        val next = nextPlayback ?: return@LaunchedEffect
        if (!settings.autoPlayNext || next is NextPlayback.Related && !settings.autoPlayRelated) {
            nextPlayback = null
            return@LaunchedEffect
        }
        if (!advanceNow) {
            for (seconds in QUEUE_COUNTDOWN_SECONDS downTo 1) {
                nextSeconds = seconds
                delay(1_000)
            }
        }
        nextPlayback = null
        when (next) {
            is NextPlayback.Part -> openPart(next.part)
            is NextPlayback.Queue -> openQueueItem(next.item, next.index)
            is NextPlayback.Collection -> openEpisode(next.episode)
            is NextPlayback.Related -> {
                relatedIndex = next.index
                val video = next.video
                openQueueItem(
                    app.ailiaili.core.model.QueueItem(
                        bvid = video.bvid,
                        cid = video.cid,
                        title = video.title,
                        cover = video.cover,
                        author = video.author,
                        ownerMid = video.ownerMid,
                        durationSec = video.durationSec,
                    ),
                )
            }
        }
    }

    // 桌面全局媒体键的上一曲/下一曲：队列 > 分P > 合集；离开播放页注销。
    DisposableEffect(engine) {
        engine.setMediaKeyNav { action ->
            val delta = if (action == 1) 1 else -1
            if (playQueue.isNotEmpty()) {
                val idx = (curQueueIndex + delta).coerceIn(0, playQueue.size - 1)
                if (idx != curQueueIndex) {
                    openQueueItem(playQueue[idx], idx)
                }
                return@setMediaKeyNav
            }
            val d = detail ?: return@setMediaKeyNav
            val pages = d.pages
            if (pages.size > 1) {
                val curCid = page?.cid ?: d.cid
                val idx = pages.indexOfFirst { it.cid == curCid }
                if (idx >= 0) pages.getOrNull(idx + delta)?.let(::openPart)
                return@setMediaKeyNav
            }
            val eps = d.episodes
            if (eps.size > 1) {
                val idx = eps.indexOfFirst { it.bvid == d.bvid }
                eps.getOrNull(idx + delta)?.let { openEpisode(it) }
            }
        }
        onDispose { engine.setMediaKeyNav(null) }
    }

    LaunchedEffect(liveRoom, settings.danmakuEnabled) {
        val room = liveRoom ?: return@LaunchedEffect
        if (!settings.danmakuEnabled) return@LaunchedEffect
        while (true) {
            // 聊天列表攒 100ms 一批上屏（对齐 BiliDesk v1.7.6）：密集弹幕下
            // 逐条写状态会逐条重组。滚动弹幕的时间戳仍逐条打，保证入场时机。
            val chatBatch = ArrayList<LiveDanmaku>()
            var lastChatFlush = epochMs()
            AppGraph.repo.liveDanmaku(room)
                .catch { }
                .collect { msg ->
                    val sec = runCatching { engine.currentPosition / 1000.0 }.getOrDefault(0.0)
                    danmaku = (danmaku + Danmaku(sec, msg.text, msg.mode, msg.color)).takeLast(400)
                    chatBatch += msg
                    val now = epochMs()
                    if (now - lastChatFlush >= 100) {
                        liveChat = (liveChat + chatBatch).takeLast(120)
                        chatBatch.clear()
                        lastChatFlush = now
                    }
                }
            if (chatBatch.isNotEmpty()) {
                liveChat = (liveChat + chatBatch).takeLast(120)
            }
            delay(3_000)
        }
    }
    LaunchedEffect(bvid, liveRoom, local?.videoPath, attempt) {
        if (liveRoom != null || local != null) listening = false
        coroutineScope {
            error = null
            val ready = async(ioDispatcher) { runCatching { engine.prepare() } }
            suspend fun awaitPlayer(): Boolean {
                val failure = ready.await().exceptionOrNull() ?: return true
                error = failure.message ?: "播放器初始化失败"
                return false
            }
            when {
                local != null -> {
                    if (!awaitPlayer()) return@coroutineScope
                    // 离线续播：按 bvid+cid 读在线时记下的进度（下载时已存 cid）。
                    val remembered = if (local.cid > 0) AppGraph.playbackMemory.read(local.bvid, local.cid) else 0L
                    val startAt = playbackResumePosition(remembered, local.durationMs)
                    engine.setMediaInfo(local.title, "")
                    runCatching { engine.playFiles(local.videoPath, local.audioPath, startAt) }.onFailure {
                        ensureActive()
                        error = it.message ?: "无法打开本地视频"
                        return@coroutineScope
                    }
                    startedBvid = local.bvid
                    startedCid = local.cid
                    startedTag = engine.mediaTag
                    pendingPlaybackVisit = PendingPlaybackVisit(startedTag, local = local)
                    recordStartedPlayback()
                    if (startAt > 0) showResume(startAt)
                    if (local.durationMs <= 0 && remembered >= 5_000) {
                        val tag = startedTag
                        launch {
                            val duration = kotlinx.coroutines.withTimeoutOrNull(5_000) {
                                while (engine.duration <= 0 && engine.mediaTag == tag) delay(50)
                                engine.duration
                            } ?: return@launch
                            val target = playbackResumePosition(remembered, duration)
                            if (target > 0 && engine.mediaTag == tag && engine.currentPosition < 5_000) {
                                engine.seekTo(target)
                                showResume(target)
                            }
                        }
                    }
                    // 播的是合流 MP4：正常播了 5 秒才清原始双流，坏了还能回退。
                    if (local.videoPath.endsWith(".mp4") && local.audioPath == null) {
                        val mediaTag = engine.mediaTag
                        launch {
                            delay(5_000)
                            if (engine.mediaTag == mediaTag && engine.isPlaying && engine.currentPosition > 1_000) {
                                withContext(ioDispatcher) {
                                    runCatching { AppGraph.cache.pruneSources(local) }
                                }
                            }
                        }
                    }
                }
                liveRoom != null -> {
                    val play = AppGraph.repo.livePlay(liveRoom)
                    danmaku = emptyList()
                    liveChat = emptyList()
                    if (!awaitPlayer()) return@coroutineScope
                    play.onSuccess { got ->
                        livePlayInfo = got
                        liveRetries = 0
                        engine.networkCachingMs = BufferPolicy.resolve(
                            kind = BufferMediaKind.Live,
                            shortVideo = false,
                            userMs = settings.networkCachingMs,
                            auto = settings.bufferAuto,
                            measuredBytesPerSecond = CdnPicker.lastMeasuredBytesPerSecond,
                            stallBoostMs = CdnPicker.stallBoostMs(got.url),
                        )
                        engine.setMediaInfo("直播 · 房间 $liveRoom", "")
                        runCatching { engine.playLive(got.url) }.onFailure {
                            ensureActive()
                            error = it.message ?: "无法打开直播"
                            return@coroutineScope
                        }
                        pendingPlaybackVisit = PendingPlaybackVisit(engine.mediaTag)
                        recordStartedPlayback()
                        scope.launch {
                            AppGraph.repo.liveRoomInfo(liveRoom).onSuccess { room ->
                                liveRoomInfo = room
                                val mine = AppGraph.repo.session.value.dedeUserId?.toLongOrNull()
                                if (room.ownerMid > 0 && room.ownerMid != mine) {
                                    followed = AppGraph.repo.relation(room.ownerMid).getOrDefault(false)
                                }
                            }
                        }
                    }.onFailure { error = it.message }
                }
                !bvid.isNullOrBlank() -> {
                    toast = null
                    info = null
                    danmaku = emptyList()
                    rawSegments = emptyList()
                    val loaded = AppGraph.repo.video(bvid)
                    val resolved = loaded.getOrElse {
                        val pages = AppGraph.repo.pages(bvid).getOrNull().orEmpty()
                        val cid = pages.firstOrNull { it.page == startPage }?.cid
                            ?: seedCid.takeIf { it > 0 } ?: pages.firstOrNull()?.cid ?: 0L
                        if (cid <= 0) {
                            error = it.message
                            return@coroutineScope
                        }
                        val chosen = pages.firstOrNull { p -> p.cid == cid } ?: pages.firstOrNull()
                        fallbackDetail(
                            bvid = bvid,
                            cid = cid,
                            aid = seedAid,
                            title = seedTitle.ifBlank { chosen?.part ?: "播放" },
                            cover = seedCover,
                            author = seedAuthor,
                            ownerMid = seedOwnerMid,
                            ownerFace = seedOwnerFace,
                            durationSec = chosen?.durationSec?.takeIf { sec -> sec > 0 } ?: seedDurationSec,
                            pages = pages,
                            viewCount = seedViewCount,
                            likeCount = seedLikeCount,
                            danmakuCount = seedDanmakuCount,
                            coinCount = seedCoinCount,
                            favoriteCount = seedFavoriteCount,
                            pubdate = seedPubdate,
                        )
                    }
                    if (!awaitPlayer()) return@coroutineScope
                    val chosen = resolved.pages.firstOrNull { it.page == startPage }
                        ?: resolved.pages.firstOrNull { it.cid == seedCid }
                    val cid = chosen?.cid ?: seedCid.takeIf { it > 0 && resolved.pages.isEmpty() } ?: resolved.cid
                    val initial = if (cid == resolved.cid) resolved else resolved.copy(cid = cid)
                    applyDetail(initial, seek = startAtMs?.takeIf { seedCid <= 0 || seedCid == cid })
                }
                else -> awaitPlayer()
            }
        }
    }

    LaunchedEffect(speed) { engine.setPlaybackSpeed(speed) }

    // 播放中途卡顿检测：连续 1 秒位置不推进才算卡顿，避免正常抖动误报。
    // 上报按 CDN host 归因，后续视频的 BufferPolicy 会自动加深预读。
    LaunchedEffect(info, error, scrubbing) {
        var last = engine.currentPosition
        var still = 0
        var reported = false
        while (info != null && error == null) {
            delay(500)
            if (desktop && !scrubbing && !listening && engine.isBuffering && !engine.isSeekPending && engine.currentPosition == 0L) {
                buffering = true
                last = 0
                still = 0
                continue
            }
            if (scrubbing || !engine.isPlaying || epochMs() < seekGraceUntil) {
                last = engine.currentPosition
                still = 0
                buffering = false
                reported = false
                continue
            }
            val now = engine.currentPosition
            if (now > 0 && now == last) {
                still++
                if (still >= 2) {
                    buffering = true
                    if (!reported) {
                        val url = if (listening) info?.audioUrl else info?.videoUrl
                        CdnPicker.reportStall(url.orEmpty())
                        reported = true
                    }
                }
            } else {
                still = 0
                buffering = false
                reported = false
            }
            last = now
        }
        buffering = false
    }

    val noticeInteraction = remember(seekNotice) { MutableInteractionSource() }
    val noticeHovered by noticeInteraction.collectIsHoveredAsState()
    val noticeFocused by noticeInteraction.collectIsFocusedAsState()
    val noticePressed by noticeInteraction.collectIsPressedAsState()
    val holdingNotice = noticeHovered || noticeFocused || noticePressed
    LaunchedEffect(seekNotice, holdingNotice) {
        if (seekNotice != null && !holdingNotice) {
            delay(3500)
            seekNotice = null
        }
    }
    LaunchedEffect(hint, holdBoost) {
        if (hint != null && !holdBoost) {
            delay(900)
            hint = null
        }
    }

    val menusOpen = qualityOpen || speedOpen || audioOpen || volumeMenuOpen ||
        dmBarOpen || subtitleOpen || sleepOpen || abOpen || chaptersOpen || playbackOptionsOpen ||
        jumpOrigin != null || transcriptOpen || editingNote != null || playbackInfoOpen || scaleOpen || danmakuSettingsOpen || cacheOpen || (queuePanelOpen && !form.splitPlayer)
    val usingControls = touchingStage || scrubbing || volumeDragging || holdingNotice || menusOpen ||
        (keyboardMode && (topControlFocused || bottomControlFocused))
    PlayerChromeAutoHide(
        active = chrome && playing && !controlsLocked && !usingControls,
        desktop = desktop,
        idleMs = { pointerClock.elapsedNow().inWholeMilliseconds - lastPointerMotion },
        onHide = { chrome = false },
    )

    val sponsorOn = rememberUpdatedState(settings.sponsorBlock)
    val sponsorRaw = rememberUpdatedState(rawSegments)
    val sponsorCid = rememberUpdatedState(page?.cid ?: detail?.cid ?: 0L)
    val sponsorCats = rememberUpdatedState(settings.sponsorCategories)
    val activeMarks = SponsorCategories.select(
        rawSegments,
        page?.cid ?: detail?.cid ?: 0L,
        settings.sponsorCategories,
    )
    LaunchedEffect(engine) {
        while (true) {
            val pos = runCatching { engine.currentPosition }.getOrNull()
            if (pos != null) {
                // 进度记录与 SponsorBlock 无关，任何时候都要写。身份取引擎实际在播的
                // 媒体（started*），不是 detail/page：换片瞬间 detail 已切到新片而引擎
                // 还在播旧片，用 detail 会把旧片进度写到新片名下。
                rememberProgress(pos, finished = ended)
                if (sponsorOn.value) {
                    val sec = pos / 1000.0
                    val seen = skippedState.value
                    val hit = SponsorCategories.select(sponsorRaw.value, sponsorCid.value, sponsorCats.value)
                        .firstOrNull {
                            sec >= it.startSec && sec < it.endSec - 0.4 && it.startSec !in seen
                        }
                    if (hit != null) {
                        skippedState.value = seen + hit.startSec
                        seekTo((hit.endSec * 1000).toLong())
                        seekNotice = SeekNotice("已跳过${SponsorCategories.label(hit.category)}", "撤回", pos)
                    }
                }
                // A-B 循环：到 B 回 A。seek 宽限期内不判，避免落点确认时重复触发。
                if (epochMs() > seekGraceUntil &&
                    app.ailiaili.core.model.abLoopShouldRewind(abAState.value, abBState.value, pos)
                ) {
                    seekTo(abAState.value)
                }
            }
            delay(400)
        }
    }

    LaunchedEffect(settings.sponsorBlock, detail?.bvid) {
        val id = detail?.bvid ?: return@LaunchedEffect
        if (!settings.sponsorBlock || rawSegments.isNotEmpty()) return@LaunchedEffect
        AppGraph.repo.sponsor(id).onSuccess { if (detail?.bvid == id) rawSegments = it }
    }

    LaunchedEffect(detail?.aid, page?.cid) {
        HistorySync.reset()
        val aid = detail?.aid ?: return@LaunchedEffect
        val cid = page?.cid ?: return@LaunchedEffect
        if (aid <= 0 || !AppGraph.repo.session.value.loggedIn) return@LaunchedEffect
        while (true) {
            delay(1_000)
            if (!engine.isPlaying || engine.isSeekPending || engine.mediaTag != startedTag || cid != startedCid) continue
            HistorySync.report(aid, cid, engine.currentPosition / 1000, detail?.bvid)
        }
    }

    LaunchedEffect(page?.cid, detail?.cid, detail?.bvid) {
        val cid = page?.cid?.takeIf { it > 0 } ?: detail?.cid?.takeIf { it > 0 } ?: return@LaunchedEffect
        var loaded = HashSet<Int>()
        var merged = emptyList<Danmaku>()
        var activeSeg = -1
        var generation = 0
        localDanmaku = emptyList()
        danmaku = emptyList()
        while (isActive) {
            if (playingCid() != cid) return@LaunchedEffect
            val playerMs = runCatching { engine.duration }.getOrDefault(0L)
            val dur = if (playerMs > 0) {
                (playerMs / 1000).toInt()
            } else {
                page?.durationSec?.takeIf { it > 0 } ?: detail?.durationSec ?: 0
            }
            val posSec = runCatching { engine.currentPosition / 1000.0 }.getOrDefault(0.0)
            val seg = (posSec.toInt() / 360).coerceAtLeast(0)
            if (seg != activeSeg) {
                // 换段就换一代请求。旧段在途的响应回来时直接丢掉，
                // 避免连续拖进度条后旧弹幕覆盖新位置。
                activeSeg = seg
                generation++
                loaded = HashSet()
                merged = emptyList()
            }
            val requestGen = generation
            val maxSeg = if (dur > 0) ((dur + 359) / 360).coerceIn(1, 120) else 20
            for (index in intArrayOf(seg, seg + 1)) {
                if (index !in 0 until maxSeg || !loaded.add(index)) continue
                AppGraph.repo.danmakuSegment(cid, index + 1)
                    .onSuccess { items ->
                        if (playingCid() != cid ||
                            requestGen != generation ||
                            activeSeg != seg
                        ) {
                            return@onSuccess
                        }
                        merged = mergeDanmaku(merged, items)
                        // 本地发送的弹幕并回网络列表；服务端段里已有同文同秒的就不再重复。
                        val local = localDanmaku.filter { l -> merged.none { it.text == l.text && kotlin.math.abs(it.timeSec - l.timeSec) < 1.0 } }
                        danmaku = if (local.isEmpty()) merged else (merged + local).sortedBy { it.timeSec }
                    }
                    .onFailure { loaded.remove(index) }
            }
            delay(500)
        }
    }

    val title = local?.title ?: liveTitle.ifBlank { detail?.title?.ifBlank { null } ?: seedTitle.ifBlank { "播放" } }
    val cover = local?.cover ?: detail?.pic?.ifBlank { null } ?: seedCover
    val showPoster = cover.isNotBlank() && info == null && local == null && liveRoom == null
    val videoKey = detail?.bvid ?: bvid
    val summaryScroll = key(videoKey) { rememberScrollState() }
    val introScroll = key(videoKey) { rememberScrollState() }
    val episodeIndex = remember(detail?.episodes, videoKey) {
        detail?.episodes?.indexOfFirst { it.bvid == videoKey } ?: -1
    }
    val episodeList = key(videoKey, episodeIndex) { rememberLazyListState(episodeIndex.coerceAtLeast(0)) }
    val parts = detail?.pages.orEmpty()
    val partIndex = remember(parts, playingCid()) { parts.indexOfFirst { it.cid == playingCid() } }
    val partsList = key(videoKey) { rememberLazyListState((partIndex - 1).coerceAtLeast(0)) }
    val hasParts = parts.size > 1
    val hasCollection = (detail?.episodes?.size ?: 0) > 1
    val selectionLabel = if (hasParts) "选集" else "合集"
    val allNotes by personal.notes.collectAsState()
    val currentNotes = remember(allNotes, startedBvid, startedCid, videoKey, playingCid()) {
        if (local != null || liveRoom != null || startedBvid != videoKey || startedCid != playingCid()) emptyList()
        else allNotes.filter { it.playback.video.bvid == startedBvid && it.playback.video.cid == startedCid }
            .sortedBy { it.playback.positionMs }
    }
    val stageRatio = run {
        val w = info?.width ?: 0
        val h = info?.height ?: 0
        if (w > 0 && h > 0) w.toFloat() / h else 16f / 9f
    }
    // 小窗里只留画面：控制栏/浮层全部收起，点按小窗由系统接管。
    val inPip = app.ailiaili.core.data.inPip()
    val dockComposer = !desktop && dmBarOpen && !inPip && !controlsLocked && liveRoom == null && local == null
    val overlayPanel = !desktop && expandedStage && !form.splitPlayer && stagePanel != null
    val showChrome = !overlayPanel && !dockComposer && !controlsLocked && (chrome || !playing) && !inPip
    val showCorners = showChrome && (!playing || topControlFocused && keyboardMode ||
        !menusOpen && !scrubbing && (!desktop || pointerAtTop || keyboardMode))
    LaunchedEffect(listening) {
        while (listening) {
            listenBuffering = engine.isBuffering
            val sec = (engine.currentPosition.coerceAtLeast(0L) / 1000)
            listenClock = "${(sec / 60).toString().padStart(2, '0')}:${(sec % 60).toString().padStart(2, '0')}"
            delay(500)
        }
    }
    avatarPreview?.let { faceUrl ->
        app.ailiaili.core.designsystem.AvatarPreviewDialog(
            url = faceUrl,
            name = detail?.owner ?: seedAuthor,
            onDismiss = { avatarPreview = null },
            onSaved = { toast = it },
        )
    }
    commentImagePreview?.let { (urls, index, name) ->
        app.ailiaili.core.designsystem.AvatarPreviewDialog(
            url = urls.getOrElse(index) { urls.first() },
            name = name,
            onDismiss = { commentImagePreview = null },
            onSaved = { toast = it },
            urls = urls,
        )
    }

    val canSwitchListening = !listenSwitching && startedBvid != null &&
        startedBvid == detail?.bvid && startedCid == playingCid() && startedTag == engine.mediaTag

    fun toggleListening() {
        val id = startedBvid ?: return
        if (!canSwitchListening) return
        val position = engine.currentPosition
        listenSwitching = true
        if (listening) {
            listening = false
            engine.restoreVideo(position)
        } else if (engine.playAudioOnly(position)) {
            listening = true
        } else {
            start(
                id, startedCid, seek = position, durationSec = page?.durationSec ?: detail?.durationSec ?: 0,
                forceDash = true, requestAudioOnly = true,
            )
            return
        }
        scope.launch {
            delay(600)
            listenSwitching = false
        }
    }

    fun replay() {
        nextPlayback = null
        advanceNow = false
        skippedStarts = emptySet()
        seekReturn = null
        hint = null
        ended = false
        seekTo(0)
        if (!desktop) engine.play()
    }

    fun togglePlayback() {
        if (ended && liveRoom == null) {
            replay()
            return
        }
        val willPlay = !engine.isPlaying
        buffering = false
        if (willPlay) engine.play() else engine.pause()
        showFeedback(if (willPlay) PlaybackCue.Play else PlaybackCue.Pause)
    }

    fun toggleFullscreen() {
        if (dmBarOpen) closeComposer()
        fullscreen = !fullscreen
        chrome = true
    }

    fun restoreMiniPlayer() {
        revealDesktopPlayer()
        cancelSeekHold()
        miniPlayer = false
    }

    fun toggleMiniPlayer() {
        if (miniPlayer) {
            restoreMiniPlayer()
        } else if (desktop && !fullscreen && !listening) {
            cancelSeekHold()
            miniPlayer = true
        }
    }

    fun shortcutHint(action: DesktopShortcut): String =
        if (desktop) settings.desktopShortcuts.shortcutLabel(action)?.let { "（$it）" }.orEmpty() else ""

    fun handlePlayerKey(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyUp && event.key == heldSeekKey) {
            val shortPress = !holdBoost
            cancelSeekHold()
            if (shortPress) seekByKeyboard(heldSeekDelta)
            return true
        }
        if (event.type != KeyEventType.KeyDown) return false
        if (controlsLocked) {
            if (event.key != Key.Escape) return false
            unlockControls()
            return true
        }
        if (findingInPanel && !miniPlayer) {
            if (event.key != Key.Escape) return false
            closeSidebarView()
            focus.requestFocus()
            return true
        }
        if ((composing || jumpOrigin != null) && !miniPlayer) return false
        val bare = !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed
        if (event.key == Key.Escape && bare) {
            when {
                miniPlayer -> toggleMiniPlayer()
                dmBarOpen -> closeComposer()
                queuePanelOpen -> queuePanelOpen = false
                closeSidebarView() -> Unit
                stagePanel != null -> stagePanel = null
                fullscreen -> fullscreen = false
                theater -> toggleTheater()
                else -> leavePlayer()
            }
            return true
        }
        if (event.key == Key.MediaPlayPause && bare) {
            togglePlayback()
            return true
        }
        val bindings = if (desktop) settings.desktopShortcuts else emptyMap()
        val action = event.desktopShortcut(bindings, ignoreShift = !desktop)
        when (action) {
            DesktopShortcut.PlayPause -> togglePlayback()
            DesktopShortcut.SeekBackward -> beginSeekHold(event.key, -keyboardSeekMs)
            DesktopShortcut.SeekForward -> beginSeekHold(event.key, keyboardSeekMs)
            DesktopShortcut.VolumeUp -> if (holdBoost) hint = changeHoldSpeed(1) else stepVolume(1)
            DesktopShortcut.VolumeDown -> if (holdBoost) hint = changeHoldSpeed(-1) else stepVolume(-1)
            DesktopShortcut.Mute -> toggleMute()
            DesktopShortcut.PreviousVideo, DesktopShortcut.NextVideo -> {
                if (!desktop || miniPlayer) return false
                val direction = if (action == DesktopShortcut.PreviousVideo) -1 else 1
                return playbackHistory?.move?.invoke(direction) == true
            }
            DesktopShortcut.Fullscreen -> if (!miniPlayer) toggleFullscreen() else return false
            DesktopShortcut.Theater -> if (desktop && !miniPlayer && !fullscreen) toggleTheater() else return false
            DesktopShortcut.JumpToTime -> if (desktop && !miniPlayer && liveRoom == null) openJump() else return false
            DesktopShortcut.MiniPlayer -> if (desktop) toggleMiniPlayer() else return false
            DesktopShortcut.Danmaku -> toggleDanmaku()
            DesktopShortcut.ClearScreen -> toggleClearScreen()
            DesktopShortcut.Subtitle -> {
                if (subtitleChoices.isEmpty()) {
                    toast = "这条视频没有字幕"
                } else {
                    AppGraph.repo.updateSettings { it.copy(subtitleEnabled = !it.subtitleEnabled) }
                    toast = if (settings.subtitleEnabled) "字幕已关闭" else "字幕已开启"
                }
            }
            DesktopShortcut.SubtitleEarlier, DesktopShortcut.SubtitleLater -> {
                val earlier = action == DesktopShortcut.SubtitleEarlier
                val step = if (earlier) -0.2 else 0.2
                val next = (((settings.subtitleDelaySec + step) * 10).roundToInt() / 10.0).coerceIn(-5.0, 5.0)
                AppGraph.repo.updateSettings { it.copy(subtitleDelaySec = next) }
                toast = "字幕${if (earlier) "提前" else "延后"} 0.2s（${next}s）"
            }
            DesktopShortcut.Like -> if (!miniPlayer) toggleLike() else return false
            DesktopShortcut.OpenSpace -> {
                if (miniPlayer) return false
                val mid = detail?.ownerMid?.takeIf { it > 0 } ?: seedOwnerMid
                if (mid > 0) onSpace(mid) else toast = "没有 UP 主信息"
            }
            DesktopShortcut.Refresh, null -> return false
        }
        return true
    }

    fun stageError() = error?.takeIf { info == null || !playing }
    fun outcomeVisible() = stageError() != null || ended && liveRoom == null && (local != null || info != null)

    @Composable
    fun Outcome() {
        PlayerOutcome(
            error = stageError(),
            mini = miniPlayer,
            nextTitle = nextPlayback?.title,
            seconds = nextSeconds,
            onReplay = ::replay,
            onAdvance = { advanceNow = true },
            onCancel = { nextPlayback = null },
            onRetry = {
                refetchRetries = 0
                liveRetries = 0
                val current = detail
                val cid = playingCid()
                if (current != null && info != null && local == null && liveRoom == null && cid > 0) {
                    start(current.bvid, cid, engine.currentPosition, page?.durationSec ?: current.durationSec)
                } else {
                    attempt++
                }
            },
        )
    }

    if (miniPlayer) {
        DesktopMiniPlayer(
            title = title,
            playingState = playingState,
            endedState = endedState,
            onTogglePlay = ::togglePlayback,
            onRestore = ::restoreMiniPlayer,
            onClose = {
                restoreMiniPlayer()
                leavePlayer()
            },
            onFocusLost = ::cancelSeekHold,
            onKeyEvent = ::handlePlayerKey,
        ) {
            VideoSurface(engine, Modifier.fillMaxSize(), scale = settings.playerScale)
            if (showPoster) {
                AsyncImage(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            if (liveRoom == null) {
                SubtitleOverlay(
                    engine = engine,
                    cues = if (local == null) subtitleCues else selectedCachedSubtitle?.cues.orEmpty(),
                    delaySec = settings.subtitleDelaySec,
                    visible = settings.subtitleEnabled,
                    fontSp = settings.subtitleFontSp,
                    bottomPercent = settings.subtitleBottomPercent,
                )
            }
            if (outcomeVisible()) Outcome()
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .onFocusChanged { state -> if (!state.hasFocus) cancelSeekHold() }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Tab && event.type == KeyEventType.KeyDown && !controlsLocked && !inPip) chrome = true
                false
            }
            .onKeyEvent(::handlePlayerKey)
            .focusable()
            .background(if (expandedStage) Color.Black else MaterialTheme.colorScheme.background)
            .then(
                if (fullscreen) Modifier
                else Modifier.statusBarsPadding().navigationBarsPadding(),
            ),
    ) {
        @Composable
        fun Composer(modifier: Modifier) {
            PlayerDanmakuComposer(
                draft = dmDraft, onDraft = { dmDraft = it },
                mode = dmMode, onMode = { dmMode = it },
                color = dmColor, onColor = { dmColor = it },
                sending = dmSending, onSubmit = ::sendDanmakuNow,
                onDismiss = ::closeComposer, onFocus = { composing = it },
                modifier = modifier, docked = !desktop, notice = if (desktop) null else toast,
            )
        }

        fun copyInfo(value: String, label: String) {
            clipboard.setText(AnnotatedString(value))
            toast = "${label}已复制"
        }

        val showShare = rememberVideoShareAction(bvid.orEmpty(), detail?.bvid,
            page?.page ?: 1, title,
            if (canSeekCurrent()) engine.duration else 0L,
            position = { if (canSeekCurrent() && !engine.isSeekPending) engine.currentPosition.coerceAtLeast(0) else null },
            onCopy = ::copyInfo) { url ->
            if (isDesktopHost()) openVideoPage(url)
            else shareText("分享", url).takeIf { it.isNotEmpty() }?.let { toast = it }
        }

        fun openFavorite() {
            val aid = detail?.aid ?: 0L
            if (!AppGraph.repo.session.value.loggedIn) toast = "收藏需要先登录"
            else if (aid <= 0) toast = "还没有稿件号，暂时不能收藏"
            else if (!favBusy && !supportBusy) favOpen = true
        }

        fun openComments() {
            if (expandedStage) stagePanel = if (stagePanel == "comments") null else "comments"
            else panel = "comments"
            queuePanelOpen = false
            chrome = true
        }

        @Composable
        fun Stage(modifier: Modifier) {
        val window = LocalWindowSize.current
        val windowHeight = window.height
        val landscape = !desktop && window.width > windowHeight
        BoxWithConstraints(modifier) {
            val fillStage = expandedStage || splitPlayer
            val compactChrome = maxWidth < 760.dp
            val stageHeight = if (fillStage) {
                if (maxHeight == androidx.compose.ui.unit.Dp.Infinity) 300.dp else maxHeight
            } else {
                minOf(maxWidth / stageRatio, (windowHeight * .56f).coerceIn(172.dp, 450.dp))
            }
            val inlineVolume = desktop && maxWidth >= 650.dp
            val transportClearance = if (liveRoom != null) InlineTransportClearance else StackedTransportClearance
            val editorSpace = if (desktop && dmBarOpen) minOf(DanmakuEditorHeight, (stageHeight - transportClearance).coerceAtLeast(0.dp)) else 0.dp
            val chromeInset = minOf(transportClearance + editorSpace, (stageHeight - 44.dp).coerceAtLeast(0.dp))
            val transportInsets = if (fullscreen) Modifier.displayCutoutPadding().navigationBarsPadding() else Modifier
            val bottomShade = minOf(
                if (desktop) transportClearance else transportClearance * 1.32f, stageHeight * .57f,
            )
            LaunchedEffect(inlineVolume, showChrome) {
                if (inlineVolume || !showChrome) volumeMenuOpen = false
            }
            val onVolumeWheel by rememberUpdatedState<(Float, Long) -> Boolean> { delta, atMs ->
                if (menusOpen || controlsLocked || inPip) {
                    volumeWheel.reset()
                    false
                } else {
                    val steps = volumeWheel.scroll(-delta, holdBoost, atMs)
                    if (steps != 0) {
                        if (holdBoost) hint = changeHoldSpeed(if (steps > 0) 1 else -1)
                        else stepVolume(steps)
                    }
                    true
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .clipToBounds()
                    .background(AliColors.StageMedia)
                    .then(
                        if (!desktop) Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                touchingStage = true
                                try {
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    touchingStage = false
                                }
                            }
                        } else Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type == PointerEventType.Exit) volumeWheel.reset()
                                    if (event.type != PointerEventType.Scroll) continue
                                    val change = event.changes.firstOrNull() ?: continue
                                    val dy = change.scrollDelta.y
                                    if (!change.isConsumed && dy != 0f && onVolumeWheel(dy, change.uptimeMillis)) change.consume()
                                }
                            }
                        },
                    )
                    .then(
                        if (!desktop || controlsLocked || inPip) Modifier
                        else Modifier.pointerInput(Unit) {
                            var lastMouse = Offset.Unspecified
                            try {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        when (event.type) {
                                            PointerEventType.Exit -> pointerAtTop = false
                                            PointerEventType.Enter, PointerEventType.Move, PointerEventType.Release -> {
                                                val mouse = event.changes.firstOrNull { it.type == PointerType.Mouse && !it.pressed }
                                                if (mouse != null && (mouse.position != lastMouse || event.type == PointerEventType.Release)) {
                                                    lastMouse = mouse.position
                                                    val y = mouse.position.y
                                                    pointerAtTop = y <= minOf(80.dp.toPx(), size.height * .35f)
                                                    lastPointerMotion = pointerClock.elapsedNow().inWholeMilliseconds
                                                    chrome = true
                                                }
                                            }
                                        }
                                    }
                                }
                            } finally {
                                pointerAtTop = false
                            }
                        },
                    ),
            ) {
            VideoSurface(engine, Modifier.fillMaxSize(), scale = settings.playerScale)
            if (showPoster) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
            if (!clearScreen && (bvid != null && info != null || liveRoom != null || cachedPlayback.danmaku.isNotEmpty()) && settings.danmakuEnabled) {
                if (!listening) {
                    DanmakuOverlay(
                        engine,
                        if (local == null) danmaku else cachedPlayback.danmaku,
                        settings,
                        avoidCorners = showCorners,
                        frozen = buffering || scrubbing,
                        live = liveRoom != null,
                    )
                }
            }
            if ((bvid != null || local != null) && !listening && liveRoom == null) {
                SubtitleOverlay(
                    engine = engine,
                    cues = if (local == null) subtitleCues else selectedCachedSubtitle?.cues.orEmpty(),
                    delaySec = settings.subtitleDelaySec,
                    visible = settings.subtitleEnabled,
                    fontSp = settings.subtitleFontSp,
                    bottomPercent = settings.subtitleBottomPercent,
                    // 控制栏显示时字幕上移一点，不被工具条压住。
                    modifier = (if (showChrome) transportInsets else Modifier)
                        .padding(bottom = if (showChrome) chromeInset else 0.dp),
                )
            }
            if (!controlsLocked && (bvid != null || liveRoom != null || local != null)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (!gesturesReady) Modifier
                            else Modifier.pointerInput(baseSpeed, liveRoom, desktop, brightnessOk, startedTag, gestureSeekSeconds, overlayPanel) {
                                var lastTap = -1L
                                var lastPosition = androidx.compose.ui.geometry.Offset.Zero
                                var tapJob: kotlinx.coroutines.Job? = null
                                var hintJob: kotlinx.coroutines.Job? = null
                                var gestureHint: String? = null
                                val tapWindow = viewConfiguration.doubleTapTimeoutMillis.coerceAtMost(250L)
                                val slop = viewConfiguration.touchSlop

                                fun clearGestureHint() {
                                    hintJob?.cancel()
                                    if (hint == gestureHint) hint = null
                                    gestureHint = null
                                }

                                fun showHint(text: String, linger: Boolean = false) {
                                    hintJob?.cancel()
                                    hint = text
                                    gestureHint = text
                                    if (linger) {
                                        hintJob = scope.launch {
                                            kotlinx.coroutines.delay(800)
                                            if (hint == text) hint = null
                                            gestureHint = null
                                        }
                                    }
                                }

                                try {
                                    awaitEachGesture {
                                        val down = awaitFirstDown()
                                        val origin = down.position
                                        val media = engine.mediaTag
                                        var drag: PlayerSurfaceDrag? = null
                                        var holding = false
                                        var seekOutside = false
                                        var seekDrag = 0f
                                        var startPos = engine.currentPosition
                                        var pendingSeek = startPos
                                        val startVolume = playerVolumePercent(AppGraph.repo.settings.value.playerVolume)
                                        val startBrightness = windowBrightness()
                                        val hold = if (!desktop && liveRoom == null) {
                                            scope.launch {
                                                kotlinx.coroutines.delay(320)
                                                if (drag == null && engine.mediaTag == media) {
                                                    tapJob?.cancel()
                                                    lastTap = -1L
                                                    holding = true
                                                    showHint(holdSpeedHint(applyHoldSpeed()))
                                                }
                                            }
                                        } else null
                                        var holdStep = 0
                                        var release: PointerInputChange? = null
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (change.isConsumed || engine.mediaTag != media ||
                                                    event.changes.any { it.id != down.id && it.pressed }
                                                ) break
                                                val p = change.position
                                                val outside = p.x !in 0f..size.width.toFloat() || p.y !in 0f..size.height.toFloat()
                                                if (!change.pressed) {
                                                    if (!outside && !seekOutside) release = change
                                                    break
                                                }
                                                val dx = p.x - origin.x
                                                val dy = p.y - origin.y
                                                if (holding) {
                                                    val step = (dx / 64.dp.toPx()).toInt()
                                                    if (step != holdStep) {
                                                        showHint(changeHoldSpeed(if (step > holdStep) 1 else -1))
                                                        holdStep = step
                                                    }
                                                    change.consume()
                                                    continue
                                                }
                                                val stepX = p.x - change.previousPosition.x
                                                if (drag == null && (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop)) {
                                                    hold?.cancel()
                                                    tapJob?.cancel()
                                                    lastTap = -1L
                                                    drag = when {
                                                        kotlin.math.abs(dx) > kotlin.math.abs(dy) -> PlayerSurfaceDrag.Seek
                                                        origin.x < size.width / 2f && brightnessOk -> PlayerSurfaceDrag.Brightness
                                                        else -> PlayerSurfaceDrag.Volume
                                                    }
                                                    seekDrag = dx - stepX
                                                    startPos = engine.currentPosition
                                                }
                                                if (liveRoom != null) continue
                                                val activeDrag = drag ?: continue
                                                change.consume()
                                                when (activeDrag) {
                                                    PlayerSurfaceDrag.Seek -> {
                                                        if (!outside && !seekOutside) seekDrag += stepX
                                                        seekOutside = outside
                                                        val duration = engine.duration.coerceAtLeast(1L)
                                                        val delta = (seekDrag / size.width.coerceAtLeast(1) * 90_000f).toLong()
                                                        pendingSeek = (startPos + delta).coerceIn(0L, duration)
                                                        showHint(if (outside) "松手取消定位" else "滑到 ${clock(pendingSeek)}")
                                                    }
                                                    PlayerSurfaceDrag.Brightness -> {
                                                        val next = (startBrightness - dy / size.height.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                                                        setWindowBrightness(next)
                                                        showHint("亮度 ${(next * 100).toInt()}")
                                                    }
                                                    PlayerSurfaceDrag.Volume -> {
                                                        val delta = (dy * 100 / size.height.coerceAtLeast(1)).roundToInt()
                                                        setVolume(startVolume - delta, showFeedback = true)
                                                    }
                                                }
                                            }
                                        } finally {
                                            hold?.cancel()
                                            if (holding) speed = baseSpeed
                                            if (holding || drag != null && release == null) clearGestureHint()
                                        }
                                        val up = release ?: return@awaitEachGesture
                                        if (holding || engine.mediaTag != media) return@awaitEachGesture
                                        if (drag != null) {
                                            if (liveRoom == null && drag == PlayerSurfaceDrag.Seek) {
                                                userSeek(pendingSeek)
                                                showHint("滑到 ${clock(pendingSeek)}", linger = true)
                                            } else if (gestureHint != null) {
                                                showHint(gestureHint.orEmpty(), linger = true)
                                            }
                                            return@awaitEachGesture
                                        }
                                        val paired = liveRoom == null && lastTap >= 0L &&
                                            up.uptimeMillis - lastTap in 1..tapWindow &&
                                            (up.position - lastPosition).getDistance() <= 48.dp.toPx()
                                        tapJob?.cancel()
                                        if (paired) {
                                            lastTap = -1L
                                            val x = up.position.x
                                            when {
                                                desktop -> toggleFullscreen()
                                                x < size.width / 3f -> {
                                                    seekTo((engine.currentPosition - gestureSeekSeconds * 1000L).coerceAtLeast(0L))
                                                    showFeedback(PlaybackCue.Rewind)
                                                }
                                                x > size.width * 2f / 3f -> {
                                                    seekTo(engine.currentPosition + gestureSeekSeconds * 1000L)
                                                    showFeedback(PlaybackCue.Forward)
                                                }
                                                else -> togglePlayback()
                                            }
                                        } else if (liveRoom != null) {
                                            chrome = !chrome
                                        } else {
                                            lastTap = up.uptimeMillis
                                            lastPosition = up.position
                                            tapJob = scope.launch {
                                                kotlinx.coroutines.delay(tapWindow)
                                                lastTap = -1L
                                                if (engine.mediaTag == media) {
                                                    if (desktop) {
                                                        togglePlayback()
                                                        chrome = true
                                                    } else if (overlayPanel) {
                                                        stagePanel = null
                                                        chrome = true
                                                    } else {
                                                        chrome = !chrome
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } finally {
                                    tapJob?.cancel()
                                    clearGestureHint()
                                }
                            }
                        ),
                )
            }
            if (controlsLocked && !app.ailiaili.core.data.inPip()) {
                AliStageIconButton(
                    Icons.Filled.Lock,
                    "解锁播放控件",
                    onClick = ::unlockControls,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                    onMedia = true,
                    emphasized = true,
                )
            }
            if (listening && error == null && !ended) {
                ListeningPanel(cover, title, listenClock, playing, listenBuffering || buffering)
            }
            val cue = feedback
            val waiting = if (info == null) local == null && livePlayInfo == null else buffering
            if (cue != null) {
                androidx.compose.runtime.key(feedbackTick) {
                    PlayerFeedback(cue, gestureSeekSeconds, visible = error == null && !ended) { feedback = null }
                }
            } else if (waiting && error == null && !ended && !listening) {
                PlayerWaitIndicator()
            }
            if (!inPip && !controlsLocked) {
                val showOutcome = outcomeVisible()
                if (showOutcome) Outcome()
                val notice = seekNotice?.takeIf { hint == null && toast == null && !showOutcome }
                val message = hint ?: toast ?: notice?.message
                val noticeLane = Modifier.align(Alignment.BottomCenter).then(transportInsets)
                    .padding(bottom = if (showChrome) chromeInset else 24.dp)
                if (volumeFeedbackTick != 0 && !showOutcome && !dockComposer) {
                    PlayerVolumeFeedback(volumePercent, noticeLane)
                } else if (!dockComposer && message != null && (!showOutcome || hint == null)) {
                    PlayerNotice(
                        message = message,
                        action = notice?.action,
                        interaction = noticeInteraction,
                        modifier = noticeLane,
                        onAction = { if (notice != null) seekTo(notice.position) },
                    )
                }
            }
            PlayerChromeEdge(
                visible = showCorners,
                top = true,
                feathered = landscape,
                shadeHeight = if (landscape) minOf(88.dp, stageHeight * .42f) else 0.dp,
                hideImmediately = controlsLocked || inPip,
                modifier = Modifier.align(Alignment.TopStart)
                    .onFocusChanged { topControlFocused = it.hasFocus }.focusGroup(),
            ) {
                PlayerTopControls(
                    onBack = {
                        when {
                            queuePanelOpen -> queuePanelOpen = false
                            stagePanel != null -> stagePanel = null
                            fullscreen -> fullscreen = false
                            theater -> toggleTheater()
                            else -> leavePlayer()
                        }
                    },
                    modifier = if (fullscreen) Modifier.displayCutoutPadding().navigationBarsPadding().statusBarsPadding() else Modifier,
                    playbackHistory = playbackHistory,
                    landscape = if (!landscape) null else ({
                        PlayerLandscapeHeader(title, rememberPlayerBattery(), Modifier.weight(1f)) {
                            val video = detail
                            if (video != null && liveRoom == null && local == null) {
                                fun count(value: Long) = value.takeIf { it > 0 || it == 0L && video.hasFullStats }
                                PlayerCountAction(Icons.Rounded.ThumbUp,
                                    if (liked) "取消点赞" else "点赞", count(video.likeCount), liked, !supportBusy, ::toggleLike)
                                PlayerCountAction(Icons.Rounded.ChatBubble, if (fullscreen) "全屏评论" else "评论",
                                    count(remainingCommentTotal), (if (expandedStage) stagePanel else panel) == "comments",
                                    onClick = ::openComments)
                                PlayerCountAction(Icons.Rounded.Star,
                                    if (favored) "管理收藏" else "收藏", count(video.favoriteCount), favored, !favBusy && !supportBusy, ::openFavorite)
                                PlayerCountAction(Icons.Rounded.Share, "转发", count(video.shareCount), onClick = showShare)
                            }
                        }
                    }),
                    trailing = {
                        if (desktop && !fullscreen && !listening) {
                            PlayerShortcutButton(
                                Icons.Filled.PictureInPictureAlt,
                                "置顶小窗播放", DesktopShortcut.MiniPlayer,
                                onClick = ::toggleMiniPlayer,
                                topControl = true,
                                overVideo = true,
                            )
                        }
                        if (!landscape && expandedStage && detail != null && liveRoom == null && local == null) {
                            val commentIcon = Icons.AutoMirrored.Filled.Comment
                            AliStageIconButton(
                                commentIcon,
                                if (fullscreen) "全屏评论" else "影院评论",
                                modifier = Modifier.playerTopContrast(commentIcon),
                                onClick = ::openComments,
                                selected = stagePanel == "comments",
                                overVideo = true,
                            )
                        }
                    },
                )
            }
            PlayerChromeEdge(
                visible = showChrome,
                top = false,
                onHidden = { seekReturn = null },
                shadeHeight = bottomShade,
                feathered = !desktop,
                hideImmediately = controlsLocked || inPip,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .onFocusChanged { bottomControlFocused = it.hasFocus }.focusGroup(),
            ) {
                PlayerTransport(
                    engine = engine,
                    live = liveRoom != null,
                    playing = playing,
                    ended = ended && liveRoom == null,
                    onScrubbing = { scrubbing = it },
                    onSeek = { userSeek(it) },
                    returnOrigin = seekReturn?.takeIf {
                        it.tag == startedTag && !ended && !menusOpen && !scrubbing && error == null
                    },
                    onReturn = { userSeek(it, rememberOrigin = false) },
                    onTogglePlay = ::togglePlayback,
                    volumeControl = {
                        PlayerVolumeControl(
                            percent = volumePercent,
                            inline = inlineVolume,
                            menuOpen = volumeMenuOpen,
                            onMenuOpen = { open ->
                                volumeMenuOpen = open
                                if (open && dmBarOpen) closeComposer()
                            },
                            onMute = { toggleMute(showFeedback = false) },
                            onVolumeChange = { setVolume(it) },
                            sliderInteraction = volumeInteraction,
                        )
                    },
                    marks = if (settings.sponsorBlock) activeMarks else emptyList(),
                    chapters = if (local == null) chapters else cachedPlayback.chapters,
                    chaptersOpen = chaptersOpen,
                    onChaptersOpen = { chaptersOpen = it },
                    shot = shot,
                    abRange = if (abA >= 0 && abB > abA + 1_000) abA to abB else null,
                    fullscreen = fullscreen,
                    compact = compactChrome,
                    mediaKey = startedTag,
                    speed = speed,
                    notes = currentNotes,
                    onJump = ::openJump,
                    theater = theater,
                    onTheater = if (desktop && !fullscreen) ::toggleTheater else null,
                    actions = { width ->
                        val index = if (hasParts) partIndex else episodeIndex
                        val count = if (hasParts) parts.size else detail?.episodes.orEmpty().size
                        val canSelect = hasParts || hasCollection
                        val canSend = !clearScreen && liveRoom == null && local == null && bvid != null
                        val canChooseQuality = if (liveRoom == null) !info?.qualities.isNullOrEmpty() else (livePlayInfo?.qualities?.size ?: 0) > 1
                        val hasSubtitles = liveRoom == null && subtitleChoices.isNotEmpty()
                        val qualityLabel = if (liveRoom == null) qnLabel(info?.actualQn ?: settings.defaultQn)
                            else livePlayInfo?.qualities?.firstOrNull { it.qn == livePlayInfo?.currentQn }?.label ?: "清晰度"
                        val bar = PlayerBarLayout(
                            width, canSend, canSelect, index >= 0 && index < count - 1, liveRoom == null,
                            canChooseQuality, hasSubtitles, playQueue.size > 1,
                        )
                        fun showSpeed() {
                            speedOpen = true
                        }
                        fun toggleComposer() {
                            if (dmBarOpen) closeComposer() else {
                                if (!desktop) {
                                    stagePanel = null
                                    queuePanelOpen = false
                                }
                                dmBarOpen = true
                                volumeMenuOpen = false
                                chrome = true
                            }
                        }
                        val selected = if (expandedStage) stagePanel == "season" else panel == "season" && !queuePanelOpen
                        fun toggleSelection() {
                            queuePanelOpen = false
                            if (expandedStage) stagePanel = if (selected) null else "season"
                            else panel = if (selected) "intro" else "season"
                        }
                        fun toggleQueue() {
                            queuePanelOpen = !queuePanelOpen
                            if (queuePanelOpen) stagePanel = null
                        }
                        val queueLabel = if (seasonQueue) "选集" else "队列"
                        val canSetDanmaku = bvid != null || liveRoom != null || cachedPlayback.danmaku.isNotEmpty()
                        val sendHint = when {
                            dmBarOpen -> "收起弹幕输入"
                            dmDraft.isNotEmpty() -> "继续编辑弹幕草稿"
                            else -> "发弹幕"
                        }
                        if (bar.danmaku) {
                            if (clearScreen) {
                                PlayerShortcutButton(Icons.Filled.CenterFocusStrong, "退出清屏", DesktopShortcut.ClearScreen,
                                    ::toggleDanmaku, selected = true)
                            } else DanmakuButton(
                                settings.danmakuEnabled,
                                onSettings = if (canSetDanmaku) ({ danmakuSettingsOpen = true }) else null,
                                onToggle = ::toggleDanmaku,
                            )
                        }
                        if (bar.sendText) {
                            PlayerControlLabel("发弹幕", ::toggleComposer, active = dmBarOpen, minWidth = 66.dp,
                                hint = sendHint, draft = !dmBarOpen && dmDraft.isNotEmpty())
                        } else if (bar.send) {
                            PlayerControlHint(sendHint) {
                                AliStageIconButton(Icons.Filled.Edit, sendHint, ::toggleComposer,
                                    selected = dmBarOpen || dmDraft.isNotEmpty(), overVideo = true)
                            }
                        }
                        val room = liveRoom
                        val liveInfo = livePlayInfo
                        val inf = info
                        if (canChooseQuality) {
                            Box {
                                if (bar.quality) PlayerControlLabel(qualityLabel, { qualityOpen = true },
                                    active = qualityOpen, minWidth = 88.dp, hint = "切换画质 · $qualityLabel")
                                val choices = if (room == null) inf?.qualities.orEmpty() else
                                    liveInfo?.qualities.orEmpty().map { Quality(it.qn, it.label) }
                                PlayerQualityMenu(
                                    expanded = qualityOpen, choices = choices,
                                    current = (if (room == null) inf?.actualQn else liveInfo?.currentQn) ?: 0,
                                    preferred = settings.defaultQn.takeIf { room == null },
                                    onDismiss = { qualityOpen = false },
                                ) { qn ->
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
                                    if (room == null) {
                                        val d = detail ?: return@PlayerQualityMenu
                                        AppGraph.repo.updateSettings { it.copy(defaultQn = qn) }
                                        if (inf?.actualQn != qn) {
                                            start(d.bvid, page?.cid ?: d.cid, engine.currentPosition,
                                                page?.durationSec ?: d.durationSec, changingQuality = true)
                                        }
                                    } else scope.launch {
                                        AppGraph.repo.livePlay(room, qn).onSuccess { got ->
                                            runCatching { engine.playLive(got.url) }.onSuccess {
                                                livePlayInfo = got
                                                val label = got.qualities.firstOrNull { it.qn == got.currentQn }?.label
                                                toast = label?.let { "已切换至 $it" } ?: "画质已切换"
                                            }.onFailure {
                                                ensureActive()
                                                toast = it.message ?: "切换清晰度失败"
                                            }
                                        }.onFailure { toast = it.message ?: "切换清晰度失败" }
                                    }
                                }
                            }
                        }
                        if (liveRoom == null) {
                            Box {
                                if (bar.speed) PlayerControlLabel(speedLabel(speed), ::showSpeed,
                                    active = speedOpen || speed != 1f, minWidth = 66.dp, hint = "播放速度 · ${speedLabel(speed)}")
                                PlayerSpeedMenu(
                                    expanded = speedOpen, speed = speed,
                                    remainingMs = { (engine.duration - engine.currentPosition).coerceAtLeast(0L) },
                                    onDismiss = { speedOpen = false },
                                ) { value ->
                                    if (value != baseSpeed) {
                                        speed = value
                                        baseSpeed = value
                                        AppGraph.repo.updateSettings { it.copy(playbackSpeed = value) }
                                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
                                    }
                                }
                            }
                        }
                        if (liveRoom == null && subtitleChoices.isNotEmpty()) {
                            Box {
                                if (bar.subtitles) PlayerControlLabel("字幕", { subtitleOpen = true }, active = settings.subtitleEnabled || subtitleOpen, minWidth = 50.dp)
                                PlayerGlassMenu(expanded = subtitleOpen, onDismissRequest = { subtitleOpen = false }, above = true) {
                                    PlayerGlassMenuItem(
                                        label = (if (settings.subtitleEnabled) "关闭字幕" else "开启字幕") + shortcutHint(DesktopShortcut.Subtitle),
                                        onClick = {
                                            subtitleOpen = false
                                            AppGraph.repo.updateSettings { it.copy(subtitleEnabled = !it.subtitleEnabled) }
                                        },
                                    )
                                    val availableCues = if (local == null) subtitleCues else selectedCachedSubtitle?.cues.orEmpty()
                                    if (availableCues.isNotEmpty()) {
                                        PlayerGlassMenuItem(
                                            label = "查找台词 · ${availableCues.size} 句",
                                            onClick = {
                                                subtitleOpen = false
                                                transcriptOpen = true
                                            },
                                        )
                                    }
                                    PlayerGlassDivider()
                                    subtitleChoices.forEach { track ->
                                        AliStageMenuOption(
                                            label = track.label + if (track.ai) "（AI）" else "",
                                            selected = settings.subtitleEnabled && track.lan == (selectedCachedSubtitle?.track?.lan ?: subtitleLan),
                                            onClick = {
                                                subtitleOpen = false
                                                subtitleLan = track.lan
                                                subtitleCues = emptyList()
                                                AppGraph.repo.updateSettings {
                                                    it.copy(subtitleLan = track.lan, subtitleEnabled = true)
                                                }
                                                val targetCid = playingCid()
                                                if (local == null) scope.launch {
                                                    val result = AppGraph.repo.subtitleCues(track.url)
                                                    if (playingCid() != targetCid || subtitleLan != track.lan) return@launch
                                                    result.onSuccess { subtitleCues = it }.onFailure { toast = it.message ?: "字幕加载失败" }
                                                }
                                            },
                                        )
                                    }
                                    PlayerGlassDivider()
                                    PlayerGlassMenuItem(
                                        label = "提前 0.2s" + shortcutHint(DesktopShortcut.SubtitleEarlier),
                                        onClick = {
                                            val next = ((settings.subtitleDelaySec - 0.2) * 10).roundToInt() / 10.0
                                            AppGraph.repo.updateSettings { it.copy(subtitleDelaySec = next.coerceIn(-5.0, 5.0)) }
                                        },
                                    )
                                    PlayerGlassMenuItem(
                                        label = "延后 0.2s" + shortcutHint(DesktopShortcut.SubtitleLater),
                                        onClick = {
                                            val next = ((settings.subtitleDelaySec + 0.2) * 10).roundToInt() / 10.0
                                            AppGraph.repo.updateSettings { it.copy(subtitleDelaySec = next.coerceIn(-5.0, 5.0)) }
                                        },
                                    )
                                    if (settings.subtitleDelaySec != 0.0) {
                                        PlayerGlassMenuItem(
                                            label = "重置延迟（当前 ${settings.subtitleDelaySec}s）",
                                            onClick = {
                                                subtitleOpen = false
                                                AppGraph.repo.updateSettings { it.copy(subtitleDelaySec = 0.0) }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (bar.selection) {
                            val label = if (bar.selectionCount && index >= 0) "$selectionLabel ${index + 1}/$count" else selectionLabel
                            PlayerControlLabel(label, ::toggleSelection, active = selected, minWidth = if (bar.selectionCount) 112.dp else 50.dp)
                            if (bar.advance) {
                                AliStageIconButton(Icons.Filled.SkipNext, if (hasParts) "下一分集" else "合集下一集", {
                                    if (hasParts) openPart(parts[index + 1])
                                    else detail?.episodes?.getOrNull(index + 1)?.let(::openEpisode)
                                }, overVideo = true)
                            }
                        }
                        if (bar.queue) {
                            val label = if (bar.queueCount) "$queueLabel ${curQueueIndex + 1}/${playQueue.size}" else queueLabel
                            PlayerControlLabel(label, ::toggleQueue, active = queuePanelOpen, minWidth = if (bar.queueCount) 112.dp else 50.dp)
                        }
                        Box {
                            PlayerControlHint("更多播放选项") {
                                AliStageIconButton(Icons.Filled.MoreHoriz, "更多播放选项",
                                    onClick = { playbackOptionsOpen = true }, selected = playbackOptionsOpen,
                                    overVideo = true, iconSize = 24.dp)
                            }
                            PlayerGlassMenu(
                                playbackOptionsOpen, { playbackOptionsOpen = false },
                                Modifier.width(320.dp).heightIn(max = (stageHeight - 56.dp).coerceIn(220.dp, 460.dp)),
                                above = true,
                            ) {
                                fun choose(action: () -> Unit) {
                                    playbackOptionsOpen = false
                                    action()
                                }
                                fun keyHint(key: DesktopShortcut) = if (desktop) settings.desktopShortcuts.shortcutLabel(key) else null
                                val momentBvid = startedBvid
                                if (liveRoom == null) {
                                    PlayerToolGrid {
                                        if (local == null && momentBvid != null && startedCid == playingCid() &&
                                            detail?.bvid == momentBvid && engine.mediaTag == startedTag
                                        ) {
                                            PlayerTool(Icons.Filled.BookmarkAdd, "记下此刻") { choose { markMoment() } }
                                            PlayerTool(Icons.Filled.Link, "复制时间链接") {
                                                choose {
                                                    val position = engine.currentPosition.coerceAtLeast(0L)
                                                    clipboard.setText(AnnotatedString(videoMomentUrl(momentBvid, page?.page ?: 1, position)))
                                                    toast = "已复制 ${clock(position)} 的播放链接"
                                                }
                                            }
                                        }
                                        PlayerTool(Icons.Rounded.CameraAlt, "截图") {
                                            choose {
                                                scope.launch {
                                                    val name = (detail?.title ?: seedTitle).take(40)
                                                    toast = runCatching { engine.snapshot(name) }.getOrNull() ?: "截图失败，画面可能还没就绪"
                                                }
                                            }
                                        }
                                    }
                                    PlayerGlassDivider()
                                }
                                PlayerOptionsGrid {
                                    if (!bar.danmaku && !clearScreen) {
                                        PlayerOption(Icons.AutoMirrored.Filled.Comment, if (settings.danmakuEnabled) "关闭弹幕" else "打开弹幕") {
                                            choose(::toggleDanmaku)
                                        }
                                    }
                                    if (canSend && !bar.send) PlayerOption(Icons.Filled.Edit, sendHint) { choose(::toggleComposer) }
                                    if (canChooseQuality && !bar.quality) PlayerOption(Icons.Rounded.HighQuality, "画质", qualityLabel) {
                                        choose { qualityOpen = true }
                                    }
                                    if (liveRoom == null && !bar.speed) PlayerOption(Icons.Rounded.Speed, "播放速度", speedLabel(speed)) {
                                        choose(::showSpeed)
                                    }
                                    if (hasSubtitles && !bar.subtitles) PlayerOption(Icons.Rounded.Subtitles, "字幕") {
                                        choose { subtitleOpen = true }
                                    }
                                    if (canSelect && !bar.selection) PlayerOption(Icons.AutoMirrored.Rounded.PlaylistPlay, selectionLabel) {
                                        choose(::toggleSelection)
                                    }
                                    if (playQueue.size > 1 && !bar.queue) PlayerOption(Icons.AutoMirrored.Rounded.PlaylistPlay, queueLabel) {
                                        choose(::toggleQueue)
                                    }
                                    if (canSetDanmaku) PlayerOption(Icons.Rounded.Tune, "弹幕设置") {
                                        choose { danmakuSettingsOpen = true }
                                    }
                                    PlayerOption(Icons.Filled.CenterFocusStrong, if (clearScreen) "退出清屏" else "清屏模式",
                                        shortcut = keyHint(DesktopShortcut.ClearScreen)) { choose(::toggleClearScreen) }
                                    PlayerOption(Icons.Rounded.AspectRatio, "画面比例", settings.playerScale.label) {
                                        choose { scaleOpen = true }
                                    }
                                    if (fullscreen) PlayerOption(Icons.Filled.Lock, "锁定播放控件") {
                                        choose {
                                            cancelSeekHold()
                                            controlsLocked = true
                                        }
                                    }
                                    if (liveRoom == null && local == null && inf != null) {
                                        PlayerOption(if (listening) Icons.Rounded.Videocam else Icons.Rounded.Headphones,
                                            if (listening) "返回视频画面" else "听视频", enabled = canSwitchListening) {
                                            choose(::toggleListening)
                                        }
                                    }
                                    if (inf != null && inf.audioQualities.size > 1) {
                                        PlayerOption(Icons.Rounded.GraphicEq, "音质", inf.audioQualities.firstOrNull { it.id == inf.audioQn }?.label) {
                                            choose { audioOpen = true }
                                        }
                                    }
                                    if (liveRoom == null) {
                                        PlayerOption(Icons.Filled.Schedule, "跳转到时间", shortcut = keyHint(DesktopShortcut.JumpToTime)) {
                                            choose(::openJump)
                                        }
                                        val loop = when {
                                            abA >= 0 && abB > abA -> "已开启"
                                            abA >= 0 -> "已设 A 点"
                                            else -> null
                                        }
                                        PlayerOption(Icons.Rounded.Repeat, "A–B 循环", loop) { choose { abOpen = true } }
                                    }
                                    val timer = if (sleepMinutes < 0) null else sleepRemainText.ifBlank { "已开启" }
                                    PlayerOption(Icons.Rounded.Timer, "睡眠定时", timer) { choose { sleepOpen = true } }
                                    PlayerOption(Icons.Rounded.Info, "播放信息") { choose { playbackInfoOpen = true } }
                                }
                            }
                            if (inf != null && inf.audioQualities.size > 1) {
                                PlayerGlassMenu(expanded = audioOpen, onDismissRequest = { audioOpen = false }, above = true) {
                                    inf.audioQualities.forEach { quality ->
                                        AliStageMenuOption(
                                            label = quality.label, selected = quality.id == inf.audioQn,
                                            onClick = {
                                                audioOpen = false
                                                if (quality.id == inf.audioQn) return@AliStageMenuOption
                                                val pos = engine.currentPosition
                                                val next = inf.copy(audioUrl = quality.url, audioQn = quality.id)
                                                scope.launch {
                                                    val keepPaused = !engine.isPlaying && !engine.isBuffering
                                                    val switched = runCatching {
                                                        engine.play(next, pos, audioOnly = listening)
                                                        if (keepPaused) engine.pause()
                                                    }
                                                    ensureActive()
                                                    switched.onSuccess {
                                                        info = next
                                                        toast = "音质已切换为 ${quality.label}"
                                                    }.onFailure {
                                                        toast = it.message ?: "切换音质失败"
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            if (liveRoom == null) {
                                PlayerGlassMenu(expanded = abOpen, onDismissRequest = { abOpen = false }, above = true) {
                                    PlayerGlassMenuItem(
                                        label = if (abA >= 0) "重设 A 点（${clock(abA)}）" else "设为 A 点",
                                        onClick = {
                                            abOpen = false
                                            abA = engine.currentPosition
                                            if (abB >= 0 && abB <= abA + 1_000) abB = -1L
                                            toast = "A 点已设在 ${clock(abA)}"
                                        },
                                    )
                                    PlayerGlassMenuItem(
                                        enabled = abA >= 0,
                                        label = if (abB > abA) "重设 B 点（${clock(abB)}）" else "设为 B 点",
                                        onClick = {
                                            abOpen = false
                                            val pos = engine.currentPosition
                                            if (pos <= abA + 1_000) {
                                                toast = "B 点要在 A 点之后至少 1 秒"
                                            } else {
                                                abB = pos
                                                toast = "A-B 循环已开启"
                                            }
                                        },
                                    )
                                    if (abA >= 0 || abB >= 0) {
                                        PlayerGlassDivider()
                                        PlayerGlassMenuItem(
                                            label = "清除循环",
                                            onClick = {
                                                abOpen = false
                                                abA = -1L
                                                abB = -1L
                                                toast = "已清除 A-B 循环"
                                            },
                                        )
                                    }
                                }
                            }
                            PlayerGlassMenu(expanded = sleepOpen, onDismissRequest = { sleepOpen = false }, above = true) {
                                app.ailiaili.core.model.SLEEP_TIMER_OPTIONS.forEach { minutes ->
                                    if (minutes == 0 && (liveRoom != null || local != null)) return@forEach
                                    AliStageMenuOption(
                                        label = app.ailiaili.core.model.sleepTimerLabel(minutes),
                                        selected = sleepMinutes == minutes,
                                        onClick = {
                                            sleepOpen = false
                                            sleepMinutes = minutes
                                            sleepDeadline = if (minutes > 0) epochMs() + minutes * 60_000L else 0L
                                            toast = if (minutes == 0) "将在播完当前视频后暂停" else "将在 $minutes 分钟后暂停播放"
                                        },
                                    )
                                }
                                if (sleepMinutes >= 0) {
                                    PlayerGlassDivider()
                                    PlayerGlassMenuItem(
                                        label = "取消定时",
                                        onClick = {
                                            sleepOpen = false
                                            sleepMinutes = -1
                                            sleepDeadline = 0L
                                            sleepRemainText = ""
                                            toast = "已取消定时关闭"
                                        },
                                    )
                                }
                            }
                        }
                    },
                    onToggleFullscreen = {
                        toggleFullscreen()
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    },
                    modifier = transportInsets,
                )
            }
            if (desktop && showChrome && dmBarOpen && liveRoom == null && local == null) {
                Composer(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(start = 10.dp, end = 10.dp, bottom = transportClearance)
                        .widthIn(max = 532.dp).fillMaxWidth(),
                )
            }
            }
        }
        }

        val underVideo = splitPlayer && liveRoom == null && local == null && stageRatio >= 1.2f

        @Composable
        fun Summary() {
            VideoHeader(
                title = title,
                detail = detail,
                onlineText = onlineText,
                onStats = { updated -> detail = detail?.withVideoStats(updated) },
                onMark = if (local == null && bvid != null && liveRoom == null) ({ markMoment() }) else null,
                onCopy = ::copyInfo,
            )
            val liveRoomNow = liveRoomInfo
            if (liveRoomNow != null && liveRoomNow.ownerName.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (liveRoomNow.ownerFace.isNotBlank()) {
                            AsyncImage(
                                model = liveRoomNow.ownerFace,
                                contentDescription = liveRoomNow.ownerName,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = liveRoomNow.ownerMid > 0) { onSpace(liveRoomNow.ownerMid) },
                                contentScale = ContentScale.Crop,
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                liveRoomNow.ownerName,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.clickable(enabled = liveRoomNow.ownerMid > 0) {
                                    onSpace(liveRoomNow.ownerMid)
                                },
                            )
                            if (liveRoomNow.area.isNotBlank()) {
                                Text(
                                    liveRoomNow.area,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (liveRoomNow.officialVerify.isNotBlank()) {
                                Text(
                                    liveRoomNow.officialVerify,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            MetaRow(
                                items = buildList {
                                    add(MetaSpec(Icons.Filled.Visibility, "${formatCount(liveRoomNow.online)} 人在看", MetricTone.Online))
                                    if (liveRoomNow.fans > 0) {
                                        add(MetaSpec(Icons.Filled.Person, "${formatCount(liveRoomNow.fans)} 粉丝", MetricTone.Favorite))
                                    } else {
                                        add(MetaSpec(Icons.Filled.Favorite, "${formatCount(liveRoomNow.attention)} 关注", MetricTone.Favorite))
                                    }
                                    val start = livePlayInfo?.liveStartSec ?: 0
                                    if (start > 0) {
                                        val minutes = ((epochMs() / 1000 - start) / 60).coerceAtLeast(0)
                                        val text = if (minutes >= 60) "已开播 ${minutes / 60} 小时 ${minutes % 60} 分" else "已开播 $minutes 分钟"
                                        add(MetaSpec(Icons.Filled.Schedule, text, MetricTone.Neutral))
                                    }
                                },
                                maxItems = 3,
                            )
                        }
                        val liveMid = liveRoomNow.ownerMid
                        val liveMine = AppGraph.repo.session.collectAsState().value.dedeUserId?.toLongOrNull()
                        if (liveMid > 0 && liveMid != liveMine) {
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(onClick = {
                                scope.launch {
                                    val next = !followed
                                    AppGraph.repo.follow(liveMid, next).onSuccess {
                                        followed = next
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        toast = if (next) "已关注主播" else "已取消关注"
                                    }.onFailure { toast = it.message ?: "关注失败" }
                                }
                            }) { Text(if (followed) "已关注" else "关注") }
                        }
                    }
                }
            }
            val owner = detail?.owner?.ifBlank { null } ?: seedAuthor.takeIf { videoKey == bvid }.orEmpty()
            val mid = ownerId
            val face = detail?.ownerFace?.ifBlank { null } ?: seedOwnerFace.takeIf { videoKey == bvid }.orEmpty()
            if (bvid != null) OverviewBar(
                creator = {
                    if (owner.isNotBlank()) VideoCreator(owner, face, mid, fans,
                        laterSession.dedeUserId?.toLongOrNull() == mid, followed, followBusy || detail == null,
                        onSpace, { avatarPreview = it }) {
                        if (!laterSession.loggedIn) toast = "请先登录后再关注"
                        else if (!followBusy) {
                            val next = !followed
                            val account = laterSession.accountKey
                            followBusy = true
                            scope.launch {
                                val result = AppGraph.repo.follow(mid, next)
                                followBusy = false
                                if (detail?.bvid != videoKey || AppGraph.repo.session.value.accountKey != account) return@launch
                                result.onSuccess {
                                    followed = next
                                    fans = fans?.let { (it + if (next) 1 else -1).coerceAtLeast(0L) }
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    toast = if (next) "已关注" else "已取消关注"
                                }.onFailure { toast = it.message ?: "关注失败" }
                            }
                        }
                    }
                },
                reactions = {
                    VideoReaction(Icons.Filled.ThumbUp, "点赞", detail?.likeCount ?: seedLikeCount, liked,
                        supportBusy, { openSupport(SupportMode.Combo) }, ::toggleLike)
                    VideoReaction(Icons.Filled.MonetizationOn, "投币", detail?.coinCount ?: seedCoinCount, coined,
                        supportBusy) { openSupport(SupportMode.Coin) }
                    VideoReaction(Icons.Filled.Star, "收藏", detail?.favoriteCount ?: seedFavoriteCount, favored, favBusy || supportBusy) {
                        openFavorite()
                    }
                },
                tools = { labeled ->
                    VideoTool(if (inLater) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                        if (inLater) "已加入" else "稍后", if (inLater) "移出稍后再看" else "加入稍后再看",
                        labeled, inLater, changingLater) {
                        val aid = detail?.aid ?: 0L
                        if (!AppGraph.repo.session.value.loggedIn) toast = "稍后再看需要先登录"
                        else if (aid <= 0) toast = "还没有稿件号，暂时不能加入稍后再看"
                        else if (!changingLater) {
                            changingLater = true
                            val owner = laterSession.accountKey
                            scope.launch {
                                val membership = AppGraph.repo.inWatchLater(aid)
                                if (currentVideo(aid, owner)) {
                                    membership.onSuccess { alreadySaved ->
                                        val result = if (alreadySaved) AppGraph.repo.removeWatchLater(aid) else AppGraph.repo.addWatchLater(aid)
                                        if (AppGraph.repo.session.value.accountKey == owner && detail?.aid == aid) {
                                            result.onSuccess {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                toast = if (alreadySaved) "已从稍后再看移出" else "已加入稍后再看"
                                            }.onFailure { toast = it.message ?: "稍后再看失败" }
                                        }
                                    }.onFailure { toast = it.message ?: "查询稍后再看状态失败" }
                                }
                                changingLater = false
                            }
                        }
                    }
                    VideoShareButton(if (labeled) Modifier.weight(1f) else Modifier, labeled, showShare)
                    VideoDownloadAction(videoKey ?: bvid, playingCid(), labeled, {
                        if (detail != null) cacheOpen = true else toast = "视频信息尚未就绪，请稍后再试"
                    })
                },
            )
            if (currentNotes.isNotEmpty()) {
                MomentStrip(currentNotes, { userSeek(it.playback.positionMs) }, { editingNote = it })
            }
        }

        @Composable
        fun Description() {
            key(videoKey) {
                VideoDescription(detail?.desc.orEmpty(), descReady, descFailed, tags, chapters,
                    if (canSeekCurrent() && engine.duration > 0) engine.duration
                    else (page?.durationSec?.takeIf { it > 0 } ?: detail?.durationSec ?: 0) * 1000L,
                    descOpen, { descOpen = it }, { descRetry++ }, ::copyInfo,
                    { onOpenVideo(VideoItem(bvid = it)) }, ::openUrl, onTag, { userSeek(it) })
            }
        }

        @Composable
        fun Details(modifier: Modifier) {
            val episodes = detail?.episodes.orEmpty()
            val activePanel = if (expandedStage) stagePanel else panel
            val showingSeason = activePanel == "season" && (hasParts || hasCollection)
            val shown = when {
                showingSeason -> "season"
                activePanel == "comments" -> "comments"
                else -> "intro"
            }
            val recommendations = underVideo && settings.showRelated
            Column(modifier.imePadding()) {
                if (liveRoom == null && local == null && !expandedStage) {
                    BiliContentTabs(
                        labels = listOf(
                            if (recommendations) "推荐" else "简介",
                            if (remainingCommentTotal > 0) "评论 ${formatCount(remainingCommentTotal)}" else "评论",
                        ),
                        selected = if (showingSeason) -1 else if (shown == "comments") 1 else 0,
                        onSelect = {
                            if (it == 0 && shown == "intro" && settings.showRelated) {
                                (if (browser.searching) browser.searchScroll else browser.scroll).requestScrollToItem(0)
                            }
                            if (it == 1 && shown == "comments" && !discussion.back()) {
                                val feed = discussion.feed
                                (if (discussion.filter.active) feed.filteredPosition else feed.position).requestScrollToItem(0)
                            }
                            panel = if (it == 0) "intro" else "comments"
                        },
                        actionLabel = if (hasParts || hasCollection) selectionLabel else null,
                        modifier = Modifier.padding(horizontal = 8.dp),
                        actionOn = showingSeason,
                        onAction = { panel = "season" },
                    )
                }
                if (showingSeason) {
                    var collection by remember(videoKey) { mutableStateOf(!hasParts) }
                    if (hasParts && hasCollection) {
                        AliStageTabs(
                            listOf("分集 ${parts.size}", "合集 ${episodes.size}"), if (collection) 1 else 0,
                            { collection = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = 10.dp), floating = true,
                        )
                    }
                    val sectionState = rememberSaveableStateHolder()
                    AliTabContent(hasParts && (!collection || !hasCollection), Modifier.fillMaxWidth().weight(1f)) { showParts ->
                        sectionState.SaveableStateProvider(showParts) {
                            if (showParts) {
                                val revision by AppGraph.playbackMemory.positionsRevision.collectAsState()
                                PlayerParts(
                                    parts, partIndex, partsList,
                                    progress = remember(videoKey, revision) { { part -> AppGraph.playbackMemory.read(videoKey.orEmpty(), part.cid) } },
                                    onSelect = {
                                        if (expandedStage) stagePanel = null
                                        focus.requestFocus()
                                        openPart(it)
                                    },
                                    onSearchFocus = { findingInPanel = it },
                                    currentDurationMs = if (canSeekCurrent()) engine.duration else 0L,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                CollectionEpisodes(
                                    detail?.seasonTitle.orEmpty(), episodes, episodeIndex, episodeList, {
                                        if (expandedStage) stagePanel = null
                                        openEpisode(it)
                                    }, Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    return@Column
                }
                if (shown == "comments") {
                    val aid = commentAid
                    if (aid <= 0L) {
                        if (detail == null && error == null) BiliLoadingState(Modifier.fillMaxWidth(), "加载评论中…")
                        else BiliEmptyState("当前视频没有可用的评论区", modifier = Modifier.fillMaxWidth())
                        return@Column
                    }
                    DisposableEffect(Unit) { onDispose { composing = false } }
                    PlayerComments(
                        discussion, detail?.ownerMid ?: 0L,
                        if (canSeekCurrent() && engine.duration > 0) engine.duration
                        else (page?.durationSec?.takeIf { it > 0 } ?: detail?.durationSec ?: 0) * 1000L,
                        commentDeletion, onSpace, ::reactComment,
                        onReply = { root, target ->
                            if (!laterSession.loggedIn) toast = "请先登录后再回复"
                            else {
                                discussion.select(root, target)
                                commentFocus.request()
                            }
                        },
                        onPreview = { urls, index, name -> commentImagePreview = Triple(urls, index, name) },
                        onLink = { url, id -> if (id != null) onOpenVideo(VideoItem(bvid = id)) else openCommentLink(url) },
                        onDetail = { onOpenCommentDetail(aid, it) },
                        onSeek = { userSeek(it) },
                        onSearchFocus = { findingInPanel = it },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                    if (findingInPanel) return@Column
                    if (laterSession.loggedIn) {
                        val recipient = discussion.recipient
                        CommentComposer(
                            draft = discussion.draft, onDraft = { discussion.draft = it },
                            replyingTo = recipient?.name?.ifBlank { "用户" },
                            quote = recipient?.message?.ifBlank { "图片" },
                            currentTime = if (canSeekCurrent()) ({
                                engine.currentPosition.takeIf { canSeekCurrent() && !engine.isSeekPending && it in 0 until engine.duration }
                            }) else null,
                            sending = discussion.sending, focus = commentFocus,
                            onCancelReply = {
                                if (discussion.target != null) discussion.select() else discussion.back()
                            },
                            onFocus = { composing = it },
                            onSend = send@{
                                val message = discussion.draft
                                if (message.isBlank() || discussion.sending || detail?.aid != aid) return@send
                                val root = discussion.replyRoot.takeIf { it != 0L } ?: discussion.threadId ?: 0L
                                val parent = discussion.draftKey
                                val account = laterSession.accountKey
                                discussion.sending = true
                                scope.launch {
                                    val result = AppGraph.repo.postComment(aid, message.trim(), root, parent)
                                    discussion.sending = false
                                    if (detail?.aid != aid || AppGraph.repo.session.value.accountKey != account) return@launch
                                    result.onSuccess {
                                        discussion.sent(parent, message, root)
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        toast = if (root > 0) "已回复" else "已发送"
                                    }.onFailure { toast = it.message ?: "发送失败" }
                                }
                            },
                        )
                    } else {
                        Text("登录后可以发评论、点赞和回复", modifier = Modifier.fillMaxWidth().padding(14.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    return@Column
                }
                if (local == null && liveRoom == null && settings.showRelated) {
                    PlayerRelated(
                        browser, related, relatedLoading || detail == null && error == null, relatedError,
                        retry = { relatedRetry++ }, onOpen = onOpenVideo, onSpace = onSpace,
                        onCopy = {
                            clipboard.setText(AnnotatedString("https://www.bilibili.com/video/${it.bvid}"))
                            toast = "已复制视频链接"
                        },
                        onFocus = { findingInPanel = it },
                        progress = { item ->
                            val mark = AppGraph.playbackMemory.mark(item.bvid, item.cid)
                            val duration = mark?.durationMs?.takeIf { it > 0 } ?: item.durationSec * 1000L
                            if (mark != null && duration > 0) (mark.positionMs.toFloat() / duration).coerceIn(0f, 1f) else null
                        },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        introduction = if (underVideo) null else ({ Summary(); Description() }),
                    )
                    return@Column
                }
                Column(
                    Modifier.fillMaxWidth().weight(1f)
                        .smoothWheelScroll(introScroll, LocalWheelSpeed.current)
                        .verticalScroll(introScroll)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (shown == "intro" && !underVideo) Summary()
                    when {
                        local != null -> {
                            AliStagePanel(Modifier.fillMaxWidth()) {
                                Text(
                                    if (playQueue.size > 1) "随身片单 · ${curQueueIndex + 1} / ${playQueue.size}" else "离线播放",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    if (local.audioPath == null) "本地视频文件" else "本地视频及独立音轨",
                                    modifier = Modifier.padding(top = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (playQueue.size > 1) {
                                    Row {
                                        TextButton({ openQueueItem(playQueue[curQueueIndex - 1], curQueueIndex - 1) },
                                            enabled = curQueueIndex > 0) { Text("上一条") }
                                        TextButton({ queuePanelOpen = true }) { Text("查看片单") }
                                        TextButton({ openQueueItem(playQueue[curQueueIndex + 1], curQueueIndex + 1) },
                                            enabled = curQueueIndex < playQueue.lastIndex) { Text("下一条") }
                                    }
                                }
                                if (local.bvid.isNotBlank()) {
                                    if (onOpenOriginal != null) {
                                        TextButton(onClick = { onOpenOriginal(local, engine.currentPosition.coerceAtLeast(0L)) }) {
                                            Text("打开原视频")
                                        }
                                    }
                                }
                            }
                        }
                        liveRoom != null -> {
                            BiliSectionTitle("直播弹幕")
                            LiveChatList(liveChat, onSpace)
                            if (AppGraph.repo.session.collectAsState().value.loggedIn) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = liveMsgDraft,
                                        onValueChange = { if (it.length <= 30) liveMsgDraft = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .onFocusChanged { composing = it.isFocused },
                                        placeholder = { Text("发个友善的弹幕吧（最长 30 字）", fontSize = 13.sp) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium,
                                    )
                                    if (liveMsgSending) {
                                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        IconButton(onClick = { sendLiveMsgNow() }, enabled = liveMsgDraft.isNotBlank()) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "发送",
                                                tint = if (liveMsgDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "登录后可以在直播间发言",
                                    modifier = Modifier.padding(top = 8.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                        shown == "intro" -> Description()
                    }
                }
            }
        }

        @Composable
        fun StagePanel() {
            val name = when (stagePanel) {
                "comments" -> "评论"
                "season" -> selectionLabel
                else -> return
            }
            Column(Modifier.fillMaxSize()) {
                PlayerPanelHeader(name) {
                    stagePanel = null
                    focus.requestFocus()
                }
                Details(Modifier.weight(1f))
            }
        }
        @Composable
        fun Queue(modifier: Modifier) {
            PlayerQueue(playQueue, curQueueIndex, seasonQueue, onSelect = { index ->
                if (!form.splitPlayer) queuePanelOpen = false
                if (index != curQueueIndex) openQueueItem(playQueue[index], index)
            }, onClose = { queuePanelOpen = false }, modifier = modifier)
        }
        Box(Modifier.fillMaxSize()) {
            when {
                expandedStage -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val queueWidth = (maxWidth * .33f).coerceIn(320.dp, 420.dp)
                    val panelWidth = playerPanelWidth(maxWidth)
                    val panelInsets = if (fullscreen) Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
                    ) else Modifier
                    Row(Modifier.fillMaxSize()) {
                        Stage(Modifier.weight(1f).fillMaxHeight())
                        AnimatedVisibility(
                            visible = (queuePanelOpen || stagePanel != null) && form.splitPlayer,
                            enter = expandHorizontally(aliSpring(AliSpring.Spatial), expandFrom = Alignment.End) + fadeIn(aliSpring(AliSpring.Gentle)),
                            exit = shrinkHorizontally(aliSpring(AliSpring.Snappy), shrinkTowards = Alignment.End) + fadeOut(aliSpring(AliSpring.Snappy)),
                        ) {
                            Column(
                                Modifier
                                    .width(queueWidth)
                                    .fillMaxHeight()
                                    .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)
                                    .then(panelInsets),
                            ) {
                                if (queuePanelOpen) Queue(Modifier.fillMaxSize()) else StagePanel()
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = stagePanel != null && !form.splitPlayer,
                        modifier = Modifier.align(Alignment.CenterEnd),
                        enter = slideInHorizontally(aliSpring(AliSpring.Spatial)) { it } + fadeIn(aliSpring(AliSpring.Gentle)),
                        exit = slideOutHorizontally(aliSpring(AliSpring.Snappy)) { it } + fadeOut(aliSpring(AliSpring.Snappy)),
                    ) {
                        Column(
                            Modifier
                                .fillMaxHeight().width(panelWidth)
                                .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)
                                .pointerInput(Unit) { detectTapGestures { } }
                                .then(panelInsets),
                        ) {
                            StagePanel()
                        }
                    }
                }
                splitPlayer -> Row(
                    Modifier.fillMaxSize().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                        if (underVideo) {
                            val videoHeight = minOf(maxWidth / stageRatio, maxHeight - 158.dp).coerceAtLeast(maxHeight * .46f)
                            Column(Modifier.fillMaxSize()) {
                                Stage(Modifier.fillMaxWidth().height(videoHeight).clip(MaterialTheme.shapes.small))
                                if (detailsReady) Column(
                                    Modifier.fillMaxWidth().weight(1f).smoothWheelScroll(summaryScroll, LocalWheelSpeed.current)
                                        .verticalScroll(summaryScroll).padding(top = 12.dp, bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Summary()
                                    if (settings.showRelated) Description()
                                }
                            }
                        } else Stage(Modifier.fillMaxSize().clip(MaterialTheme.shapes.small))
                    }
                    val sideWidth = (LocalWindowSize.current.width * .32f).coerceIn(336.dp, 440.dp)
                    Surface(
                        Modifier.width(sideWidth).fillMaxHeight().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium),
                        shape = MaterialTheme.shapes.medium,
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        if (queuePanelOpen) Queue(Modifier.fillMaxSize())
                        else if (detailsReady) Details(Modifier.fillMaxSize())
                    }
                }
                else -> Column(Modifier.fillMaxSize()) {
                    Stage(Modifier.fillMaxWidth())
                    if (detailsReady) Details(Modifier.weight(1f))
                    else Spacer(Modifier.weight(1f))
                }
            }
            SnackbarHost(downloadFeedback, Modifier.align(Alignment.BottomCenter).widthIn(max = 560.dp))
            if (dockComposer) {
                Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { closeComposer() } })
                Composer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding())
            }
        }
        if (queuePanelOpen && !form.splitPlayer && !inPip) {
            AliStageSheet(onDismissRequest = { queuePanelOpen = false }) {
                Queue(Modifier.fillMaxWidth().fillMaxHeight(.72f))
            }
        }
        if (cacheOpen) {
            detail?.let { source ->
                key(source.bvid, playingCid()) {
                    PlayerDownloadDialog(
                        catalog = catalogQualities,
                        onQueue = { cacheOpen = false; onOpenDownloads() },
                        detail = source,
                        info = info,
                        currentCid = page?.cid ?: source.cid,
                        episodeId = currentEpId,
                        defaultQn = settings.downloadQuality,
                        onDismiss = { cacheOpen = false },
                        onQueued = { count ->
                            cacheOpen = false
                            scope.launch {
                                downloadFeedback.currentSnackbarData?.dismiss()
                                val result = downloadFeedback.showSnackbar(
                                    message = if (count == 0) "已在下载队列中" else "已加入 $count 项下载",
                                    actionLabel = "查看队列",
                                    duration = SnackbarDuration.Long,
                                )
                                if (result == SnackbarResult.ActionPerformed) onOpenDownloads()
                            }
                        },
                    )
                }
            }
        }
        if (danmakuSettingsOpen) {
            AliStageDialog(
                onDismissRequest = { danmakuSettingsOpen = false },
                title = { Text("弹幕设置") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        DanmakuAppearanceControls(settings, AppGraph.repo::updateSettings)
                        if (liveRoom == null) {
                            BiliSectionTitle("弹幕时间偏移")
                            app.ailiaili.core.designsystem.DanmakuDelayControl(settings.danmakuDelayMs, onChange = { value ->
                                AppGraph.repo.updateSettings { it.copy(danmakuDelayMs = value) }
                            })
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { danmakuSettingsOpen = false }) { Text("完成") } },
            )
        }
        if (scaleOpen) {
            AliStageDialog(
                onDismissRequest = { scaleOpen = false },
                title = { Text("画面比例") },
                text = {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerScale.entries.forEach { mode ->
                            BiliFilterChip(
                                selected = settings.playerScale == mode,
                                onClick = { AppGraph.repo.updateSettings { it.copy(playerScale = mode) } },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { scaleOpen = false }) { Text("完成") } },
            )
        }
        jumpOrigin?.let { origin ->
            PlayerJumpDialog(origin, currentNotes, speed,
                onSeek = {
                    jumpOrigin = null
                    if (origin.tag == startedTag) userSeek(it)
                },
                onEdit = { jumpOrigin = null; editingNote = it },
                close = { jumpOrigin = null },
            )
        }
        if (transcriptOpen) {
            Transcript(
                cues = if (local == null) subtitleCues else selectedCachedSubtitle?.cues.orEmpty(),
                delaySec = settings.subtitleDelaySec,
                position = { engine.currentPosition },
                jump = { position ->
                    transcriptOpen = false
                    userSeek(position)
                },
                mark = if (local != null) null else ({ position, line ->
                    transcriptOpen = false
                    markMoment(position, line)
                }),
                close = { transcriptOpen = false },
            )
        }
        editingNote?.let { note -> TimeNoteEditor(personal, note) { editingNote = null } }
        if (playbackInfoOpen) {
            PlaybackInfoDialog(
                info, local, liveRoom != null, desktop, engine,
                liveQuality = livePlayInfo?.let { stream -> stream.qualities.firstOrNull { it.qn == stream.currentQn }?.label },
                onCopy = { clipboard.setText(AnnotatedString(it)) },
            ) {
                playbackInfoOpen = false
            }
        }
        supportOpen?.let { mode ->
            VideoSupportDialog(laterAid, title, mode == SupportMode.Combo, supportBusy, supportError,
                onDismiss = { supportOpen = null }, onRecheck = { supportError = null },
                onLoaded = { status ->
                    coined = status.given > 0
                    status.liked?.let { liked = it }
                    if (mode == SupportMode.Combo) favored = status.saved
                },
                onConfirm = ::submitSupport)
        }
        if (favOpen) key(laterAid, personal) {
            val pins by personal.pinnedFolders.collectAsState()
            VideoFavoriteDialog(laterAid, title, pins, { favOpen = false }, onSaved = { changes ->
                val now = changes.after.isNotEmpty()
                favored = now
                if (changes.before.isNotEmpty() != now) detail = detail?.let {
                    it.copy(favoriteCount = (it.favoriteCount + if (now) 1 else -1).coerceAtLeast(0))
                }
                toast = if (now) "已保存到 ${changes.after.size} 个收藏夹" else "已取消收藏"
                favOpen = false
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            })
        }
    }
}

private enum class PlayerSurfaceDrag { Seek, Brightness, Volume }

/** 用户主动取消缓存：与真实失败区分，提示语不同且保留断点。 */

private fun mergeDanmaku(current: List<Danmaku>, extra: List<Danmaku>): List<Danmaku> {
    if (extra.isEmpty()) return current
    if (current.isEmpty()) return extra.sortedBy { it.timeSec }
    val last = current.last().timeSec
    val past = extra.any { it.timeSec < last }
    if (!past) return current + extra.filter { it.timeSec >= last }.sortedBy { it.timeSec }
    return (current + extra).sortedBy { it.timeSec }
}

private fun fallbackDetail(
    bvid: String,
    cid: Long,
    aid: Long,
    title: String,
    cover: String,
    author: String,
    ownerMid: Long,
    durationSec: Int,
    pages: List<VideoPage>,
    ownerFace: String = "",
    viewCount: Long = 0,
    likeCount: Long = 0,
    danmakuCount: Long = 0,
    coinCount: Long = 0,
    favoriteCount: Long = 0,
    pubdate: Long = 0,
): VideoDetail = VideoDetail(
    bvid = bvid,
    aid = aid,
    cid = cid,
    title = title.ifBlank { "播放" },
    pic = cover,
    owner = author,
    ownerMid = ownerMid,
    ownerFace = ownerFace,
    desc = "",
    viewCount = viewCount,
    likeCount = likeCount,
    danmakuCount = danmakuCount,
    coinCount = coinCount,
    favoriteCount = favoriteCount,
    shareCount = 0,
    hasFullStats = false,
    durationSec = durationSec,
    pages = pages.ifEmpty { listOf(VideoPage(cid, 1, title.ifBlank { "P1" }, durationSec)) },
    pubdate = pubdate,
)

private fun clock(ms: Long): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    val mm = m.toString().padStart(2, '0')
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:$mm:$ss" else "$mm:$ss"
}

@Composable
internal fun LiveChatList(messages: List<LiveDanmaku>, onSpace: (Long) -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (messages.isEmpty()) {
            Text(
                "等待弹幕…",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            return@Column
        }
        messages.takeLast(80).forEach { message ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (message.admin) {
                    BiliBadge(text = "房管", style = BiliBadgeStyle.Solid)
                } else if (message.guard > 0) {
                    BiliBadge(
                        text = when (message.guard) {
                            1 -> "总督"
                            2 -> "提督"
                            else -> "舰长"
                        },
                        tone = BiliBadgeTone.Warning,
                        style = BiliBadgeStyle.Solid,
                    )
                }
                if (message.medalName.isNotBlank()) {
                    BiliBadge(
                        text = "${message.medalName}${message.medalLevel}".take(12),
                        tone = BiliBadgeTone.Neutral,
                        style = BiliBadgeStyle.Soft,
                    )
                }
                if (message.user.isNotBlank()) {
                    val hasProfile = message.uid > 0
                    Text(
                        message.user,
                        modifier = if (hasProfile) {
                            Modifier.clickable(role = Role.Button, onClickLabel = "查看用户主页") { onSpace(message.uid) }
                        } else {
                            Modifier
                        },
                        color = if (hasProfile) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    message.text,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun holdSpeedHint(speed: Float): String = "${speedLabel(speed)} 快进中，松开恢复"

internal fun speedLabel(value: Float): String {
    val hundredths = (value * 100).roundToInt()
    val whole = hundredths / 100
    val frac = hundredths % 100
    return when {
        frac == 0 -> "${whole}×"
        frac % 10 == 0 -> "$whole.${frac / 10}×"
        else -> "$whole.${frac.toString().padStart(2, '0')}×"
    }
}
