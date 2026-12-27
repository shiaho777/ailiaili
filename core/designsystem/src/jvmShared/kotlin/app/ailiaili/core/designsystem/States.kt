package app.ailiaili.core.designsystem

import ui.feice.mochi.anim.MochiMotionTokens
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiMorphIndicator
import ui.feice.mochi.shape.MochiExpressiveShapes

@Composable
fun Modifier.aliAppear(scaleFrom: Float = .94f): Modifier {
    if (mochiReduceMotion()) return this
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = MochiMotionTokens.Present,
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
    MochiMorphIndicator(modifier = modifier, color = color)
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
        BiliBusyIndicator(Modifier.size(42.dp))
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
    val colors = MaterialTheme.colorScheme
    MochiEmptyState(
        title = title,
        message = message?.takeUnless { it.isBlank() || it == title },
        modifier = modifier.fillMaxWidth().padding(16.dp).aliAppear().semantics { liveRegion = LiveRegionMode.Polite },
        icon = icon?.let { image ->
            {
                Box(
                    Modifier.size(64.dp).background(colors.secondaryContainer, MochiExpressiveShapes.SoftBurst),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(image, null, Modifier.size(32.dp), tint = colors.onSecondaryContainer)
                }
            }
        },
        action = action,
    )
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
    BiliTextButton(onClick = onClick) {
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
