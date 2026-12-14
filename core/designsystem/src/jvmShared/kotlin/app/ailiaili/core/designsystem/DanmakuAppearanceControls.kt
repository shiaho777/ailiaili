package app.ailiaili.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.AppSettings

@Composable
fun DanmakuAppearanceControls(
    settings: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
    opacityAnchor: Modifier = Modifier,
) {
    BiliSwitchRow(
        title = "弹幕文字底衬",
        checked = settings.danmakuPillBackground,
        onCheckedChange = { on -> update { it.copy(danmakuPillBackground = on) } },
        supporting = "在描边文字下方加半透明黑底",
    )
    DanmakuPercent("弹幕显示区域", settings.danmakuAreaPercent, 25f..100f) { value ->
        update { it.copy(danmakuAreaPercent = value) }
    }
    DanmakuPercent("弹幕不透明度", settings.danmakuOpacityPercent, 30f..100f, opacityAnchor) { value ->
        update { it.copy(danmakuOpacityPercent = value) }
    }
}

@Composable
private fun DanmakuPercent(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    anchor: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val halo by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "danmaku-slider-halo",
    )
    val span = (range.endInclusive - range.start).takeIf { it > 0f } ?: 1f
    val fraction = ((draft - range.start) / span).coerceIn(0f, 1f)
    BiliSettingsLabel("$label ${draft.toInt()}%", modifier = anchor)
    Slider(
        value = draft,
        onValueChange = { draft = it },
        onValueChangeFinished = { onChange(draft.toInt()) },
        valueRange = range,
        interactionSource = interaction,
        modifier = Modifier.padding(horizontal = 16.dp).semantics {
            contentDescription = label
            stateDescription = "${draft.toInt()}%"
        },
        thumb = {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(12.dp + 12.dp * halo)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = .16f)),
                )
                Box(
                    Modifier.size(12.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface),
                )
            }
        },
        track = {
            Box(
                Modifier.fillMaxWidth().height(20.dp).drawWithCache {
                    val thickness = 4.dp.toPx()
                    onDrawBehind {
                        val start = Offset(0f, center.y)
                        val head = Offset(fraction * size.width, center.y)
                        drawLine(colors.outlineVariant, start, Offset(size.width, center.y), thickness, StrokeCap.Round)
                        if (fraction > 0f) drawLine(colors.onSurface, start, head, thickness, StrokeCap.Round)
                    }
                },
            )
        },
    )
}
