package app.ailiaili.core.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.VideoItem
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AutoPaginationTest {
    @Test
    fun gridKeysSurviveTitleChangesAndDisambiguateRepeatedParts() {
        val first = VideoItem(bvid = "BV1", cid = 1, title = "Title")
        val second = first.copy(cid = 2)
        val keys = videoGridKeys(listOf(first, second, first))
        assertEquals(3, keys.distinct().size)
        assertEquals(listOf(keys[1], keys[0]), videoGridKeys(listOf(second, first.copy(title = "Updated"))))
    }

    @Test
    fun videoGridRequestsOncePerThresholdCrossingAndPage() = runComposeUiTest {
        val grid = LazyGridState()
        var rows by mutableIntStateOf(12)
        var requests = 0
        setContent {
            MaterialTheme {
                VideoGrid(
                    List(rows) { VideoItem(aid = it.toLong(), title = "Video $it") },
                    {}, {}, Modifier.size(150.dp, 80.dp), onLoadMore = { requests++ }, state = grid,
                    header = { Spacer(Modifier.height(24.dp)) },
                )
            }
        }
        fun scroll(index: Int) {
            runOnIdle { grid.requestScrollToItem(index) }
            waitForIdle()
        }
        scroll(8)
        runOnIdle { assertEquals(0, requests) }
        for (index in 9..12) scroll(index)
        runOnIdle { assertEquals(1, requests) }
        scroll(2)
        scroll(12)
        runOnIdle {
            assertEquals(2, requests)
            rows = 14
        }
        runOnIdle { assertEquals(3, requests) }
    }

    @Test
    fun waitsForLazyListToReachEachNewPageFooter() = runComposeUiTest {
        var rows by mutableIntStateOf(8)
        var nextPage by mutableStateOf<Int?>(2)
        val requests = mutableListOf<Int>()
        setContent {
            val viewport = remember { LayoutBoundsHolder() }
            LazyColumn(Modifier.size(180.dp).layoutBounds(viewport).testTag("comments")) {
                items(rows, key = { it }) { Spacer(Modifier.height(64.dp)) }
                item("footer") {
                    BiliAutoPaginationFooter(viewport, nextPage, false, null, { requests.add(it) }, {})
                }
            }
        }

        runOnIdle { assertEquals(emptyList(), requests) }
        onNodeWithTag("comments").performScrollToIndex(8)
        runOnIdle {
            assertEquals(listOf(2), requests)
            rows = 16
            nextPage = 3
        }
        runOnIdle { assertEquals(listOf(2), requests) }
        onNodeWithTag("comments").performScrollToIndex(16)
        runOnIdle {
            assertEquals(listOf(2, 3), requests)
            nextPage = null
        }
        runOnIdle { assertEquals(listOf(2, 3), requests) }
    }

    @Test
    fun loadsVisibleShortPagesAndWaitsForExplicitRetryAfterFailure() = runComposeUiTest {
        var nextPage by mutableStateOf<Int?>(2)
        var error by mutableStateOf<String?>(null)
        var retries = 0
        val requests = mutableListOf<Int>()
        val scroll = ScrollState(0)
        setContent {
            MaterialTheme {
                val viewport = remember { LayoutBoundsHolder() }
                Column(Modifier.size(180.dp).layoutBounds(viewport).verticalScroll(scroll)) {
                    Spacer(Modifier.height(360.dp))
                    BiliAutoPaginationFooter(
                        viewport = viewport,
                        nextPage = nextPage,
                        loading = false,
                        error = error,
                        onLoadMore = {
                            requests.add(it)
                            if (it == 2) nextPage = 3 else error = "暂时无法加载"
                        },
                        onRetry = {
                            retries++
                            nextPage = null
                            error = null
                        },
                    )
                }
            }
        }

        runOnIdle {
            assertEquals(emptyList(), requests)
            scroll.dispatchRawDelta(10_000f)
        }
        runOnIdle {
            assertEquals(listOf(2, 3), requests)
            scroll.dispatchRawDelta(10_000f)
        }
        onNodeWithText("重试").performClick()
        runOnIdle {
            assertEquals(1, retries)
            assertEquals(listOf(2, 3), requests)
        }
    }
}
