package app.ailiaili.feature.mine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

@Composable
internal actual fun MineScrollbar(state: LazyListState, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant.copy(.4f)
    Canvas(modifier.width(3.dp)) {
        if (!state.isScrollInProgress) return@Canvas
        val info = state.scrollIndicatorState ?: return@Canvas
        val distance = info.contentSize - info.viewportSize
        if (distance <= 0) return@Canvas
        val length = (size.height * info.viewportSize / info.contentSize).coerceAtLeast(22.dp.toPx()).coerceAtMost(size.height)
        val top = (size.height - length) * (info.scrollOffset.toFloat() / distance).coerceIn(0f, 1f)
        drawRoundRect(ink, Offset(0f, top), Size(size.width, length), CornerRadius(size.width / 2))
    }
}
