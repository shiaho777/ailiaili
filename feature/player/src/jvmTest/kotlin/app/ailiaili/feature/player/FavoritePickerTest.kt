package app.ailiaili.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.FavFolder
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FavoritePickerTest {
    @Test
    fun pinnedFoldersAppearFirstAndSearchKeepsHiddenSelections() = runComposeUiTest {
        var folders by mutableStateOf((1L..30L).map { FavFolder(it, "文件夹$it", 1, favored = it == 1L) })
        setContent {
            MaterialTheme {
                Box(Modifier.size(360.dp, 380.dp)) {
                    FavoritePicker(folders, listOf(30L), true, {}) { id ->
                        folders = folders.map { if (it.id == id) it.copy(favored = !it.favored) else it }
                    }
                }
            }
        }
        onNodeWithText("文件夹30").assertIsDisplayed().performClick()
        onNodeWithText("已选 2 个").assertIsDisplayed()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找收藏夹"))).performTextInput("22")
        onNodeWithText("文件夹22").performClick()
        onNodeWithText("已选 3 个").assertIsDisplayed()
        assertEquals(listOf(1L, 22L, 30L), folders.filter { it.favored }.map { it.id })
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找收藏夹"))).performTextClearance()
        onNodeWithText("文件夹30").assertIsOn()
    }
}
