package app.ailiaili.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppFile
import app.ailiaili.core.data.PersonalLibrary
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class LibraryInteractionTest {
    private val first = VideoItem(bvid = "BV1", cid = 1, title = "开场", durationSec = 480)
    private val second = VideoItem(bvid = "BV2", cid = 2, title = "片尾", durationSec = 720)

    @Test
    fun changingBudgetAndExclusionsOnlyChangesTheProposedQueue() = runComposeUiTest {
        val source = listOf(first, second)
        var queue = emptyList<VideoItem>()
        var mix by mutableStateOf(WatchMix())
        setContent {
            MaterialTheme {
                WatchLineupPanel(mix, mix.build(source, source, 1f, false), { mix = it }, { queue = it }, Modifier.size(380.dp, 620.dp))
            }
        }
        onNodeWithText("2 条 · 20:00").assertIsDisplayed()
        onNodeWithContentDescription("临时排除开场").performClick()
        onNodeWithText("1 条 · 12:00").assertIsDisplayed()
        onNodeWithText("10 分").performClick()
        onNodeWithText("播放片单").assertIsNotEnabled()
        onNodeWithText("重置排除").performClick()
        onNodeWithText("播放片单").performClick()
        runOnIdle {
            assertEquals(listOf(first), queue)
            assertEquals(listOf(first, second), source)
        }
    }

    @Test
    fun editsNotesAndOpensExactPartAfterCancellingRemoval() {
        val dir = Files.createTempDirectory("notes-ui").toFile()
        try {
            val file = AppFile(dir.resolve("test.json").absolutePath)
            val library = PersonalLibrary(file)
            val playback = ResumePlayback(first, "序章", 42, 81500, 480000)
            runBlocking { assertTrue(library.save(TimeNote(playback, "旧笔记"))) }
            runComposeUiTest {
                var opened: ResumePlayback? = null
                var query by mutableStateOf("")
                setContent {
                    MaterialTheme {
                        Column(Modifier.size(340.dp, 600.dp)) {
                            NoteLibrary(library, query, { query = it }, rememberLazyListState(), { opened = it }, {})
                        }
                    }
                }
                onNodeWithContentDescription("编辑 1:21 的笔记").performClick()
                onNode(hasSetTextAction() and hasText("旧笔记")).performTextReplacement("街角的早餐")
                onNodeWithText("保存").performClick()
                waitUntil(timeoutMillis = 5000) { library.notes.value.single().text == "街角的早餐" }
                waitForIdle()
                onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索时间笔记"))).performTextInput("早餐 序章")
                onNodeWithContentDescription("编辑 1:21 的笔记").performClick()
                onNodeWithContentDescription("删除笔记").performClick()
                onNodeWithText("取消").performClick()
                onNodeWithText("取消").performClick()
                onNodeWithText("街角的早餐").performClick()
                runOnIdle { assertEquals(playback, opened) }
            }
            assertEquals("街角的早餐", PersonalLibrary(file).notes.value.single().text)
        } finally {
            dir.deleteRecursively()
        }
    }
}
