package app.ailiaili.feature.mine

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal actual fun MineScrollbar(state: LazyListState, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(state),
        modifier = modifier,
        style = defaultScrollbarStyle().copy(thickness = 6.dp, unhoverColor = ink.copy(.23f), hoverColor = ink.copy(.58f)),
    )
}
