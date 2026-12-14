package app.ailiaili.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatClock
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

internal fun List<ResumePlayback>.resumeOrder(shortest: Boolean): List<ResumePlayback> =
    if (!shortest) this else sortedBy {
        (it.durationMs - it.positionMs).takeIf { remaining -> remaining > 0 } ?: Long.MAX_VALUE
    }

internal fun List<ResumePlayback>.distinctVideos() = distinctBy { it.video.bvid.ifBlank { it.mediaKey } }

@Composable
internal fun HomeResumeShelf(
    entries: List<ResumePlayback>,
    onResume: (ResumePlayback) -> Unit,
    onDismiss: (ResumePlayback) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var collapsed by rememberSaveable { mutableStateOf(false) }
    var shortest by rememberSaveable { mutableStateOf(false) }
    val ordered = remember(entries, shortest) { entries.resumeOrder(shortest) }
    val cards = remember(ordered) { ordered.distinctVideos() }
    if (cards.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val count = (maxWidth / (340.dp * scale)).toInt().coerceIn(1, 4)
        val groups = remember(cards, count) { cards.chunked(count) }
        val pager = rememberPagerState { groups.size }
        val roomy = maxWidth >= 480.dp * scale
        val canPage = !collapsed && groups.size > 1
        val showAll = cards.size < entries.size || groups.size > 1 || collapsed
        fun changeOrder(next: Boolean) {
            if (shortest != next) {
                shortest = next
                pager.requestScrollToPage(0)
            }
        }
        LaunchedEffect(count, groups.size) {
            if (pager.currentPage > groups.lastIndex) pager.scrollToPage(groups.lastIndex)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("继续观看", color = colors.onSurface, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, maxLines = 1)
                AliStageIconButton(if (collapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    if (collapsed) "展开继续观看" else "收起继续观看", { collapsed = !collapsed }, Modifier.size(36.dp))
                if (roomy && !collapsed && entries.size > 1) {
                    Spacer(Modifier.width(6.dp))
                    ResumeSort(shortest, ::changeOrder, Modifier.width(148.dp * scale))
                }
                Spacer(Modifier.weight(1f))
                if (canPage) {
                    AliStageIconButton(Icons.Filled.ChevronLeft, "上一组续看",
                        { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } },
                        Modifier.size(36.dp), enabled = pager.currentPage > 0)
                    if (roomy) Text("${pager.currentPage + 1} / ${groups.size}", style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant)
                    AliStageIconButton(Icons.Filled.ChevronRight, "下一组续看",
                        { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(groups.lastIndex)) } },
                        Modifier.size(36.dp), enabled = pager.currentPage < groups.lastIndex)
                }
                if (showAll) TextButton({ expanded = true }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)) {
                    Text("全部 ${entries.size}", maxLines = 1)
                }
            }
            if (!collapsed) HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth(),
                pageSpacing = 12.dp, userScrollEnabled = groups.size > 1) { page ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    groups[page].forEach { item ->
                        key(item.mediaKey) {
                            HomeResumeCard(item, { onResume(item) }, { onDismiss(item) }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (expanded) {
            val state = rememberLazyListState()
            AliStageDialog(
                onDismissRequest = { expanded = false },
                keepActionsVisible = true,
                title = { Text("继续观看 · ${entries.size}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResumeSort(shortest, { changeOrder(it); state.requestScrollToItem(0) }, Modifier.fillMaxWidth())
                        LazyColumn(Modifier.heightIn(max = 420.dp).smoothWheelScroll(state, LocalWheelSpeed.current),
                            state = state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ordered, key = { it.mediaKey }) { item ->
                                HomeResumeCard(item, { expanded = false; onResume(item) }, { expanded = false; onDismiss(item) })
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { expanded = false }) { Text("关闭") } },
            )
        }
    }
}

@Composable
private fun ResumeSort(shortest: Boolean, change: (Boolean) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    AliLinkedTabs(2, if (shortest) 1 else 0, { change(it == 1) },
        modifier.aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium).padding(3.dp),
        itemMinHeight = 32.dp, itemShape = MaterialTheme.shapes.small, indicatorCorner = 10.dp,
    ) { index, selected ->
        Text(if (index == 0) "最近" else "快看完", style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun HomeResumeCard(
    playback: ResumePlayback, onResume: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val interaction = remember { MutableInteractionSource() }
    val clock = formatClock(playback.positionMs)
    val duration = playback.durationMs
    val remaining = formatClock((duration - playback.positionMs).coerceAtLeast(0))
    val status = if (duration > 0) "剩 $remaining" else "已看 $clock"
    val part = playback.partLabel.takeUnless { it.isBlank() || it == playback.video.title }
        ?: playback.video.author.takeUnless { it.isBlank() }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val metadataHeight = with(LocalDensity.current) {
        maxOf(MaterialTheme.typography.labelMedium.lineHeight.toDp(), MaterialTheme.typography.bodySmall.lineHeight.toDp())
    }
    val textHeight = with(LocalDensity.current) {
        MaterialTheme.typography.titleSmall.lineHeight.toDp() * 2 + metadataHeight + 5.dp
    }
    BoxWithConstraints(modifier.fillMaxWidth().aliMaterial(AliMaterial.Panel, shape)) {
        val thumb = when {
            maxWidth < 330.dp * scale -> 84.dp
            maxWidth < 395.dp * scale -> 98.dp
            else -> 112.dp
        }
        val showProgress = duration > 0 && maxWidth >= 305.dp * scale
        val height = maxOf(textHeight, thumb * 9 / 16)
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(height + 18.dp).biliPressScale(interaction, .99f).clip(shape)
                .aliControlFeedback(interaction, leadingMark = true)
                .clickable(interaction, null, role = Role.Button, onClickLabel = "从 $clock 继续观看", onClick = onResume)
                .padding(start = 9.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(thumb, thumb * 9 / 16).aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small),
                    contentAlignment = Alignment.Center) {
                    if (playback.video.cover.isNotBlank()) {
                        AsyncImage(cdnThumb(playback.video.cover, 280), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    } else Icon(Icons.Filled.PlayArrow, null, Modifier.size(24.dp), tint = colors.onSurfaceVariant)
                }
                Column(Modifier.weight(1f).height(height), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(playback.video.title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.height(metadataHeight), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (showProgress) LinearProgressIndicator(
                            progress = { (playback.positionMs.toFloat() / duration).coerceIn(0f, 1f) },
                            modifier = Modifier.width(44.dp).height(4.dp),
                            color = colors.primary, trackColor = colors.onSurface.copy(alpha = .16f),
                            gapSize = 0.dp, drawStopIndicator = {},
                        )
                        Text(status, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
                        if (part != null) Text("·  $part", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            AliStageIconButton(Icons.Filled.Close, "移出继续观看：${playback.video.title}", onDismiss, Modifier.size(34.dp), iconSize = 17.dp)
        }
    }
}
