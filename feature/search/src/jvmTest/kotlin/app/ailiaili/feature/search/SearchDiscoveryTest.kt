package app.ailiaili.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.PinnedSearch
import app.ailiaili.core.model.ContentKind
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class SearchDiscoveryTest {
    @Test
    fun suggestionsPreserveThePinnedTargetWithoutDuplicatingHistory() {
        val pin = PinnedSearch("Kotlin", ContentKind.Video, "pubdate")
        val rows = searchSuggestions("kot", listOf("KOTLIN", "Learn Kotlin"), listOf("Kotlin"), listOf(pin))
        assertEquals(listOf("Kotlin", "Learn Kotlin"), rows.map { it.label })
        assertEquals(pin, rows.first().pin)
        assertEquals(SearchOrder.Latest, rows.first().pin?.toQuery()?.order)
    }

    @Test
    fun failedRefreshPreservesThePreviousRankingUntilRecovery() {
        val failed = SearchTrends(listOf("春", "夏"), loading = true).receive(Result.failure(IllegalStateException()))
        assertEquals(SearchTrends(listOf("春", "夏"), failed = true), failed)
        assertEquals(SearchTrends(listOf("秋")), failed.receive(Result.success(listOf("秋"))))
    }

    @Test
    fun wideHistoryScrollsWithoutMovingTheRankingAndCanRemoveOnlyCheckedItems() = runComposeUiTest {
        val words = List(20) { "词条$it" }
        var removed = emptySet<String>()
        setContent {
            MaterialTheme {
                Box(Modifier.size(890.dp, 350.dp)) {
                    SearchDiscovery(words, SearchTrends(listOf("热搜一")), emptyList(), ContentKind.Video,
                        SearchOrder.Latest, true, {}, { fail() }, {}, { removed = it }, {}, { _, _ -> }, {})
                }
            }
        }
        onNodeWithText("管理").performClick()
        onNodeWithText("词条0").performClick()
        onNodeWithText("词条19").performScrollTo().performClick()
        onNodeWithText("热搜一").assertIsDisplayed()
        onNodeWithText("删除 2 条").assertIsDisplayed().performClick()
        assertEquals(setOf("词条0", "词条19"), removed)
    }

    @Test
    fun narrowHistoryExpandsAndClearingEverythingRequiresConfirmation() = runComposeUiTest {
        val words = List(6) { "词条$it" }
        var removed = emptySet<String>()
        setContent {
            MaterialTheme {
                Box(Modifier.size(340.dp, 540.dp)) {
                    SearchDiscovery(words, SearchTrends(listOf("热词")), emptyList(), ContentKind.User,
                        SearchOrder.Relevance, true, {}, {}, {}, { removed = it }, {}, { _, _ -> }, {})
                }
            }
        }
        onNodeWithText("词条5").assertDoesNotExist()
        onNodeWithText("显示全部 6 条").performClick()
        onNodeWithText("词条5").assertIsDisplayed()
        onNodeWithText("管理").performClick()
        onNodeWithText("全选").performClick()
        onNodeWithText("删除 6 条").performClick()
        onNodeWithText("取消").performClick()
        assertTrue(removed.isEmpty())
        onNodeWithText("删除 6 条").performClick()
        onNodeWithText("清空").performClick()
        assertEquals(words.toSet(), removed)
    }

    @Test
    fun keyboardEditsTheFocusedFieldAndReplacesTheSelectedText() = runComposeUiTest {
        val editor = SearchEditor("bilide")
        setContent {
            MaterialTheme {
                val requester = remember { FocusRequester() }
                SearchHeader(editor, {}, false, ContentKind.Video, {}, {}, null, {}, requester, true, {}, { false }, autoFocus = true)
            }
        }
        val field = onNode(hasSetTextAction())
        field.assertIsFocused().performKeyInput { pressKey(Key.Backspace) }
        runOnIdle {
            assertEquals("bilid", editor.value.text)
            editor.selectAll()
        }
        field.performTextInput("测试")
        field.performTextInput("视频")
        runOnIdle { assertEquals("测试视频", editor.value.text) }
    }

    @Test
    fun fillEditAndPinNeverSubmitAndRefreshRemainsAvailableAfterFailure() = runComposeUiTest {
        var searched = ""
        var pin: PinnedSearch? = null
        var refreshed = false
        var recording by mutableStateOf(true)
        setContent {
            MaterialTheme {
                val editor = remember { SearchEditor() }
                val requester = remember { FocusRequester() }
                androidx.compose.foundation.layout.Column(Modifier.size(380.dp, 600.dp)) {
                    SearchHeader(editor, { searched = editor.value.text }, false, ContentKind.Video, {}, {},
                        null, {}, requester, recording, {}, { false })
                    SearchDiscovery(listOf("历史词"), SearchTrends(listOf("热词"), failed = true), emptyList(),
                        ContentKind.Video, SearchOrder.Latest, recording, { recording = it }, { searched = it },
                        editor::fill, {}, {}, { value, _ -> pin = value }, { refreshed = true })
                }
            }
        }
        onNodeWithText("不记录").performClick()
        assertFalse(recording)
        onNodeWithContentDescription("固定搜索：历史词").performClick()
        assertEquals(PinnedSearch("历史词", ContentKind.Video, "pubdate"), pin)
        onNodeWithText("重试").performClick()
        assertTrue(refreshed)
        onNodeWithContentDescription("填入搜索框：热词").performClick()
        onNode(hasSetTextAction()).performTextInput("合集")
        assertEquals("", searched)
        onNodeWithText("搜索").performClick()
        assertEquals("热词合集", searched)
    }
}
