package app.ailiaili.feature.mine

import app.ailiaili.core.designsystem.StageLazyColumn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.smoothWheelScroll

@Composable
internal fun MineList(state: LazyListState, tag: String, content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        StageLazyColumn(
            Modifier.fillMaxSize().testTag(tag).smoothWheelScroll(state, LocalWheelSpeed.current),
            state = state, contentPadding = PaddingValues(bottom = 10.dp, end = 6.dp), content = content,
        )
        MineScrollbar(state, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp))
    }
}

@Composable
internal expect fun MineScrollbar(state: LazyListState, modifier: Modifier)
