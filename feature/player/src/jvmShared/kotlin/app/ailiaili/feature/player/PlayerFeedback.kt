package app.ailiaili.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.AliVideoGlyph
import app.ailiaili.core.designsystem.AliVideoText
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.model.formatClock
import kotlin.math.roundToInt

internal enum class PlaybackCue { Play, Pause, Rewind, Forward }

private val playGlyph = GenericShape { size, _ ->
    val u = size.width / 32f
    moveTo(6 * u, 5 * u)
    cubicTo(6 * u, 2 * u, 8 * u, 1 * u, 11 * u, 2.7f * u)
    lineTo(29 * u, 13.4f * u)
    cubicTo(31.5f * u, 15 * u, 31.5f * u, 17 * u, 29 * u, 18.6f * u)
    lineTo(11 * u, 29.3f * u)
    cubicTo(8 * u, 31 * u, 6 * u, 30 * u, 6 * u, 27 * u)
    close()
}

private val pauseGlyph = GenericShape { size, _ ->
    val u = size.width / 32f
    for (x in listOf(5f, 19f)) {
        addRoundRect(RoundRect(x * u, 3 * u, (x + 8) * u, 29 * u, CornerRadius(2.5f * u)))
    }
}

@Composable
internal fun BoxScope.PlayerFeedback(
    cue: PlaybackCue,
    seekSeconds: Int,
    visible: Boolean = true,
    onFinished: () -> Unit,
) {
    val phase = remember { Animatable(0f) }
    val alignment = when (cue) {
        PlaybackCue.Rewind -> Alignment.CenterStart
        PlaybackCue.Forward -> Alignment.CenterEnd
        else -> Alignment.Center
    }
    val centered = alignment == Alignment.Center
    LaunchedEffect(cue) {
        phase.animateTo(1f, tween(if (centered) 420 else 540, easing = LinearEasing))
        onFinished()
    }
    if (!visible) return
    Box(
        Modifier.align(alignment).padding(horizontal = 28.dp).graphicsLayer {
            val enter = (phase.value / .18f).coerceAtMost(1f)
            val exit = ((phase.value - .50f) * 2).coerceAtLeast(0f)
            alpha = enter * (1f - exit)
            scaleX = 1f - .14f * (1f - enter) * (1f - enter) + .09f * exit
            scaleY = scaleX
        },
    ) {
        if (centered) {
            val shape = if (cue == PlaybackCue.Play) playGlyph else pauseGlyph
            Spacer(
                Modifier.size(32.dp)
                    .dropShadow(shape, Shadow(6.dp, color = Color.Black.copy(alpha = .65f), offset = DpOffset(0.dp, 2.dp)))
                    .dropShadow(shape, Shadow(1.5.dp, color = Color.Black.copy(alpha = .55f)))
                    .background(Color.White, shape),
            )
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
internal fun Modifier.feedbackEntrance(): Modifier {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(Unit) { phase.animateTo(1f, tween(150)) }
    return graphicsLayer {
        alpha = phase.value
        translationY = 4.dp.toPx() * (1f - phase.value)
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
        modifier.widthIn(max = 480.dp).padding(horizontal = 14.dp).heightIn(min = 44.dp).feedbackEntrance(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AliVideoText(message, Modifier.weight(1f, fill = false), maxLines = 2)
        if (action != null) {
            val hovered by interaction.collectIsHoveredAsState()
            val accent = aliPlaybackAccent()
            Box(
                Modifier.heightIn(min = 44.dp)
                    .aliControlFeedback(interaction, focusColor = accent, surfaceFeedback = false)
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
    CircularProgressIndicator(
        modifier = Modifier.align(Alignment.Center).size(30.dp)
            .semantics { contentDescription = "正在缓冲" },
        color = AliColors.StageInk,
        trackColor = AliColors.StageMedia.copy(alpha = .44f),
        strokeWidth = 3.dp,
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
            .aliControlFeedback(interaction, focusColor = accent, surfaceFeedback = false)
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
