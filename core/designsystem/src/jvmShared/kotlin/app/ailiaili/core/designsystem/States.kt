package app.ailiaili.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first

@Composable
private fun Modifier.aliAppear(scaleFrom: Float = .94f): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Gentle),
        label = "aliAppear",
    )
    return graphicsLayer {
        alpha = progress.coerceIn(0f, 1f)
        val scale = scaleFrom + (1f - scaleFrom) * progress
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun BiliBusyIndicator(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val transition = rememberInfiniteTransition(label = "biliBusy")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "biliBusySpin",
    )
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            sweep.aliSpringTo(1f, kind = AliSpring.Gentle)
            sweep.aliSpringTo(0f, kind = AliSpring.Gentle)
        }
    }
    Canvas(modifier.progressSemantics()) {
        val stroke = size.minDimension * 0.13f
        val inset = stroke / 2f
        val diameter = Size(size.width - inset * 2, size.height - inset * 2)
        drawArc(
            color = color.copy(alpha = 0.18f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = diameter,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = color,
            startAngle = spin,
            sweepAngle = 36f + 250f * sweep.value,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = diameter,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun BiliLoadingState(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Column(
        modifier = modifier.aliAppear().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BiliBusyIndicator(Modifier.size(26.dp))
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun BiliEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = Icons.Filled.Inbox,
    action: (@Composable () -> Unit)? = null,
) {
    BiliStatusPanel(title, message, icon, modifier, action)
}

@Composable
fun BiliErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BiliStatusPanel("加载失败", message, Icons.Filled.CloudOff, modifier) {
        BiliPrimaryButton(onClick = onRetry) { Text("重试") }
    }
}

@Composable
private fun BiliStatusPanel(
    title: String,
    message: String?,
    icon: ImageVector?,
    modifier: Modifier,
    action: (@Composable () -> Unit)?,
) {
    Box(
        modifier.fillMaxWidth().padding(14.dp).aliAppear(),
        contentAlignment = Alignment.Center,
    ) {
        val colors = MaterialTheme.colorScheme
        AliStagePanel(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            contentPadding = PaddingValues(22.dp),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (icon != null) {
                    Box(
                        Modifier.size(46.dp).background(colors.surfaceContainerHigh, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, null, modifier = Modifier.size(22.dp), tint = colors.onSurfaceVariant)
                    }
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                if (!message.isNullOrBlank() && message != title) {
                    Text(
                        text = message,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                action?.invoke()
            }
        }
    }
}

@Composable
fun BiliPaginationFooter(
    loading: Boolean,
    error: String?,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = "重试加载更多",
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            loading -> Row(
                modifier = Modifier.aliAppear(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BiliBusyIndicator(Modifier.size(16.dp))
                Text(
                    "正在加载更多…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            error != null -> {
                Text(
                    text = error,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                BiliFooterAction(retryLabel, onLoadMore)
            }
            else -> BiliFooterAction("加载更多", onLoadMore)
        }
    }
}

@Composable
private fun BiliFooterAction(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
fun BiliAutoPaginationFooter(
    viewport: LayoutBoundsHolder,
    nextPage: Int?,
    loading: Boolean,
    error: String?,
    onLoadMore: (Int) -> Unit,
    onRetry: () -> Unit,
) {
    if (loading || error != null) {
        BiliPaginationFooter(loading, error, onRetry, retryLabel = "重试")
    } else if (nextPage != null) {
        key(nextPage) {
            var visible by remember { mutableStateOf(false) }
            val loadMore by rememberUpdatedState(onLoadMore)
            Spacer(
                Modifier.fillMaxWidth().height(1.dp)
                    .onVisibilityChanged(minFractionVisible = 0f, viewportBounds = viewport) { visible = it },
            )
            LaunchedEffect(viewport) {
                snapshotFlow { visible }.first { it }
                loadMore(nextPage)
            }
        }
    }
}
