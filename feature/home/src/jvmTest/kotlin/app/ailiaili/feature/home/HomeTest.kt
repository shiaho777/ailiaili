package app.ailiaili.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.ContentFilter
import app.ailiaili.core.designsystem.ProvideWindowForm
import app.ailiaili.core.model.*
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.*

private val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
    _, method, _ -> error(method.name)
} as BiliRepository

internal fun videos(prefix: String, count: Int = 36) = (1..count).map {
    VideoItem("BV$prefix-$it", title = "$prefix 视频 $it", author = "作者$it", durationSec = 60 * it,
        durationText = "$it:00", ownerMid = it.toLong(), viewCount = it * 123L)
}

internal class HomeFixture : BiliRepository by unsupported {
    override val settings = MutableStateFlow(AppSettings())
    override val session = MutableStateFlow(Session())
    override fun updateSettings(block: (AppSettings) -> AppSettings) {
        settings.value = block(settings.value)
    }
    val calls = mutableListOf<Int>()
    var results: suspend (Int) -> Result<List<VideoItem>> = { Result.success(videos("推荐$it")) }
    var areasFail = false
    var areaCalls = 0

    override suspend fun recommend(brush: Int): Result<List<VideoItem>> {
        calls += brush
        return results(brush)
    }
    override suspend fun ranking() = Result.success(videos("榜单", 100))
    override suspend fun popular(page: Int) = Result.success(videos("热门$page"))
    override suspend fun liveAreas(): Result<List<LiveArea>> {
        areaCalls++
        return if (areasFail) Result.failure(Exception("未连接")) else Result.success(listOf(LiveArea(1, "电台")))
    }
    override suspend fun liveList(page: Int, parentAreaId: Int) =
        Result.success(listOf(VideoItem(roomId = if (parentAreaId > 0) 123 else 456, title = "晨间电台", author = "山海")))
}

@OptIn(ExperimentalTestApi::class)
internal class HomeTest {
    @Test
    fun startupRecommendationsAreUsedOnceAndOnlyForTheOriginalAccountAndSource() = runBlocking {
        val repo = HomeFixture()
        StartupRecommendations.start(repo)
        assertNull(StartupRecommendations.take(repo))
        repo.updateSettings { it.copy(acceptedDisclaimerVersion = DISCLAIMER_VERSION, startupPage = StartupPage.Home) }
        StartupRecommendations.start(repo)
        assertEquals("推荐1 视频 1", StartupRecommendations.take(repo)?.getOrThrow()?.first()?.title)
        assertNull(StartupRecommendations.take(repo))
        assertEquals(listOf(1), repo.calls)
        StartupRecommendations.start(repo)
        repo.session.value = Session(sessData = "test", dedeUserId = "1")
        assertNull(StartupRecommendations.take(repo))
        StartupRecommendations.start(repo)
        repo.updateSettings { it.copy(recommendSource = RecommendSource.App) }
        assertNull(StartupRecommendations.take(repo))
    }

    private fun main(block: () -> Unit) = runBlocking { withContext(Dispatchers.Main) { block() } }

    @Test
    fun previousBatchKeepsPaginationPositionAndPreviewWithoutRequests() = main {
        val repo = HomeFixture()
        val vm = HomeViewModel(repo)
        vm.loadMore()
        vm.feed.position = GridPlace(18, 55)
        vm.feed.previewPage = 13
        vm.refresh()
        assertEquals("推荐3 视频 1", vm.feed.items.first().title)
        vm.feed.move(true)
        assertEquals(72, vm.feed.items.size)
        assertEquals(GridPlace(18, 55), vm.feed.pending)
        assertEquals(13, vm.feed.previewPage)
        vm.feed.move(false)
        assertEquals("推荐3 视频 1", vm.feed.items.first().title)
        assertEquals(listOf(1, 2, 3), repo.calls)
        vm.loadMore()
        assertEquals(4, repo.calls.last())
    }

    @Test
    fun historyHasABoundAndBranchesAfterGoingBack() = main {
        val vm = HomeViewModel(HomeFixture())
        repeat(7) { vm.refresh() }
        repeat(7) { vm.feed.move(true) }
        assertFalse(vm.feed.hasPrevious)
        assertEquals(4, vm.feed.page)
        assertTrue(vm.feed.hasNext)
        vm.refresh()
        assertFalse(vm.feed.hasNext)
    }

    @Test
    fun failedAndEmptyRefreshKeepPriorContentAndRetryCursor() = main {
        val repo = HomeFixture()
        val vm = HomeViewModel(repo)
        val first = vm.feed.items
        repo.results = { Result.failure(Exception("离线")) }
        vm.loadMore()
        assertEquals("离线", vm.feed.paginationError)
        vm.refresh()
        assertEquals(first, vm.feed.items)
        assertFalse(vm.feed.hasPrevious)
        repo.results = { Result.success(emptyList()) }
        vm.refresh()
        assertNotNull(vm.feed.error)
        assertEquals(first, vm.feed.items)
        repo.results = { Result.success(videos("下一批")) }
        vm.refresh()
        assertEquals(listOf(1, 2, 2, 2, 2), repo.calls)
        vm.feed.move(true)
        assertEquals(first, vm.feed.items)
    }

    @Test
    fun cancelledReadsAndLateResultsCannotReplaceAnotherChannel() = main {
        val repo = HomeFixture()
        val vm = HomeViewModel(repo)
        val delayed = CompletableDeferred<Result<List<VideoItem>>>()
        repo.results = { delayed.await() }
        vm.refresh()
        repo.results = { Result.success(videos("较新")) }
        vm.refresh()
        vm.select(HomeTab.Popular)
        delayed.complete(Result.success(videos("旧")))
        assertEquals("热门1 视频 1", vm.feed.items.first().title)
        vm.select(HomeTab.Recommend)
        assertEquals("较新 视频 1", vm.feed.items.first().title)
        repo.settings.value = AppSettings(recommendSource = RecommendSource.App)
        vm.onSourceChanged()
        assertFalse(vm.feed.hasPrevious)
    }

    @Test
    fun rankingKeepsOriginalPlaceAndLiveAreasRetryAndRememberQueries() = main {
        val repo = HomeFixture()
        val vm = HomeViewModel(repo)
        vm.select(HomeTab.Ranking)
        assertFalse(vm.feed.hasMore)
        assertEquals("第 31 名", vm.feed.items.findInFeed("作者31", VideoLength.Any).single().reason)
        assertEquals(5, vm.feed.items.findInFeed("", VideoLength.Short).size)
        assertEquals(1, vm.feed.items.findInFeed("作者31 BV榜单-31", VideoLength.Long).size)
        assertEquals(0, repo.areaCalls)
        repo.areasFail = true
        vm.select(HomeTab.Live)
        assertTrue(vm.areaError)
        repo.areasFail = false
        vm.fetchAreas()
        assertFalse(vm.areaError)
        vm.selectLiveArea(1)
        vm.feed.query = "山海 123"
        vm.selectLiveArea(-1)
        assertEquals("", vm.feed.query)
        vm.selectLiveArea(1)
        assertEquals(123L, vm.feed.items.findInFeed(vm.feed.query, VideoLength.Any).single().roomId)
    }

    @Test
    fun queueSkipsLiveAndAllowsReorderingWithoutMutatingPlaybackSnapshot() {
        val (first, second) = videos("选片", 2)
        val queue = HomeQueue()
        queue.toggle(VideoItem(roomId = 3))
        queue.toggle(first)
        queue.toggle(second)
        assertEquals("2 条 · 3:00", queue.items.queueSummary())
        queue.move(second, -1)
        var played = emptyList<VideoItem>()
        queue.play { played = it }
        queue.toggle(first.copy(title = "同一视频"))
        assertEquals(listOf(second), queue.items)
        queue.clear()
        assertEquals(listOf(second, first), played)
    }

    @Test
    fun resumeGroupsPartsOnlyOnShelfAndSortsByRemainingTime() {
        fun part(id: String, cid: Long, duration: Long) =
            ResumePlayback(VideoItem(id, cid = cid), "$cid", 0, 10_000, duration)
        val entries = listOf(part("a", 1, 15000), part("a", 2, 11500), part("b", 3, 13000))
        assertEquals(listOf(entries[0], entries[2]), entries.distinctVideos())
        assertEquals(listOf(entries[1], entries[2]), entries.resumeOrder(true).distinctVideos())
        assertEquals(3, entries.resumeOrder(true).size)
    }

    @Test
    fun selectionSpansTabsAndSearchNeverQueuesLiveRooms() = runComposeUiTest {
        val vm = HomeViewModel(HomeFixture())
        var played = emptyList<VideoItem>()
        var width by mutableIntStateOf(935)
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(width.dp, 625.dp)) {
                    ProvideWindowForm {
                        HomeBrowse(vm, rememberSaveableStateHolder(), emptyList(), false, true,
                            {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, { played = it })
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("选片").performClick()
        onNodeWithText("推荐1 视频 1").performClick()
        onNodeWithText("热门").performClick()
        onNodeWithText("5 分钟内").performClick()
        onNodeWithText("热门1 视频 3").performClick()
        onNodeWithText("编排").performClick()
        onNodeWithContentDescription("上移第 2 条").performClick()
        onNodeWithText("按顺序播放").performClick()
        assertEquals(listOf("热门1 视频 3", "推荐1 视频 1"), played.map { it.title })
        onNodeWithText("排行榜").performClick()
        onNodeWithText("11–20").performClick()
        waitForIdle()
        onNodeWithText("第 11 名").assertIsDisplayed()
        onNodeWithText("直播").performClick()
        onNodeWithText("电台").performClick()
        width = 355
        waitForIdle()
        onNodeWithContentDescription("在本页查找").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找已加载内容"))).performTextInput("123")
        onNodeWithText("晨间电台").assertIsDisplayed()
        assertEquals(2, vm.queue.items.size)
    }

    @Test
    fun findAndRulesShareOnePanelWithoutSavingTemporaryQueries() = runComposeUiTest {
        val repo = HomeFixture()
        val vm = HomeViewModel(repo)
        var width by mutableIntStateOf(920)
        try {
            setContent {
                BiliTheme(ThemeMode.Light, accentHex = "#E3ECFF") {
                    Box(Modifier.size(width.dp, if (width < 400) 432.dp else 650.dp)) {
                        ProvideWindowForm {
                            HomeBrowse(vm, rememberSaveableStateHolder(), emptyList(), false, true,
                                {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, {})
                        }
                    }
                }
            }
            onNodeWithText("粘贴链接").assertDoesNotExist()
            onNodeWithText("内容筛选").assertDoesNotExist()
            onNodeWithContentDescription("在本页查找").performClick()
            onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找已加载内容"))).performTextInput("作者3")
            onNodeWithText("匹配 8 条").assertExists()
            onNodeWithContentDescription("选择查找范围").performClick()
            onNodeWithText("标题").performClick()
            onNodeWithText("匹配 0 条").assertExists()
            onNodeWithContentDescription("选择查找范围").performClick()
            onNodeWithText("UP 主").performClick()
            onNodeWithText("只看").performClick()
            onNodeWithContentDescription("UP 主名称关键词").performTextInput("作者3")
            onNodeWithText("屏蔽").performClick()
            onNodeWithContentDescription("标题关键词").performTextInput("35")
            onNodeWithText("本页预览 7 / 8").assertIsDisplayed()
            assertFalse(ContentFilter.active)
            onNodeWithText("应用到全局").performClick()
            waitForIdle()
            assertEquals("作者3", repo.settings.value.includeUpKeyword)
            assertEquals("35", repo.settings.value.filterTitleKeyword)
            onNodeWithText("匹配 7 条 · 规则隐藏 1 条").assertExists()
            onNodeWithText("屏蔽 1").performClick()
            onNodeWithContentDescription("标题关键词").performTextReplacement("视频")
            onNodeWithText("本页预览 0 / 8").assertExists()
            onNodeWithText("取消").performClick()
            onNodeWithContentDescription("退出本页查找").performClick()
            assertEquals("35", repo.settings.value.filterTitleKeyword)
            assertTrue(ContentFilter.active)
            assertEquals("", vm.feed.query)
            assertEquals(FindScope.All, vm.feed.findScope)
            runOnIdle { width = 355 }
            onNodeWithContentDescription("更多首页操作").performClick()
            onNodeWithText("粘贴链接").assertDoesNotExist()
            onNodeWithText("内容筛选").assertDoesNotExist()
            onNodeWithText("观看历史").performClick()
            onNodeWithContentDescription("在本页查找").performClick()
            onNodeWithText("只看 1").performClick()
            onNodeWithText("应用到全局").assertIsDisplayed()
            val editor = hasScrollToIndexAction() and hasAnyDescendant(hasContentDescription("标题关键词"))
            onNode(editor).performScrollToNode(hasText("清空只看条件"))
            onNodeWithText("清空只看条件").assertIsDisplayed().performClick()
            onNodeWithText("屏蔽 1").performClick()
            onNode(editor).performScrollToNode(hasText("清空屏蔽规则"))
            onNodeWithText("清空屏蔽规则").assertIsDisplayed().performClick()
            onNodeWithText("应用到全局").performClick()
            waitForIdle()
            assertFalse(ContentFilter.active)
            assertEquals(AppSettings(), repo.settings.value)
        } finally {
            ContentFilter.load(AppSettings())
        }
    }

    @Test
    fun scopesMatchOnlyChosenFieldsAndSurviveBatchNavigation() = main {
        val vm = HomeViewModel(HomeFixture())
        val feed = vm.feed
        feed.query = "作者12"
        feed.findScope = FindScope.Title
        assertTrue(feed.matching(feed.items).isEmpty())
        feed.findScope = FindScope.Creator
        assertEquals("作者12", feed.matching(feed.items).single().author)
        vm.refresh()
        feed.findScope = FindScope.Id
        feed.query = "bv推荐2-23"
        assertEquals("作者23", feed.matching(feed.items).single().author)
        feed.move(true)
        assertEquals(FindScope.Creator, feed.findScope)
        assertEquals("作者12", feed.query)
        feed.move(false)
        assertEquals(FindScope.Id, feed.findScope)
        assertEquals("bv推荐2-23", feed.query)
        vm.select(HomeTab.Live)
        assertEquals(456L, vm.feed.items.findInFeed("456", VideoLength.Any, FindScope.Id).single().roomId)
        assertTrue(vm.feed.items.findInFeed("456", VideoLength.Any, FindScope.Creator).isEmpty())
    }

    @Test
    fun previousBatchAndClosingFindReturnToTheSameGridItems() = runComposeUiTest {
        val vm = HomeViewModel(HomeFixture())
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#E3EDFF") {
                Box(Modifier.size(910.dp, 630.dp)) {
                    ProvideWindowForm {
                        HomeBrowse(vm, rememberSaveableStateHolder(), emptyList(), false, true,
                            {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, {})
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("home-grid").performScrollToIndex(15)
        waitForIdle()
        onNodeWithText("推荐1 视频 16").assertIsDisplayed()
        onNodeWithText("换一批").performClick()
        waitForIdle()
        onNodeWithText("推荐2 视频 1").assertIsDisplayed()
        onNodeWithContentDescription("上一批推荐").performClick()
        waitForIdle()
        onNodeWithText("推荐1 视频 16").assertIsDisplayed()
        onNodeWithContentDescription("在本页查找").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找已加载内容"))).performTextInput("作者35")
        onNodeWithText("推荐1 视频 35").assertIsDisplayed()
        onNodeWithContentDescription("退出本页查找").performClick()
        waitForIdle()
        onNodeWithText("推荐1 视频 16").assertIsDisplayed()
        onNodeWithContentDescription("下一批推荐").performClick()
        waitForIdle()
        onNodeWithText("推荐2 视频 1").assertIsDisplayed()
    }

    @Test
    fun gridAccountsForResumeShelfWhenEnteringAndLeavingFeed() = runComposeUiTest {
        val vm = HomeViewModel(HomeFixture())
        val resume = listOf(ResumePlayback(VideoItem("BVother", cid = 2, title = "上次观看"), "", 0, 12_000, 70_000))
        var preview by mutableStateOf(false)
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(910.dp, 640.dp)) {
                    ProvideWindowForm {
                        val state = rememberSaveableStateHolder()
                        if (!preview) HomeBrowse(vm, state, resume, false, true,
                            {}, {}, {}, { preview = true }, {}, {}, {}, {}, { _, _ -> }, {})
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("home-grid").performScrollToIndex(16)
        waitForIdle()
        val expected = vm.feed.position.index - 1
        assertTrue(expected > 0)
        onNodeWithText("片流").performClick()
        waitForIdle()
        assertEquals(expected, vm.feed.previewPage)
        runOnIdle {
            vm.feed.previewPage = 24
            vm.feed.followPreview = true
            preview = false
        }
        waitForIdle()
        onNodeWithText("推荐1 视频 25").assertIsDisplayed()
        assertFalse(vm.feed.followPreview)
    }

    @Test
    fun resumeDialogStillOpensSpecificPartsAfterGroupingAndSorting() = runComposeUiTest {
        val first = ResumePlayback(VideoItem("BV1", cid = 11, title = "第一集"), "第一集", 0, 15000L, 100000L)
        val second = first.copy(video = first.video.copy(cid = 12, title = "第二集"), partLabel = "第二集", positionMs = 92000L)
        val other = first.copy(video = first.video.copy(bvid = "BV2", title = "另一部作品"))
        var opened: ResumePlayback? = null
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#E3EDFF") {
                Box(Modifier.size(920.dp, 670.dp)) {
                    HomeResumeShelf(listOf(first, second, other), { opened = it }, {})
                }
            }
        }
        onNodeWithText("第二集").assertDoesNotExist()
        onNodeWithText("另一部作品").assertIsDisplayed()
        onNodeWithText("快看完").performClick()
        onNodeWithText("第二集").assertIsDisplayed()
        onNodeWithContentDescription("收起继续观看").performClick()
        onNodeWithText("第二集").assertDoesNotExist()
        onNodeWithText("全部 3").performClick()
        onNodeWithText("第一集").performClick()
        assertEquals(first, opened)
    }

    @Test
    fun resumeCardsAlignPageAndRecoverAfterRemovingTheOnlyLastItem() = runComposeUiTest {
        val items = (1..5).map {
            val title = if (it == 1) "一个会自动换成两行的很长很长的视频标题，检查封面是否仍然和短标题对齐" else "短标题$it"
            ResumePlayback(VideoItem("BV$it", cid = it.toLong(), title = title), "", 0, it * 10_000L, 100_000)
        }
        var entries by mutableStateOf(items)
        var opened: ResumePlayback? = null
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                Box(Modifier.size(866.dp, 400.dp)) {
                    HomeResumeShelf(entries, { opened = it }, { entries = entries - it })
                }
            }
        }
        val first = onNodeWithText(items.first().video.title).fetchSemanticsNode().boundsInRoot
        val second = onNodeWithText("短标题2").fetchSemanticsNode().boundsInRoot
        assertEquals(first.top, second.top)
        assertEquals(first.bottom, second.bottom)
        assertEquals(
            onNodeWithText("剩 1:30", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top,
            onNodeWithText("剩 1:20", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top,
        )
        onNodeWithContentDescription("上一组续看").assertIsNotEnabled()
        onNodeWithContentDescription("下一组续看").performClick()
        onNodeWithText("短标题3").assertIsDisplayed().performClick()
        assertEquals(items[2], opened)
        onNodeWithContentDescription("下一组续看").performClick()
        onNodeWithContentDescription("下一组续看").assertIsNotEnabled()
        onNodeWithContentDescription("移出继续观看：短标题5").performClick()
        onNodeWithText("短标题4").assertIsDisplayed()
        onNodeWithText("快看完").performClick()
        onNodeWithContentDescription("上一组续看").assertIsNotEnabled()
        onNodeWithText("短标题4").assertIsDisplayed()
        onNodeWithText("最近").performClick()
        onNodeWithText(items.first().video.title).assertIsDisplayed()
    }

    @Test
    fun homeSearchAndFindAreSeparateAndCurrentTabReturnsToTopWithoutRefreshing() = runComposeUiTest {
        val repo = HomeFixture()
        val vm = HomeViewModel(repo)
        var searches = 0
        var compact by mutableStateOf(false)
        var width by mutableIntStateOf(889)
        setContent {
            BiliTheme(ThemeMode.Light, accentHex = "#E3EDFF") {
                Box(Modifier.size(width.dp, 640.dp)) {
                    ProvideWindowForm {
                        HomeBrowse(vm, rememberSaveableStateHolder(), emptyList(), compact, true,
                            { searches++ }, {}, {}, {}, { compact = !compact }, {}, {}, {}, { _, _ -> }, {})
                    }
                }
            }
        }
        onNodeWithContentDescription("搜索").performClick()
        assertEquals(1, searches)
        onNodeWithText("紧凑").performClick()
        onNodeWithText("大图").assertIsDisplayed().performClick()
        onNodeWithTag("home-grid").performScrollToIndex(18)
        waitForIdle()
        val calls = repo.calls.size
        onNodeWithText("推荐").performClick()
        onNodeWithText("推荐1 视频 1").assertIsDisplayed()
        assertEquals(calls, repo.calls.size)
        onNodeWithContentDescription("在本页查找").performClick()
        onNodeWithContentDescription("搜索").assertDoesNotExist()
        val input = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找已加载内容")))
        input.assertIsFocused().performTextInput("作者30")
        onNodeWithText("推荐1 视频 30").assertIsDisplayed()
        input.performKeyInput { pressKey(Key.Escape) }
        onNodeWithContentDescription("搜索").assertIsDisplayed()
        assertEquals(1, searches)
        runOnIdle { width = 340 }
        onNodeWithContentDescription("在本页查找").assertIsDisplayed().performClick()
        onNodeWithContentDescription("查找已加载内容").assertIsDisplayed()
        onNodeWithContentDescription("退出本页查找").performClick()
        onNodeWithContentDescription("搜索").assertIsDisplayed()
    }
}
