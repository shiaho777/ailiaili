package app.ailiaili.feature.space

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.*
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.*

private val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
    _, method, _ -> error(method.name)
} as BiliRepository

private class SpaceFixture(val size: Int = 6) : BiliRepository by unsupported {
    override val session = MutableStateFlow(Session())
    val videos = (1..size).map { VideoItem("BV$it", title = "第${it}回", ownerMid = 8L, durationSec = it * 100) }
    var setLoads = 0
    override suspend fun space(mid: Long, refresh: Boolean) = Result.success(SpaceInfo(mid, "海岸", "", "旅行", 5, 6))
    override suspend fun spaceVideos(mid: Long, page: Int, order: String, keyword: String) =
        Result.success(ItemPage((if (order == "click") videos.reversed() else videos).filter { it.title.contains(keyword) }, false))
    override suspend fun creatorFeed(mid: Long, offset: String?) =
        Result.success(DynamicFeed(listOf(DynamicEntry("7", "海岸", mid, "", 0, "看日出")), null, false))
    override suspend fun spaceCollections(mid: Long, page: Int) =
        Result.success(ItemPage(listOf(SpaceCollection(13, "日落", "", videos.size)), false))
    override suspend fun spaceCollectionVideos(mid: Long, id: Long, series: Boolean, page: Int): Result<List<VideoItem>> {
        setLoads++
        return Result.success(videos.drop((page - 1) * 30).take(30))
    }
    override suspend fun spaceFolders(mid: Long, page: Int) =
        Result.success(ItemPage(listOf(FavFolder(9, "风景", 6), FavFolder(10, "未公开", 1, privateFolder = true)), false))
    override suspend fun favVideos(mediaId: Long, page: Int, keyword: String) =
        Result.success(ItemPage(videos.filter { it.title.contains(keyword) }, false))
}

@OptIn(ExperimentalTestApi::class)
class SpaceUiTest {
    @Test
    fun collectionSearchNavigationRefreshAndQueue() = runComposeUiTest {
        val repo = SpaceFixture()
        val vm = SpaceViewModel(8, repo)
        val recent = MutableStateFlow(emptyList<ResumePlayback>())
        var width by mutableIntStateOf(1024)
        var queue = emptyList<VideoItem>()
        var post = ""
        var exits = 0
        setContent {
            BiliTheme(ThemeMode.Dark, "#E3ECFF") {
                Box(Modifier.size(width.dp, 690.dp)) {
                    ProvideWindowForm {
                        SpaceRoute(8, { exits++ }, {}, {}, { queue = it }, { _, _ -> }, { post = it }, {}, {}, true, recent, vm)
                    }
                }
            }
        }
        waitUntil(timeoutMillis = 5000) { vm.info != null }
        onNodeWithText("合集").performClick()
        onNodeWithText("日落").performClick()
        waitUntil(timeoutMillis = 5000) { vm.collection?.pager?.rows?.size == 6 }
        onNodeWithContentDescription(vm.current.hint).performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription(vm.current.hint))).performTextInput("第3回")
        onNodeWithText("播放当前 1 个").performClick()
        assertEquals(listOf("BV3"), queue.map { it.bvid })
        onNodeWithContentDescription("刷新日落").performClick()
        waitUntil(timeoutMillis = 5000) { repo.setLoads == 2 }
        onNodeWithText("动态").performClick()
        onNodeWithText("查看动态").performClick()
        assertEquals("7", post)
        onNodeWithText("合集").performClick()
        onNodeWithText("播放当前 1 个").assertExists()
        onNodeWithContentDescription("返回").performClick()
        onNodeWithText("播放当前 6 个").assertExists()
        onNodeWithContentDescription("返回").performClick()
        assertNull(vm.collection)
        assertEquals(0, exits)
        runOnIdle { width = 360 }
        onNodeWithText("收藏").performClick()
        onNodeWithText("未公开").assertDoesNotExist()
        onNodeWithText("风景").performClick()
        onNodeWithContentDescription(vm.current.hint).performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription(vm.current.hint))).performTextInput("第5回")
        waitUntil(timeoutMillis = 5000) { vm.folder?.pager?.rows?.size == 1 }
        onNodeWithText("播放当前 1 个").performClick()
        assertEquals(listOf("BV5"), queue.map { it.bvid })
        onNodeWithText("投稿").performClick()
        onNodeWithContentDescription("切换列表").performClick()
        onNodeWithContentDescription("切换网格").assertExists()
        onNodeWithText("主页").performClick()
        onNodeWithText("最新投稿").assertExists()
    }

    @Test
    fun keepsListScrollAcrossTabsAndBuildsFullFilteredCollection() = runComposeUiTest {
        val repo = SpaceFixture(64)
        val vm = SpaceViewModel(8, repo)
        val recent = MutableStateFlow(emptyList<ResumePlayback>())
        var queue = emptyList<VideoItem>()
        setContent {
            BiliTheme(ThemeMode.Light, "#E3ECFF") {
                Box(Modifier.size(980.dp, 620.dp)) {
                    ProvideWindowForm {
                        SpaceRoute(8, {}, {}, {}, { queue = it }, { _, _ -> }, {}, {}, {}, true, recent, vm)
                    }
                }
            }
        }
        waitUntil(timeoutMillis = 5000) { vm.uploads.base.rows.size == 64 }
        onAllNodesWithText("投稿").onFirst().performClick()
        onNodeWithText("最多播放").performClick()
        waitUntil(timeoutMillis = 5000) { vm.uploads.pager.rows.firstOrNull()?.bvid == "BV64" }
        assertEquals("BV1", vm.uploads.base.rows.first().bvid)
        onNodeWithContentDescription("切换列表").performClick()
        onNode(hasScrollToIndexAction()).performScrollToIndex(32)
        onNodeWithText("第32回").assertIsDisplayed()
        onNodeWithText("动态").performClick()
        onNodeWithText("投稿").performClick()
        onNodeWithText("第32回").assertIsDisplayed()
        onNodeWithText("合集").performClick()
        onNodeWithText("日落").performClick()
        waitUntil(timeoutMillis = 5000) { vm.collection?.pager?.rows?.size == 30 }
        onNodeWithContentDescription(vm.current.hint).performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription(vm.current.hint))).performTextInput("第6")
        onNodeWithText("加载全部").performClick()
        waitUntil(timeoutMillis = 5000) { vm.collection?.pager?.rows?.size == 64 }
        onNodeWithText("播放当前 6 个").performClick()
        assertEquals(listOf(6, 60, 61, 62, 63, 64).map { "BV$it" }, queue.map { it.bvid })
        assertEquals(3, repo.setLoads)
    }
}
