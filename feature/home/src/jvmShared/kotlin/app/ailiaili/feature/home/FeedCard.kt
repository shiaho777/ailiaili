package app.ailiaili.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotInterested
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageMenuOption
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliVideoAction
import app.ailiaili.core.designsystem.AliVideoGlyph
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.LocalWatchLaterAids
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.aliAmbient
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.model.PlayerScale
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.formatCount
import app.ailiaili.core.model.formatRelativeTime
import app.ailiaili.core.model.videoMomentUrl
import app.ailiaili.core.player.VideoSurface
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
internal fun FeedCard(
    item: VideoItem,
    modifier: Modifier,
    overlay: Boolean,
    active: Boolean,
    autoplay: Boolean,
    manualStart: Boolean,
    suspended: Boolean,
    muted: Boolean,
    volume: Float,
    onMute: () -> Unit,
    onVideo: (Long) -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onComments: () -> Unit,
    onDismiss: (() -> Unit)?,
    vm: HomeViewModel,
    commentsOpen: Boolean,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onRetryPage: (() -> Unit)?,
) {
    var retry by remember { mutableIntStateOf(0) }
    var requested by remember(active, manualStart) { mutableStateOf(false) }
    val awaitingFocus = manualStart && !requested
    val allowed = !suspended && (autoplay || manualStart && requested)
    val playback = if (active) rememberFeedPlayback(item, allowed, volume, retry) else null
    LaunchedEffect(playback, playback?.ready, vm.feedSpeed) {
        if (!item.isLive && playback != null && playback.ready && playback.engine.playbackSpeed != vm.feedSpeed) {
            playback.engine.setPlaybackSpeed(vm.feedSpeed)
        }
    }
    val toggle = {
        if (awaitingFocus) requested = true
        if (!awaitingFocus || playback?.paused == true || playback?.ended == true) playback?.toggle()
        Unit
    }
    val openPlayer = {
        val position = if (!item.isLive && playback?.hasFrame == true && !playback.ended && !playback.failed &&
            !playback.engine.isSeekPending
        ) playback.engine.currentPosition.coerceAtLeast(0L) else 0L
        onVideo(position)
    }
    val navBottom = shellBottomClearance()
    if (overlay) {
        Box(modifier.fillMaxSize()) {
            FeedStage(item, playback, allowed, awaitingFocus, toggle, { retry++ }, openPlayer, Modifier.fillMaxSize(), overlay = true)
            FeedOverlay(
                item, playback, muted, onMute, openPlayer, onAuthor, onComments, onDismiss, onRetryPage,
                Modifier.align(Alignment.BottomCenter), navBottom, vm,
            )
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 12.dp).padding(bottom = navBottom + 12.dp)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val wide = maxWidth >= 600.dp * scale
        val compact = maxWidth < 470.dp * scale
        val showDate = maxWidth >= 690.dp * scale
        val short = maxHeight < 390.dp * scale
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large).background(AliColors.StageMedia)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val ratio = playback?.aspectRatio ?: 0f
                    val room = wide && ratio > 0f && maxHeight - maxWidth / ratio >= 80.dp
                    val count = (maxWidth / 108.dp).toInt().coerceIn(5, 8)
                    Column(Modifier.fillMaxSize()) {
                        FeedStage(item, playback, allowed, awaitingFocus, toggle, { retry++ }, openPlayer, Modifier.weight(1f).fillMaxWidth())
                        if (room && !item.isLive && playback != null && playback.hasFrame && !playback.failed) {
                            FeedFilmstrip(vm.repo, item.bvid, playback, count)
                        }
                    }
                }
                FeedTransport(item, playback, awaitingFocus, toggle, onPrevious, onNext, onRetryPage,
                    muted, onMute, vm.feedSpeed, { vm.feedSpeed = it }, openPlayer, wide, compact)
            }
            Column(Modifier.fillMaxWidth().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)
                .padding(horizontal = if (wide) 16.dp else 10.dp, vertical = if (short) 4.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (short) 0.dp else 6.dp)) {
                FeedTitle(item.title, wide, onMedia = false, short = short)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FeedAuthor(item, onAuthor, Modifier.weight(1f, fill = false), onMedia = false)
                        if (!short || wide) {
                            val info = buildList {
                                if (item.statsReady && item.viewCount > 0) add(formatCount(item.viewCount) + if (item.isLive) " 人气" else " 播放")
                                if (!item.isLive && item.pubdate > 0L && showDate) add(formatRelativeTime(item.pubdate))
                            }
                            if (info.isNotEmpty()) Text(info.joinToString(" · "), maxLines = 1,
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                    if (wide || short || item.isLive) {
                        FeedActionDock(item, playback, onComments, onDismiss, vm, commentsOpen, inline = wide && !short)
                    }
                }
                if (!wide && !short && !item.isLive) FeedActionDock(item, playback, onComments, onDismiss, vm, commentsOpen, fill = true)
            }
        }
    }
}

@Composable
private fun FeedTransport(
    item: VideoItem, playback: FeedPlayback?, awaitingFocus: Boolean, toggle: () -> Unit,
    previous: (() -> Unit)?, next: (() -> Unit)?, retry: (() -> Unit)?,
    muted: Boolean, onMute: () -> Unit, speed: Float, onSpeed: (Float) -> Unit,
    openPlayer: () -> Unit, wide: Boolean, compact: Boolean,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!compact) FeedIconButton(Icons.Filled.SkipPrevious, "上一条", previous)
        FeedPlayButton(playback, awaitingFocus, toggle)
        if (retry != null) FeedIconButton(Icons.Filled.Replay, "重试加载", retry)
        if (!compact) FeedIconButton(Icons.Filled.SkipNext, "下一条", next)
        if (item.isLive) Spacer(Modifier.weight(1f))
        else Box(Modifier.weight(1f)) { FeedTimeline(playback, item.durationSec) }
        FeedIconButton(
            if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            if (muted) "打开声音" else "静音", onMute)
        if (!compact && !item.isLive) FeedSpeed(speed, onSpeed)
        if (wide) FeedTextButton(if (item.isLive) "进入直播间" else "完整播放", openPlayer)
        else FeedIconButton(Icons.Filled.Fullscreen, "打开完整播放器", openPlayer)
    }
}

@Composable
private fun FeedSpeed(speed: Float, onSelect: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    fun label(value: Float) = value.toString().removeSuffix(".0") + "×"
    Box {
        FeedTextButton(label(speed)) { expanded = true }
        AliStageMenu(expanded, { expanded = false }) {
            Text("片流倍速", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            for (rate in listOf(.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)) {
                AliStageMenuOption(if (rate == 1f) "1× 原速" else label(rate), speed == rate) {
                    expanded = false
                    onSelect(rate)
                }
            }
        }
    }
}

@Composable
private fun FeedStage(
    item: VideoItem,
    playback: FeedPlayback?,
    autoplay: Boolean,
    awaitingFocus: Boolean,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
    onVideo: () -> Unit,
    modifier: Modifier,
    overlay: Boolean = false,
    scale: PlayerScale = PlayerScale.Fit,
) {
    val backdrop = if (overlay) Modifier.aliAmbient(onMedia = true) else Modifier.background(AliColors.StageMedia)
    val stageInteraction = remember { MutableInteractionSource() }
    val accent = aliPlaybackAccent()
    Box(modifier.then(backdrop), contentAlignment = Alignment.Center) {
        if (playback != null) {
            VideoSurface(playback.engine, Modifier.fillMaxSize(), scale)
        }
        if (playback?.hasFrame != true) {
            AsyncImage(
                model = item.cover,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = if (scale == PlayerScale.Crop) ContentScale.Crop else ContentScale.Fit,
            )
        }
        if (playback?.failed == true) {
            Column(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = .48f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                AliVideoText("视频暂时无法播放", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AliVideoAction("重试", Icons.Rounded.Refresh, onRetry, compact = true)
                    AliVideoAction("打开完整播放器", Icons.AutoMirrored.Rounded.OpenInNew, onVideo, compact = true)
                }
            }
        } else if (playback != null) {
            val label = when {
                playback.ended -> "重新播放"
                playback.paused || awaitingFocus -> "播放"
                else -> "暂停"
            }
            Box(
                Modifier.fillMaxSize()
                    .aliControlFeedback(stageInteraction, focusColor = accent, surfaceFeedback = false)
                    .clickable(
                        interactionSource = stageInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = label,
                        onClick = onToggle,
                    ).semantics { contentDescription = "视频画面" },
                contentAlignment = Alignment.Center,
            ) {
                val showPlay = playback.paused || playback.ended || awaitingFocus
                AnimatedVisibility(
                    visible = showPlay,
                    enter = fadeIn(aliSpring(AliSpring.Gentle)) + scaleIn(aliSpring(AliSpring.Bouncy), initialScale = .88f),
                    exit = fadeOut(aliSpring(AliSpring.Gentle)) + scaleOut(aliSpring(AliSpring.Gentle), targetScale = .88f),
                ) {
                    AliVideoGlyph(
                        if (playback.ended) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                        Modifier.size(44.dp),
                    )
                }
                if (!showPlay && !playback.hasFrame && autoplay) {
                    CircularProgressIndicator(Modifier.size(30.dp), color = accent, trackColor = AliColors.StagePanel)
                }
            }
        }
        if (item.isLive && !overlay) {
            FeedLiveBadge(Modifier.align(Alignment.TopStart).padding(10.dp))
        }
    }
}

@Composable
private fun FeedLiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier.aliMaterial(AliMaterial.Playback, CircleShape).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(6.dp).background(aliPlaybackAccent(), CircleShape))
        Text(
            "直播中",
            color = AliColors.StageInk,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun FeedTextButton(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val accent = aliPlaybackAccent()
    Text(
        label,
        modifier = Modifier.heightIn(min = 44.dp).clip(MaterialTheme.shapes.small)
            .biliPressScale(interaction, .96f)
            .aliControlFeedback(interaction, focusColor = accent, surfaceFeedback = false)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ).padding(horizontal = 14.dp, vertical = 10.dp),
        color = AliColors.StageInk,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
    )
}

@Composable
private fun FeedOverlay(
    item: VideoItem,
    playback: FeedPlayback?,
    muted: Boolean,
    onMute: () -> Unit,
    onVideo: () -> Unit,
    onAuthor: (VideoItem) -> Unit,
    onComments: () -> Unit,
    onDismiss: (() -> Unit)?,
    onRetryPage: (() -> Unit)?,
    modifier: Modifier,
    navBottom: Dp,
    vm: HomeViewModel,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = navBottom + 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f).background(AliColors.StageMedia.copy(alpha = .63f), MaterialTheme.shapes.large)
                .padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (item.isLive) FeedLiveBadge()
                FeedAuthor(item, onAuthor)
                FeedTitle(item.title, wide = false)
                FeedMediaButtons(muted, onMute, onVideo, spacious = true)
                if (onRetryPage != null) FeedTextButton("重试加载", onRetryPage)
            }
            FeedActionDock(item, playback, onComments, onDismiss, vm, false, vertical = true)
        }
        if (!item.isLive) FeedTimeline(playback, item.durationSec, overlay = true)
    }
}

@Composable
private fun FeedAuthor(
    item: VideoItem,
    onAuthor: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
    onMedia: Boolean = true,
) {
    val author = modifier.heightIn(min = if (onMedia) 44.dp else 34.dp).clip(MaterialTheme.shapes.extraSmall)
    val interaction = remember { MutableInteractionSource() }
    val accent = if (onMedia) aliPlaybackAccent() else MaterialTheme.colorScheme.primary
    Row(
        if (item.ownerMid > 0) author.biliPressScale(interaction, .97f)
            .aliControlFeedback(interaction, focusColor = accent, surfaceFeedback = false)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "打开 UP 主空间",
            ) { onAuthor(item) }
        else author,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(if (onMedia) 30.dp else 24.dp).clip(CircleShape).background(AliColors.Ink),
            contentAlignment = Alignment.Center,
        ) {
            if (item.ownerFace.isBlank()) {
                Icon(Icons.Filled.Person, null, Modifier.size(18.dp), tint = AliColors.StageMuted)
            } else {
                AsyncImage(
                    model = cdnThumb(item.ownerFace, 96),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            item.author.ifBlank { "视频作者" },
            color = if (onMedia) AliColors.StageInk else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FeedTitle(title: String, wide: Boolean, onMedia: Boolean = true, short: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Text(
        title,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraSmall)
            .aliControlFeedback(interaction, focusColor = if (onMedia) aliPlaybackAccent() else MaterialTheme.colorScheme.primary, surfaceFeedback = false)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = if (expanded) "收起标题" else "展开标题",
            ) { expanded = !expanded },
        color = if (onMedia) AliColors.StageInk else MaterialTheme.colorScheme.onSurface,
        style = if (wide || onMedia) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = if (short) 1 else if (expanded) 5 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FeedMediaButtons(
    muted: Boolean,
    onMute: () -> Unit,
    onVideo: () -> Unit,
    spacious: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(if (spacious) 5.dp else 0.dp)) {
        FeedIconButton(
            if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            if (muted) "打开声音" else "静音",
            onMute,
            spacious = spacious,
        )
        FeedIconButton(Icons.Filled.Fullscreen, "打开完整播放器", onVideo, spacious = spacious)
    }
}

@Composable
private fun FeedTimeline(playback: FeedPlayback?, durationSec: Int, overlay: Boolean = false) {
    PreviewTimeline(playback, durationSec) { current, duration, _, slider ->
        val backing = if (overlay) Modifier.background(AliColors.StageMedia.copy(alpha = .63f), MaterialTheme.shapes.medium)
            .padding(horizontal = 10.dp) else Modifier
        Row(
            Modifier.fillMaxWidth().then(backing),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FeedClock(current)
            slider(Modifier.weight(1f).height(if (overlay) 40.dp else 34.dp))
            FeedClock(duration)
        }
    }
}

@Composable
private fun FeedClock(time: Long, modifier: Modifier = Modifier) {
    Text(formatClock(time), modifier, color = AliColors.StageMuted, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun FeedPlayButton(playback: FeedPlayback?, awaitingFocus: Boolean, onToggle: () -> Unit) {
    val (icon, label) = when {
        playback?.ended == true -> Icons.Filled.Replay to "重播"
        playback?.paused == true || awaitingFocus -> Icons.Filled.PlayArrow to "播放"
        else -> Icons.Filled.Pause to "暂停"
    }
    FeedIconButton(icon, label, if (playback != null && !playback.failed) onToggle else null, accent = true)
}

@Composable
private fun FeedActionDock(
    item: VideoItem,
    playback: FeedPlayback?,
    onComments: () -> Unit,
    onDismiss: (() -> Unit)?,
    vm: HomeViewModel,
    commentsOpen: Boolean,
    vertical: Boolean = false,
    fill: Boolean = false,
    inline: Boolean = false,
) {
    val queue = vm.queue
    val repo = vm.repo
    val session by repo.session.collectAsState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var liked by remember(session.dedeUserId) { mutableStateOf<Boolean?>(null) }
    var changedBy by remember(session.dedeUserId) { mutableIntStateOf(0) }
    var resolvedAid by remember { mutableLongStateOf(item.aid) }
    var likePending by remember(session.dedeUserId) { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(playback != null, session.dedeUserId, session.loggedIn) {
        if (playback != null && session.loggedIn && !item.isLive && liked == null && item.aid > 0) {
            repo.hasLiked(item.aid).onSuccess { if (liked == null) liked = it }
        }
    }
    val copyLink = {
        val url = if (item.isLive) "https://live.bilibili.com/${item.roomId}"
        else "https://www.bilibili.com/video/${item.bvid}"
        clipboard.setText(AnnotatedString(url))
        QuickActions.showToast("已复制链接")
    }
    val actions: @Composable () -> Unit = {
        if (!item.isLive) {
            val count = (item.likeCount + changedBy).coerceAtLeast(0L)
            FeedIconButton(
                if (liked == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                if (liked == true) "取消点赞" else "点赞",
                onClick = if (likePending) null else ({
                    if (!session.loggedIn) {
                        QuickActions.showToast("点赞需要先登录")
                    } else {
                        likePending = true
                        val uid = session.dedeUserId
                        scope.launch {
                            val previous = liked ?: run {
                                if (resolvedAid <= 0) {
                                    resolvedAid = repo.video(item.bvid).getOrNull()?.aid ?: 0L
                                }
                                if (resolvedAid > 0) repo.hasLiked(resolvedAid).getOrNull() else null
                            }
                            if (repo.session.value.dedeUserId == uid) {
                                if (previous == null) {
                                    QuickActions.showToast("无法取得点赞状态，请重试")
                                } else {
                                    repo.like(item.bvid, !previous).onSuccess {
                                        if (repo.session.value.dedeUserId == uid) {
                                            changedBy += if (previous) -1 else 1
                                            liked = !previous
                                        }
                                    }.onFailure { QuickActions.showToast(it.message ?: "点赞操作失败") }
                                }
                                likePending = false
                            }
                        }
                    }
                }),
                caption = if (count > 0) formatCount(count) else "点赞",
                accent = liked == true,
                spacious = vertical, inline = inline,
            )
            FeedIconButton(
                Icons.AutoMirrored.Filled.Comment, "评论", onComments,
                caption = item.replyCount?.let { formatCount(it).ifEmpty { "0" } } ?: "—",
                accent = commentsOpen, spacious = vertical, inline = inline,
            )
            val inLater = resolvedAid > 0 && resolvedAid in LocalWatchLaterAids.current
            FeedIconButton(
                if (inLater) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                "稍后再看",
                onClick = {
                    val mark = { video: VideoItem -> QuickActions.addWatchLater(video) }
                    if (!session.loggedIn) QuickActions.showToast("稍后再看需要先登录")
                    else if (resolvedAid > 0) mark(item.copy(aid = resolvedAid))
                    else scope.launch {
                        repo.video(item.bvid).onSuccess {
                            resolvedAid = it.aid
                            mark(item.copy(aid = resolvedAid))
                        }
                            .onFailure { QuickActions.showToast(it.message ?: "无法加入稍后再看") }
                    }
                },
                caption = if (inLater) "已加入" else "稍后",
                accent = inLater,
                spacious = vertical, inline = inline,
            )
            val chosen = queue.items.any { it.bvid == item.bvid }
            FeedIconButton(if (chosen) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
                if (chosen) "移出临时队列" else "加入临时队列", { queue.toggle(item) },
                caption = if (chosen) "已选" else "选片", accent = chosen, spacious = vertical, inline = inline)
        }
        if (item.isLive) {
            FeedIconButton(Icons.Filled.Share, "复制链接", copyLink, caption = "复制", spacious = vertical, inline = inline)
        } else Box {
            FeedIconButton(Icons.Filled.MoreHoriz, "视频菜单", { open = true }, caption = "更多", spacious = vertical, inline = inline)
            AliStageMenu(open, onDismissRequest = { open = false }) {
                HomeMenuEntry("复制链接", Icons.Filled.ContentCopy) { open = false; copyLink() }
                if (playback != null && playback.hasFrame && !playback.failed) {
                    HomeMenuEntry("复制此刻链接", Icons.Filled.Schedule, !playback.engine.isSeekPending) {
                        open = false
                        val time = playback.engine.currentPosition.coerceAtLeast(0L)
                        scope.launch {
                            val part = if (item.cid <= 0L) 1 else repo.pages(item.bvid).getOrNull()
                                ?.firstOrNull { it.cid == item.cid }?.page
                            if (part == null) QuickActions.showToast("无法确认分 P，请重试")
                            else {
                                clipboard.setText(AnnotatedString(videoMomentUrl(item.bvid, part, time)))
                                QuickActions.showToast("已复制 ${formatClock(time)} 的链接")
                            }
                        }
                    }
                }
                if (queue.items.isNotEmpty()) HomeMenuEntry("编排队列 · ${queue.items.size}", Icons.Filled.CheckCircle) {
                    open = false
                    queue.editing = true
                }
                if (onDismiss != null) HomeMenuEntry("不感兴趣", Icons.Filled.NotInterested) { open = false; onDismiss() }
            }
        }
    }
    if (vertical) {
        Column(
            Modifier.aliMaterial(AliMaterial.Playback, CircleShape).padding(horizontal = 2.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = { actions() },
        )
    } else {
        Row(
            if (fill) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = if (fill) Arrangement.SpaceEvenly else Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = { actions() },
        )
    }
}

@Composable
private fun FeedIconButton(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    caption: String? = null,
    accent: Boolean = false,
    spacious: Boolean = false,
    inline: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val onMedia = spacious || caption == null
    val colors = MaterialTheme.colorScheme
    val focusColor = if (onMedia) aliPlaybackAccent() else colors.primary
    val tint = when {
        !onMedia && onClick == null -> colors.onSurface.copy(alpha = .38f)
        !onMedia && accent -> colors.onPrimaryContainer
        !onMedia -> if (hovered) colors.onSurface else colors.onSurfaceVariant
        onClick == null -> AliColors.StageMuted.copy(alpha = .45f)
        accent -> focusColor
        hovered -> Color.White
        else -> AliColors.StageInk
    }
    val button = Modifier.heightIn(min = 44.dp).clip(MaterialTheme.shapes.small)
        .then(if (accent && !onMedia) Modifier.aliMaterial(AliMaterial.Accent, MaterialTheme.shapes.small) else Modifier)
        .aliControlFeedback(interaction, focusColor = focusColor, surfaceFeedback = !onMedia)
        .clickable(interaction, indication = null, enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
    val glyph: @Composable () -> Unit = {
        Icon(icon, label, Modifier.size(if (inline) 19.dp else 21.dp).biliPressScale(interaction, .95f), tint = tint)
    }
    if (inline && caption != null) {
        Row(button.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            glyph()
            Text(caption, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    } else {
        Column(button.width(if (spacious && caption != null) 54.dp else 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            glyph()
            if (caption != null) Text(caption, Modifier.padding(top = if (spacious) 2.dp else 0.dp),
                color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}
