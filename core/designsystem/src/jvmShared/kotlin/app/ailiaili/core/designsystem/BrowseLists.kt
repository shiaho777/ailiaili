package app.ailiaili.core.designsystem

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiRefreshIndicator
import ui.feice.mochi.basic.mochiRefreshHold
import ui.feice.mochi.basic.rememberMochiRefreshState
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.list.MochiLazyItemDefaults
import ui.feice.mochi.list.withMochiItemAnimation

private class RefreshRequest(val busy: Boolean, val refresh: () -> Unit, val enabled: Boolean)
private val LocalRefresh = compositionLocalOf<RefreshRequest?> { null }

@Composable
fun BiliRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val request = remember(isRefreshing, onRefresh, enabled) { RefreshRequest(isRefreshing, onRefresh, enabled) }
    CompositionLocalProvider(LocalRefresh provides request) {
        Box(modifier, content = content)
    }
}

@Composable
fun BrowsePlaceholder(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    if (LocalRefresh.current == null) Box(modifier, contentAlignment = Alignment.Center, content = content)
    else StageLazyColumn(modifier) {
        item { Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center, content = content) }
    }
}

private class ShortListPull(
    private val state: ScrollableState,
    private val effect: OverscrollEffect,
) : NestedScrollConnection {
    private var pulling = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        if (state.canScrollBackward || state.canScrollForward || (!pulling && available.y < 0f)) return Offset.Zero
        pulling = true
        return effect.applyToScroll(Offset(0f, available.y), source) { Offset.Zero }
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!pulling) return Velocity.Zero
        pulling = false
        effect.applyToFling(Velocity(0f, available.y)) { Velocity.Zero }
        return Velocity(0f, available.y)
    }
}

@Composable
private fun BrowseViewport(
    modifier: Modifier,
    state: ScrollableState,
    refreshing: Boolean,
    onRefresh: (() -> Unit)?,
    content: @Composable (Modifier, OverscrollEffect?) -> Unit,
) {
    val request = LocalRefresh.current
    val action = onRefresh ?: request?.refresh
    if (action == null) {
        content(modifier, rememberOverscrollEffect())
        return
    }
    val busy by rememberUpdatedState(if (onRefresh != null) refreshing else request?.busy == true)
    val overscroll = rememberMochiOverscrollEffect()
    val refresh = rememberMochiRefreshState(overscroll, state as? LazyListState, if (busy || request?.enabled == false) null else suspend {
        action()
        withFrameNanos { }
        withFrameNanos { }
        snapshotFlow { busy }.first { !it }
        if (state is LazyGridState && state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) {
            state.requestScrollToItem(0)
        }
    })
    val shortPull = remember(state, overscroll) { ShortListPull(state, overscroll) }
    Box(Modifier.clipToBounds(), propagateMinConstraints = true) {
        CompositionLocalProvider(LocalRefresh provides null) {
            content(modifier.mochiRefreshHold(refresh).mochiContainedScroll(overscroll).nestedScroll(shortPull), overscroll)
        }
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopCenter) {
            val status = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                if (busy || refresh.isRefreshing) stateDescription = "正在刷新"
            }
            MochiRefreshIndicator(refresh, status, color = MaterialTheme.colorScheme.primary)
            StageReveal(busy && !refresh.isRefreshing) {
                StageSurface(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    BiliBusyIndicator(Modifier.padding(8.dp).then(status), MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
fun StageLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (reverseLayout) Arrangement.Bottom else Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val animate = !reverseLayout && !mochiReduceMotion()
    BrowseViewport(modifier, state, refreshing, onRefresh) { viewport, effect ->
        LazyColumn(
            viewport, state, contentPadding, reverseLayout, verticalArrangement, horizontalAlignment,
            flingBehavior = MochiScrollDefaults.flingBehavior(), overscrollEffect = effect,
        ) { content(if (animate) withMochiItemAnimation() else this) }
    }
}

@Composable
fun StageLazyRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: LazyListScope.() -> Unit,
) {
    val animate = !mochiReduceMotion()
    LazyRow(
        modifier, state, contentPadding, horizontalArrangement = horizontalArrangement,
        verticalAlignment = verticalAlignment, flingBehavior = MochiScrollDefaults.flingBehavior(),
    ) { content(if (animate) withMochiItemAnimation() else this) }
}

@Composable
fun StageLazyGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    content: LazyGridScope.() -> Unit,
) {
    BrowseViewport(modifier, state, refreshing, onRefresh) { viewport, effect ->
        LazyVerticalGrid(
            columns, viewport, state, contentPadding, verticalArrangement = verticalArrangement,
            horizontalArrangement = horizontalArrangement, flingBehavior = MochiScrollDefaults.flingBehavior(),
            overscrollEffect = effect, content = content,
        )
    }
}

@Composable
fun LazyGridItemScope.stageGridItem(): Modifier = if (mochiReduceMotion()) Modifier else Modifier.animateItem(
    fadeInSpec = MochiLazyItemDefaults.FadeIn,
    placementSpec = MochiLazyItemDefaults.Placement,
    fadeOutSpec = MochiLazyItemDefaults.FadeOut,
)
