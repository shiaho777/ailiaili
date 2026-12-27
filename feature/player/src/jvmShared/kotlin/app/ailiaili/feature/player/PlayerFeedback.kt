package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliVideoGlyph
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.StageGlyph
import app.ailiaili.core.designsystem.StageReveal
import app.ailiaili.core.designsystem.StageSurface
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.designsystem.stagePress
import app.ailiaili.core.model.formatClock
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal enum class PlaybackCue { Play, Pause, Rewind, Forward }

@Composable
internal fun BoxScope.PlayerFeedback(
    cue: PlaybackCue,
    seekSeconds: Int,
    visible: Boolean = true,
    onFinished: () -> Unit,
) {
    var shown by remember(cue) { mutableStateOf(false) }
    val alignment = when (cue) {
        PlaybackCue.Rewind -> Alignment.CenterStart
        PlaybackCue.Forward -> Alignment.CenterEnd
        else -> Alignment.Center
    }
    val centered = alignment == Alignment.Center
    LaunchedEffect(cue) {
        shown = true
        delay(if (centered) 220L else 340L)
        shown = false
        delay(200L)
        onFinished()
    }
    StageReveal(visible && shown, Modifier.align(alignment).padding(horizontal = 28.dp)) {
        if (centered) {
            StageSurface(
                Modifier.size(56.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = .50f),
            ) {
                Box(Modifier.align(Alignment.Center)) {
                    StageGlyph(if (cue == PlaybackCue.Play) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, 32.dp, Color.White)
                }
            }
        } else {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AliVideoGlyph(
                    if (cue == PlaybackCue.Rewind) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                    Modifier.size(28.dp),
                )
                AliVideoText("$seekSeconds 秒")
            }
        }
    }
}

@Composable
internal fun PlayerNotice(
    message: String,
    action: String?,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    onAction: () -> Unit,
) {
    Row(
        modifier.widthIn(max = 480.dp).padding(horizontal = 14.dp).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AliVideoText(message, Modifier.weight(1f, fill = false), maxLines = 2)
        if (action != null) {
            val hovered by interaction.collectIsHoveredAsState()
            val accent = aliPlaybackAccent()
            Box(
                Modifier.heightIn(min = 44.dp)
                    .stagePress(interaction, CircleShape, accent)
                    .clickable(interaction, null, role = Role.Button, onClick = onAction),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    action,
                    Modifier.background(lerp(accent, Color.White, if (hovered) .64f else .22f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    color = AliColors.StageMedia, style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.PlayerWaitIndicator() {
    BiliBusyIndicator(
        modifier = Modifier.align(Alignment.Center).size(30.dp)
            .semantics { contentDescription = "正在缓冲" },
        color = AliColors.StageInk,
    )
}

@Composable
internal fun SeekReturnPin(
    origin: JumpOrigin,
    interaction: MutableInteractionSource,
    onReturn: (Long) -> Unit,
) {
    val fraction = (origin.position.toFloat() / origin.duration.coerceAtLeast(1)).coerceIn(0f, 1f)
    val time = formatClock(origin.position)
    val accent = aliPlaybackAccent()
    val hovered by interaction.collectIsHoveredAsState()
    val fill = lerp(accent, Color.White, if (hovered) .64f else .22f)
    Box(
        Modifier.drawBehind {
            val inset = TimelineInset.toPx()
            val x = inset + fraction * (size.width - inset * 2)
            drawLine(fill, Offset(x, size.height - 8.dp.toPx()), Offset(x, size.height + 9.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
        }.layout { measurable, constraints ->
            val child = measurable.measure(constraints.copy(minWidth = 0))
            val inset = TimelineInset.toPx()
            val x = inset + fraction * (constraints.maxWidth - 2 * inset)
            layout(constraints.maxWidth, child.height) {
                child.place((x - child.width / 2f).roundToInt().coerceIn(0, constraints.maxWidth - child.width), 0)
            }
        }.heightIn(min = 40.dp)
            .semantics { contentDescription = "回到 $time" }
            .stagePress(interaction, CircleShape, accent)
            .clickable(interaction, null, role = Role.Button) { onReturn(origin.position) },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.dropShadow(CircleShape, Shadow(4.dp, color = Color.Black.copy(alpha = .30f)))
                .background(fill, CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(16.dp), tint = AliColors.StageMedia)
            Text(
                time, color = AliColors.StageMedia, maxLines = 1,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
            )
        }
    }
}
