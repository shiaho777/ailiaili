package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun AliStageHeader(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Column(modifier.fillMaxWidth().padding(top = top), content = content)
}

@Composable
fun AliStagePageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: (@Composable () -> Unit)? = null,
    globalSearch: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    AliStageHeader(modifier) {
        val channel = LocalAliChannelPage.current
        val search = LocalChannelSearch.current
        Row(
            Modifier.fillMaxWidth().padding(horizontal = if (LocalWindowForm.current.useRail) 20.dp else 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onBack != null && !channel) AliStageIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回", onBack)
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    title, color = MaterialTheme.colorScheme.onSurface,
                    style = if (channel) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
                        androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodySmall,
                        content = subtitle,
                    )
                }
            }
            if (channel && search != null && globalSearch) BiliHeaderAction(
                Icons.Filled.Search, "全站搜索", search, showLabel = LocalWindowForm.current.useRail, tonal = false,
            )
            actions()
        }
    }
}

@Composable
fun AliStageTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onMedia: Boolean = false,
    floating: Boolean = false,
    underline: Boolean = false,
    drag: AliTabDrag = AliTabDrag.Immediate,
) {
    if (labels.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val selection = if (onMedia) lerp(AliColors.StagePanel, aliPlaybackAccent(), .20f) else colors.primaryContainer
    val selectedInk = when {
        onMedia -> AliColors.StageInk
        underline -> colors.onSurface
        else -> colors.onPrimaryContainer
    }
    val labelInk = if (onMedia) AliColors.StageMuted else colors.onSurfaceVariant
    val material = when {
        onMedia -> AliMaterial.Playback
        floating -> AliMaterial.Floating
        else -> AliMaterial.Inset
    }
    val labelStyle = if (underline) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cellWidth = remember(labels, labelStyle, measurer, density) {
        val bold = labelStyle.copy(fontWeight = FontWeight.Bold)
        val widest = labels.maxOf { measurer.measure(it, bold, maxLines = 1).size.width }
        with(density) { maxOf(52.dp, widest.toDp() + 18.dp) }
    }
    val required = cellWidth * labels.size + if (floating || onMedia) 8.dp else 0.dp
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val scrolling = maxWidth < required
        val tabWidth = when {
            !constraints.hasBoundedWidth -> Modifier.width(required)
            scrolling -> {
                val scroll = rememberScrollState()
                val viewport = maxWidth
                LaunchedEffect(selected, viewport, cellWidth) {
                    val center = cellWidth * (selected + .5f) - viewport / 2
                    scroll.scrollTo(with(density) { center.roundToPx() }.coerceAtLeast(0))
                }
                Modifier.horizontalScroll(scroll).width(required)
            }
            else -> Modifier
        }
        AliLinkedTabs(
            count = labels.size,
            selected = selected,
            onSelect = onSelect,
            modifier = tabWidth
                .padding(vertical = if (underline) 0.dp else 3.dp)
                .then(
                    if (floating || onMedia) {
                        Modifier.aliMaterial(material, MaterialTheme.shapes.medium, shadowed = false)
                    } else Modifier,
                )
                .padding(horizontal = if (floating || onMedia) 4.dp else 0.dp, vertical = if (underline) 0.dp else 2.dp),
            drag = if (scrolling || !constraints.hasBoundedWidth) AliTabDrag.None else drag,
            indicatorColor = if (underline) colors.primary else selection,
            indicatorCorner = 14.dp,
            indicatorInset = if (underline) 0.dp else 3.dp,
            underline = underline,
            itemMinHeight = 44.dp,
            itemShape = MaterialTheme.shapes.small,
            leadingMark = underline,
            focusColor = if (onMedia) aliPlaybackAccent() else colors.primary,
        ) { index, active ->
            Text(
                labels[index],
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 8.dp),
                color = if (active) selectedInk else labelInk,
                style = labelStyle,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AliStageIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMedia: Boolean = false,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean? = null,
    overVideo: Boolean = false,
    iconSize: Dp = 20.dp,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val highlighted = selected == true
    val accent = if (overVideo || onMedia) aliPlaybackAccent() else colors.primary
    val foreground = when {
        overVideo && highlighted -> accent
        overVideo && hovered && enabled -> Color.White
        overVideo -> AliColors.StageInk
        highlighted -> colors.onPrimaryContainer
        emphasized && onMedia -> AliColors.Ink
        onMedia -> AliColors.StageInk
        emphasized -> colors.onPrimaryContainer
        else -> colors.onSurface
    }
    val shape = if (highlighted || emphasized) MaterialTheme.shapes.small else CircleShape
    Box(
        modifier.size(44.dp)
            .then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(38.dp).biliPressScale(interaction, .95f)
                .then(
                    when {
                        overVideo -> Modifier.clip(shape)
                        highlighted -> Modifier.clip(shape).background(colors.primaryContainer)
                        emphasized && onMedia -> Modifier.clip(shape).background(accent)
                        emphasized -> Modifier.clip(shape).background(colors.primaryContainer)
                        else -> Modifier.clip(shape)
                    },
                )
                .aliControlFeedback(
                    interaction, focusColor = accent,
                    surfaceFeedback = !overVideo,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, Modifier.size(iconSize), tint = if (enabled) foreground else foreground.copy(alpha = .38f))
        }
    }
}

@Composable
fun AliStagePanel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large).padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun AliStageBody(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1200.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().aliAmbient(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = maxWidth).fillMaxSize(), content = content)
    }
}

@Composable
fun AliStageNotice(
    title: String,
    message: String?,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.TopCenter) {
        AliStagePanel(Modifier.widthIn(max = 540.dp).fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (!message.isNullOrBlank()) {
                        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (actionLabel != null && onAction != null) {
                BiliPrimaryButton(onClick = onAction, modifier = Modifier.align(Alignment.End).padding(top = 14.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

fun Modifier.aliVideoScrim(top: Boolean): Modifier =
    background(AliColors.StageMedia.copy(alpha = if (top) .62f else .56f))

@Composable
fun AliStageSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    buffered: Float? = null,
    onMedia: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    activeColor: Color = Color.Unspecified,
) {
    val colors = MaterialTheme.colorScheme
    val keyboardFocus = interactionSource.hasKeyboardFocus()
    val inactive = if (onMedia) AliColors.StageMuted.copy(alpha = .32f) else colors.outlineVariant
    val cachedTrack = if (onMedia) AliColors.StageInk.copy(alpha = .28f) else colors.outline.copy(alpha = .68f)
    val accent = when {
        enabled && activeColor != Color.Unspecified -> activeColor
        onMedia && enabled -> aliPlaybackAccent()
        onMedia -> AliColors.StageMuted
        enabled -> colors.primary
        else -> colors.outline
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactionSource,
        thumb = { Spacer(Modifier.size(20.dp, 10.dp)) },
        track = {
            Box(Modifier.fillMaxWidth().height(14.dp).drawWithCache {
                val thickness = 3.dp.toPx()
                onDrawBehind {
                    val start = Offset(0f, center.y)
                    val fraction = value.coerceIn(0f, 1f)
                    val head = Offset(fraction * size.width, center.y)
                    drawLine(inactive, start, Offset(size.width, center.y), thickness, StrokeCap.Round)
                    val cached = buffered?.coerceIn(0f, 1f) ?: 0f
                    if (cached > fraction) {
                        drawLine(cachedTrack, start, Offset(cached * size.width, center.y), thickness, StrokeCap.Round)
                    }
                    if (fraction > 0f) drawLine(accent, start, head, thickness, StrokeCap.Round)
                    if (keyboardFocus) {
                        val halfHeight = Offset(0f, 5.dp.toPx())
                        drawLine(accent, head - halfHeight, head + halfHeight, 4.dp.toPx(), StrokeCap.Round)
                    } else {
                        drawCircle(accent, (if (enabled) 4.dp else 3.dp).toPx(), head)
                    }
                }
            })
        },
    )
}
