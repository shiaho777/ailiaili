package app.ailiaili.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.VideoItem
import java.lang.reflect.Proxy
import kotlin.test.*
import kotlinx.coroutines.runBlocking

internal fun favoriteRepo(load: (Long, Int, String) -> ItemPage<VideoItem>): BiliRepository {
    val base = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
        _, method, _ -> error(method.name)
    } as BiliRepository
    return object : BiliRepository by base {
        override suspend fun favVideos(mediaId: Long, page: Int, keyword: String) =
            Result.success(load(mediaId, page, keyword))
    }
}

@OptIn(ExperimentalTestApi::class)
class FavoritesTest {
    private val folders = (1L..32L).map { FavFolder(it, "目录$it", if (it == 1L) 0 else 20) }

    @Test
    fun directoryPrefersPinsAndKeepsCurrentFolderUntilDeleted() {
        val directory = FavoriteDirectory()
        directory.update(folders, emptyList())
        assertEquals(2L, directory.selectedId)
        directory.select(folders.last())
        directory.update(folders, listOf(4L))
        assertEquals(32L, directory.selectedId)
        directory.update(folders.dropLast(1), listOf(4L))
        assertEquals(4L, directory.selectedId)
        directory.update(emptyList(), listOf(4L))
        assertNull(directory.selectedId)
    }

    @Test
    fun queueDeduplicatesAcrossPagesAndStopsOnRepeatedPage() = runBlocking {
        var calls = 0
        val vm = FavoriteVideosViewModel(10L, favoriteRepo { id, page, _ ->
            assertEquals(10L, id)
            check(++calls <= 3)
            val ids = if (page == 1) listOf(1L, 2L) else listOf(2L, 3L)
            ItemPage(ids.map { VideoItem(bvid = "BV$it", aid = it) }, true)
        })
        assertEquals(listOf(1L, 2L, 3L), vm.playableQueue().getOrThrow().map { it.aid })
        assertEquals(3, calls)
    }

    @Test
    fun compactSearchChangesTheFolderInPlaceAndKeepsTheGridWhenSelecting() = runComposeUiTest {
        val directory = FavoriteDirectory().also { it.update(folders, emptyList()) }
        val repo = favoriteRepo { id, _, query ->
            val video = VideoItem(bvid = "BV$id", aid = id, title = "视频$id$query", durationSec = 82)
            ItemPage(listOf(video), false, total = 128)
        }
        val vms = folders.associate { it.id to FavoriteVideosViewModel(it.id, repo) }
        var queue = emptyList<VideoItem>()
        setContent {
            MaterialTheme {
                Box(Modifier.size(375.dp, 660.dp)) {
                    FavoriteBrowser(directory, emptyList()) { folder, wide ->
                        val vm = vms.getValue(folder.id)
                        FavoriteContent(folder, vm, wide, true, true, {}, {}, { queue = it }, {})
                    }
                }
            }
        }
        onNodeWithContentDescription("查找收藏夹").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找收藏夹"))).performTextInput("32")
        onNodeWithText("目录32").performClick()
        val vm = vms.getValue(32L)
        waitUntil(timeoutMillis = 5000) { !vm.loading }
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索整个收藏夹"))).performTextInput("海")
        waitUntil(timeoutMillis = 5000) { vm.appliedQuery == "海" }
        onNodeWithContentDescription("下一页").assertDoesNotExist()
        onNodeWithContentDescription("收藏夹操作").performClick()
        onNodeWithText("多选").performClick()
        onNodeWithText("视频32海").performClick()
        onNodeWithTag("favorite-videos").assertDoesNotExist()
        onNodeWithText("移出").assertDoesNotExist()
        onNodeWithText("播放所选").performClick()
        assertEquals(listOf("视频32海"), queue.map { it.title })
    }

    @Test
    fun threeColumnGridFillsTheLastRowAndContinuesOnTheNextPage() = runComposeUiTest {
        val width = mutableStateOf(620)
        val vm = FavoriteVideosViewModel(1L, favoriteRepo { _, page, _ ->
            val ids = ((page - 1) * 20 + 1..minOf(91, page * 20)).filter { it != 9 }
            ItemPage(ids.map { VideoItem(bvid = "BV$it", title = "视频$it", aid = it.toLong()) }, page < 5, 91)
        })
        setContent {
            MaterialTheme {
                Box(Modifier.size(width.value.dp, 640.dp)) {
                    app.ailiaili.core.designsystem.ProvideWindowForm {
                        FavoriteContent(FavFolder(1L, "默认收藏夹", 91), vm, true, true, true, {}, {}, {}, {})
                    }
                }
            }
        }
        waitUntil(timeoutMillis = 5000) { !vm.loading }
        onNodeWithTag("favorite-grid").performScrollToIndex(20)
        val row = (20..22).map { onNodeWithText("视频$it").assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        assertEquals(1, row.map { it.top }.distinct().size)
        assertEquals(3, row.map { it.left }.distinct().size)
        onNodeWithText("1 / 5").assertIsDisplayed()
        onNodeWithContentDescription("下一页").performClick()
        onNodeWithText("视频23").assertIsDisplayed()
        onNodeWithContentDescription("上一页").performClick()
        width.value = 840
        waitUntil(timeoutMillis = 5000) { vm.items.size == 20 }
        onNodeWithTag("favorite-grid").performScrollToIndex(19)
        onNodeWithText("视频21").assertIsDisplayed()
        onNodeWithContentDescription("下一页").performClick()
        onNodeWithText("视频22").assertIsDisplayed()
    }

    @Test
    fun folderSwitchRestoresScrollAndSelectionPlaysOnlyPickedVideos() = runComposeUiTest {
        val directory = FavoriteDirectory().also { it.update(folders, emptyList()) }
        val repo = favoriteRepo { id, _, _ ->
            ItemPage((1L..20L).map { VideoItem(bvid = "BV$id-$it", aid = it, title = "视频$id-$it") }, false)
        }
        val vms = folders.associate { it.id to FavoriteVideosViewModel(it.id, repo) }
        var queue = emptyList<VideoItem>()
        setContent {
            MaterialTheme {
                Box(Modifier.size(960.dp, 630.dp)) {
                    FavoriteBrowser(directory, emptyList()) { folder, wide ->
                        val vm = vms.getValue(folder.id)
                        FavoriteContent(folder, vm, wide, false, true, {}, {}, { queue = it }, {}, onPin = {})
                    }
                }
            }
        }
        fun choose(name: String) = onNode(hasText(name) and hasAnyAncestor(hasTestTag("folder-list"))).performClick()
        waitUntil(timeoutMillis = 5000) { !vms.getValue(2L).loading }
        onNodeWithTag("favorite-videos").performScrollToIndex(19)
        onNodeWithText("视频2-20").assertIsDisplayed()
        choose("目录3")
        waitUntil(timeoutMillis = 5000) { !vms.getValue(3L).loading }
        onNodeWithText("视频3-1").assertIsDisplayed()
        choose("目录2")
        onNodeWithText("视频2-20").assertIsDisplayed()
        onNodeWithText("多选").performClick()
        onNodeWithText("视频2-20").performClick()
        onNodeWithText("播放所选").performClick()
        assertEquals(listOf("视频2-20"), queue.map { it.title })
        onNodeWithText("移出").performClick()
        onNodeWithText("取消").performClick()
        onNodeWithText("视频2-20").assertIsDisplayed()
        onNodeWithTag("folder-list").performScrollToIndex(31)
        onNodeWithText("视频2-20").assertIsDisplayed()
    }
}
