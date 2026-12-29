package app.ailiaili.core.designsystem

import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.navigation.LocalMochiTitleBarReservation
import ui.feice.mochi.navigation.MochiTitleBarReservation
import ui.feice.mochi.navigation.MochiTitleBar
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow as DropShadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.navigation.mochiScrollEdgeFade
import ui.feice.mochi.theme.LocalContentColor as MochiContentColor
import ui.feice.mochi.theme.LocalMochiMaterials
import ui.feice.mochi.theme.defaultShapes

@Composable
fun AliStageHeader(
    modifier: Modifier = Modifier,
    onMedia: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val edge = LocalMochiMaterials.current.scrollEdge
    val bar = if (edge == null || onMedia) modifier else modifier.zIndex(1f)
        .mochiScrollEdgeFade(MaterialTheme.colorScheme.background, extent = edge.extent)
    Column(bar.fillMaxWidth().padding(top = top), content = content)
}

@Composable
fun AliStagePageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    globalSearch: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val channel = LocalAliChannelPage.current
    val search = LocalChannelSearch.current
    val back = onBack?.takeUnless { channel }
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth().zIndex(1f)) {
        val density = LocalDensity.current
        val scale = density.fontScale.coerceAtLeast(1f)
        val nav = if (back == null) 0.dp else 58.dp
        val measurer = rememberTextMeasurer()
        val styles = MochiTheme.textStyles
        val titleWidth = remember(measurer, title, subtitle, styles, density) {
            val heading = measurer.measure(title, styles.navTitle, maxLines = 1, softWrap = false)
            val detail = subtitle?.let {
                measurer.measure(it, styles.footnote.copy(fontSize = 12.sp, lineHeight = 14.sp), maxLines = 1, softWrap = false)
            }
            with(density) { maxOf(heading.size.width, detail?.size?.width ?: 0).toDp() }
        }
        val reservation = if (titleWidth + nav + 152.dp <= maxWidth) {
            remember(maxWidth, titleWidth, nav) {
                MochiTitleBarReservation(0.dp, 0.dp, titleWidth + nav + 30.dp - maxWidth / 2)
            }
        } else null
        val limit = ((maxWidth - 160.dp) / 2).coerceAtLeast(48.dp)
        CompositionLocalProvider(LocalMochiTitleBarReservation provides reservation) {
            MochiTitleBar(
                title = title,
                subtitle = subtitle,
                barHeight = (if (subtitle == null) 62.dp else 70.dp) * scale.coerceAtMost(1.5f),
                background = colors.background,
                navigationIcon = back?.let { click ->
                    { AliStageIconButton(stageIcon("arrow-left"), "返回", click) }
                },
                actions = {
                    val area = if (reservation == null) Modifier.widthIn(max = limit) else Modifier
                    Row(
                        area.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (channel && search != null && globalSearch) BiliHeaderAction(
                            stageIcon("search"), "全站搜索", search, showLabel = LocalWindowForm.current.useRail, tonal = false,
                        )
                        actions()
                    }
                },
            )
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
    val selection = if (onMedia) lerp(AliColors.StagePanel, aliPlaybackAccent(), .20f) else colors.secondaryContainer
    val selectedInk = when {
        onMedia -> AliColors.StageInk
        underline -> colors.primary
        else -> colors.onSecondaryContainer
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
        val gesture = if (scrolling || !constraints.hasBoundedWidth) AliTabDrag.None else drag
        if (underline) {
            MochiTabRow(
                tabs = remember(labels) { labels.toImmutableList() },
                selectedIndex = selected,
                onSelect = onSelect,
                modifier = tabWidth.tabRowDrag(labels.size, selected, gesture, onSelect),
                colors = MochiTabBarDefaults.colors(selectedContent = selectedInk, content = labelInk),
            )
            return@BoxWithConstraints
        }
        AliLinkedTabs(
            count = labels.size,
            selected = selected,
            onSelect = onSelect,
            modifier = tabWidth
                .padding(vertical = 3.dp)
                .then(
                    if (floating || onMedia) {
                        Modifier.aliMaterial(material, MaterialTheme.shapes.medium, shadowed = false)
                    } else Modifier,
                )
                .padding(horizontal = if (floating || onMedia) 4.dp else 0.dp, vertical = 2.dp),
            drag = gesture,
            indicatorColor = selection,
            indicatorCorner = 24.dp,
            indicatorInset = 3.dp,
            itemMinHeight = 44.dp,
            itemShape = CircleShape,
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
    iconSize: Dp = 22.dp,
    iconShadow: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val media = onMedia || overVideo
    val accent = if (media) aliPlaybackAccent() else colors.primary
    val highlighted = selected == true
    val ink = when {
        overVideo && highlighted -> accent
        overVideo -> AliColors.StageInk
        emphasized && onMedia -> AliColors.Ink
        highlighted || emphasized -> colors.onPrimaryContainer
        onMedia -> AliColors.StageInk
        else -> colors.onSurface
    }
    val style = MochiButtonStyle.Text
    Box(modifier, propagateMinConstraints = true) {
        MochiIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = label
                if (selected != null) this.selected = selected
            },
            size = 48.dp,
            style = style,
            behavior = ControlBehavior,
            cornerRadius = if (!overVideo && (highlighted || emphasized)) 16.dp else 24.dp,
            colors = MochiButtonDefaults.colors(style).copy(
                container = when {
                    overVideo -> Color.Transparent
                    emphasized && onMedia -> accent
                    highlighted || emphasized -> colors.primaryContainer
                    else -> Color.Transparent
                },
                content = ink,
                disabledContent = ink.copy(alpha = .38f),
                pressedContainer = if (media) accent.copy(alpha = .24f) else colors.secondaryContainer,
                glow = Color.Transparent,
            ),
        ) {
            val tint = MochiContentColor.current
            when {
                iconShadow -> AliVideoGlyph(icon, Modifier.size(iconSize), tint, shadowRadius = 1.dp)
                media -> StageGlyph(icon, iconSize, tint)
                else -> Icon(icon, null, Modifier.size(iconSize), tint = tint)
            }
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
        MochiSurface(
            modifier = modifier,
            color = MaterialTheme.colorScheme.fillFor(AliMaterial.Panel),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = defaultShapes().largeIncreased,
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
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
fun AliVideoEdgeShadow(top: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val tile = 64.dp
        val horizontal = maxWidth / tile
        val vertical = maxHeight / tile
        val shadow = DropShadow(
            radius = 29.dp,
            spread = 32.dp,
            offset = DpOffset(0.dp, if (top) (-69).dp else 69.dp),
            color = AliColors.StageMedia.copy(alpha = if (top) .42f else .50f),
        )
        Spacer(
            Modifier.requiredSize(tile).graphicsLayer {
                clip = true
                scaleX = horizontal
                scaleY = vertical
            }.dropShadow(RectangleShape, shadow)
        )
    }
}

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
    scrubbing: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val accent = when {
        activeColor.isSpecified -> activeColor
        onMedia -> aliPlaybackAccent()
        else -> colors.primary
    }
    val inactive = if (onMedia) AliColors.StageMuted.copy(alpha = .32f) else colors.outlineVariant
    val cached = if (onMedia) AliColors.StageInk.copy(alpha = .38f) else colors.outline.copy(alpha = .68f)
    val sliderDragged by interactionSource.collectIsDraggedAsState()
    val dragging = scrubbing || sliderDragged
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val thickness by animateDpAsState(
        when {
            dragging -> 6.dp
            hovered || focused -> 5.dp
            else -> 3.dp
        },
        aliSpring(AliSpring.Snappy),
    )
    val commit by rememberUpdatedState(onValueChangeFinished)
    val update by rememberUpdatedState(onValueChange)
    var touchFraction by remember { mutableFloatStateOf(Float.NaN) }
    val control = modifier.hoverable(interactionSource, enabled).onFocusChanged { focused = it.isFocused }
    val track = control.pointerInput(enabled, interactionSource) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touchFraction = Float.NaN
            if (down.type == PointerType.Mouse) return@awaitEachGesture
            val inset = StageTimelineInset.toPx()
            val span = (size.width - 2 * inset).coerceAtLeast(1f)
            val start = DragInteraction.Start()
            interactionSource.tryEmit(start)
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (pointer.isConsumed && pointer.pressed) {
                        touchFraction = ((pointer.position.x - inset) / span).coerceIn(0f, 1f)
                    }
                } while (pointer.pressed)
            } finally {
                interactionSource.tryEmit(DragInteraction.Stop(start))
            }
        }
    }.drawWithCache {
        val inset = StageTimelineInset.toPx().coerceAtMost(size.width / 2f)
        val span = size.width - 2f * inset
        val head = inset + span * value.coerceIn(0f, 1f)
        val end = size.width - inset
        val cacheEnd = inset + span * (buffered ?: 0f).coerceIn(0f, 1f)
        val stroke = thickness.toPx()
        val radius = stroke + 2.dp.toPx()
        val shade = Color.Black.copy(alpha = .28f)
        onDrawWithContent {
            val start = Offset(inset, center.y)
            val thumb = Offset(head, center.y)
            val finish = Offset(end, center.y)
            if (onMedia) drawLine(shade, start, finish, stroke + 1.dp.toPx(), StrokeCap.Round)
            drawLine(inactive, start, finish, stroke, StrokeCap.Round)
            if (cacheEnd > head) drawLine(cached, start, Offset(cacheEnd, center.y), stroke, StrokeCap.Round)
            if (head > inset) drawLine(accent, start, thumb, stroke, StrokeCap.Round)
            if (enabled) {
                if (dragging || focused) drawCircle(accent.copy(alpha = .28f), radius + 5.dp.toPx(), thumb)
                if (onMedia) drawCircle(shade, radius + 1.dp.toPx(), thumb)
                drawCircle(accent, radius, thumb)
                drawContent()
            }
        }
    }
    MochiMaterialTheme(useMochiControls = false) {
        MochiSlider(
            value = value,
            onValueChange = { update(if (touchFraction.isNaN()) it else touchFraction) },
            onValueChangeFinished = {
                touchFraction = Float.NaN
                commit()
            },
            modifier = track.padding(horizontal = StageTimelineInset - 2.dp),
            enabled = enabled,
            colors = MochiSliderDefaults.colors(
                thumb = Color.Transparent,
                activeTrack = Color.Transparent,
                inactiveTrack = Color.Transparent,
            ),
        )
    }
}

val StageTimelineInset = 10.dp
