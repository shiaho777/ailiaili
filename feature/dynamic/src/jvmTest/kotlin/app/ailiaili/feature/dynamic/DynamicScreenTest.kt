package app.ailiaili.feature.dynamic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppFile
import app.ailiaili.core.data.DynamicSeenStore
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.ThemeMode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class DynamicScreenTest {
    @Test
    fun creatorAndTabRoundTripsKeepPositionAndBulkReadSupportsUndo() = runComposeUiTest {
        val dir = Files.createTempDirectory("dynamic-screen").toFile()
        val file = AppFile(dir.resolve("seen.json").path)
        val store = DynamicSeenStore(file)
        val repo = FeedFixture()
        val vm = DynamicViewModel(repo, store)
        var width by mutableStateOf(930)
        var queue = emptyList<String>()
        try {
            setContent {
                BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                    Box(Modifier.size(width.dp, 710.dp)) {
                        ProvideWindowForm {
                            DynamicScreen(vm, true, {}, {}, {}, {}, true) { videos -> queue = videos.map { it.bvid } }
                        }
                    }
                }
            }
            waitForIdle()
            val list = onNodeWithTag("dynamic-timeline")
            list.performScrollToIndex(8)
            val anchor = hasText(repo.names[8]) and hasAnyAncestor(hasTestTag("dynamic-timeline"))
            onNode(anchor).assertIsDisplayed()
            onNodeWithContentDescription("星标 · 陈小光").performClick()
            onNodeWithText("星标动态").performClick()
            onNodeWithText("未读 4").assertIsDisplayed()
            onNodeWithText("全部关注").performClick()
            onNode(anchor).assertIsDisplayed()
            onNodeWithText("图文").performClick()
            onNodeWithText("综合").performClick()
            onNode(anchor).assertIsDisplayed()
            onNodeWithContentDescription("搜索动态").performClick()
            onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索已加载的动态"))).performTextInput("木板")
            waitForIdle()
            onNodeWithText("连播 10 条").performClick()
            waitForIdle()
            assertEquals(repo.rows.mapNotNull { it.video }.filter { "木板" in it.title }.map { it.bvid }, queue)
            onNodeWithText("标为已读").performClick()
            waitForIdle()
            assertEquals(queue.size, vm.read.size)
            onNodeWithText("撤销").performClick()
            waitForIdle()
            assertEquals(1, vm.read.size)
            onNodeWithContentDescription("退出搜索").performClick()
            width = 320
            waitForIdle()
            onNodeWithText("关注").performClick()
            waitForIdle()
            onNodeWithText("星标动态").performClick()
            waitForIdle()
            assertTrue(vm.starredOnly)
        } finally {
            store.flush()
            dir.deleteRecursively()
        }
    }
}
