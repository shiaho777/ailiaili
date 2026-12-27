package app.ailiaili.feature.mine

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.model.*
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class MineTest {
    private val mark = ResumePlayback(VideoItem(bvid = "BV17", cid = 1, title = "海边日记", author = "小林"), "上集", 42, 81000, 90000)
    private val later = TimeNote(mark, "蓝色海面")
    private val earlier = TimeNote(mark.copy(positionMs = 4000), "钓鱼")
    private val other = TimeNote(mark.copy(video = mark.video.copy(cid = 2), partLabel = "下集"), "灯塔")
    private val cache = CacheEntry("BV32", "海边灯塔", "", "/test", null, 80, 34)
    private val shelf = MineShelf(listOf(mark), listOf(later, other, earlier), listOf(cache),
        listOf(FavFolder(2, "摄影", 3), FavFolder(5, "海边旅行", 1)), listOf(5, 999))
    private val profile = MineProfile(ProfileState.Unavailable, UserState(true, 1234, "小林"))

    @Test
    fun matchesAcrossFieldsAndKeepsPartsSeparate() {
        assertEquals(listOf(earlier, later), shelf.results(null, "", VideoFilter.All).groups.first())
        assertEquals(listOf(other), shelf.results(null, "", VideoFilter.All).groups.last())
        assertEquals("海边日记 · 上集 · 小林\nBV17\n0:04  钓鱼\n1:21  蓝色海面", shelf.results(null, "", VideoFilter.All).groups.first().outline())
        assertEquals(listOf(later), shelf.results(null, "  bv17  小林   1:21 上集 ", VideoFilter.All).groups.flatten())
        assertEquals(listOf(other), shelf.results(null, "下集 灯塔", VideoFilter.All).groups.flatten())
        assertEquals(listOf(5L, 2L), shelf.orderedFolders.map { it.id })
        val result = shelf.results(null, "海边", VideoFilter.All)
        assertEquals(listOf(3, 3, 1), ShelfType.entries.map(result::size))
    }

    @Test
    fun usesLocalShelfDuringNetworkFailureAndKeepsSelectionWhenResizing() = runComposeUiTest {
        var width by mutableStateOf(960)
        var played: ResumePlayback? = null
        var local: CacheEntry? = null
        var pinned: Pair<Long, Boolean>? = null
        setContent {
            MaterialTheme {
                Box(Modifier.size(width.dp, 660.dp)) {
                    MinePage(profile, shelf, {}, {}, {}, {}, { played = it },
                        { local = it }, {}, {}, { id, selected -> pinned = id to selected }, {})
                }
            }
        }
        onNodeWithText("资料加载失败，点此重试").assertIsDisplayed()
        onNodeWithText("笔记 3").performClick()
        runOnIdle { width = 320 }
        onNodeWithContentDescription("编辑 0:04 的笔记").performScrollTo().assertIsDisplayed()
        onNodeWithText("0:04").performClick()
        runOnIdle { assertEquals(earlier.playback, played) }
        onNodeWithText("收藏夹").performClick()
        onNodeWithContentDescription("取消置顶海边旅行").performScrollTo().performClick()
        runOnIdle { assertEquals(5L to false, pinned) }
        onNodeWithContentDescription("搜索资料库").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索我的资料库"))).performTextInput("灯塔")
        onNodeWithText("视频 · 1").performScrollTo().assertIsDisplayed()
        onNodeWithText("海边灯塔").performScrollTo().performClick()
        runOnIdle { assertEquals(cache, local) }
        onNodeWithText("取消").performClick()
        onNodeWithContentDescription("置顶摄影").assertExists()
    }

    @Test
    fun groupsProgressNotesAndCacheOnlyForMatchingParts() {
        val cached = cache.copy(bvid = mark.video.bvid, cid = mark.video.cid)
        val quick = mark.copy(video = mark.video.copy(cid = 2), positionMs = 89_000)
        val unknown = mark.copy(video = mark.video.copy(cid = 3), durationMs = 0)
        val long = mark.copy(video = mark.video.copy(cid = 4), durationMs = 681_001)
        val boundary = mark.copy(video = mark.video.copy(cid = 5), durationMs = 681_000)
        val data = shelf.copy(recent = listOf(mark, quick, unknown, long, boundary), offline = listOf(cache, cached))
        val row = data.videos.first()
        assertEquals(mark, row.resume)
        assertEquals(listOf(earlier, later), row.notes)
        assertEquals(cached, row.cache)
        assertNull(data.videos[1].cache)
        assertEquals(6, data.videos.size)
        assertEquals(listOf(quick, mark, boundary), data.results(null, "", VideoFilter.Short).videos.map { it.resume })
        assertEquals(listOf(cached, cache), data.results(null, "", VideoFilter.Saved).videos.map { it.cache })
        assertEquals(5, data.creators.single().videos)
        assertEquals(3, data.creators.single().notes)
    }

    @Test
    fun scrollsBothPanesIndependentlyAndRestoresTabAfterSearch() = runComposeUiTest {
        val marks = (1L..120L).map { n ->
            val video = mark.video.copy(title = "视频第${n}集", author = "创作者$n", ownerMid = n, cid = n)
            TimeNote(mark.copy(video = video), "片段$n")
        }
        val data = shelf.copy(recent = emptyList(), notes = marks, offline = emptyList())
        setContent {
            MaterialTheme {
                Box(Modifier.size(960.dp, 620.dp)) {
                    MinePage(profile, data, {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, {})
                }
            }
        }
        val videos = onNodeWithTag("mine-list")
        val context = onNodeWithTag("mine-context")
        val bounds = onNodeWithTag("mine-shelf").getUnclippedBoundsInRoot()
        val fixed = onNodeWithText("资料加载失败，点此重试").getUnclippedBoundsInRoot()
        val firstCreator = onNode(hasText("创作者1") and hasAnyAncestor(hasTestTag("mine-context")))
        val firstBounds = firstCreator.getUnclippedBoundsInRoot()
        onNodeWithText("常用入口").assertDoesNotExist()
        videos.performMouseInput { moveTo(center); scroll(3f) }
        waitForIdle()
        onNodeWithContentDescription("回到资料库顶部").assertIsDisplayed()
        assertEquals(firstBounds, firstCreator.getUnclippedBoundsInRoot())
        videos.performScrollToIndex(119)
        onNodeWithText("视频第120集").assertIsDisplayed()
        assertEquals(firstBounds, firstCreator.getUnclippedBoundsInRoot())
        context.performMouseInput { moveTo(center); scroll(3f) }
        waitForIdle()
        onNodeWithText("视频第120集").assertIsDisplayed()
        context.performScrollToNode(hasText("创作者120"))
        onNodeWithText("视频第120集").assertIsDisplayed()
        assertEquals(bounds, onNodeWithTag("mine-shelf").getUnclippedBoundsInRoot())
        assertEquals(fixed, onNodeWithText("资料加载失败，点此重试").getUnclippedBoundsInRoot())
        onNodeWithText("笔记 120").performClick()
        onNodeWithText("视频 120").performClick()
        onNodeWithText("视频第120集").assertIsDisplayed()
        onNodeWithContentDescription("搜索资料库").performClick()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索我的资料库"))).performTextInput("片段37")
        onNode(hasText("片段37") and hasAnyAncestor(hasTestTag("mine-list"))).assertIsDisplayed()
        onNodeWithText("取消").performClick()
        onNodeWithText("视频第120集").assertIsDisplayed()
        onNodeWithContentDescription("回到资料库顶部").performClick()
        onNodeWithText("视频第1集").assertIsDisplayed()
        onNode(hasText("创作者120") and hasAnyAncestor(hasTestTag("mine-context"))).performClick()
        onNodeWithText("视频第120集").assertIsDisplayed()
        onNodeWithText("视频第1集").assertDoesNotExist()
        onNodeWithContentDescription("取消 UP 主筛选").performClick()
        onNodeWithText("视频第1集").assertIsDisplayed()
    }

    @Test
    fun expandsTimestampsAndPlaysSavedCopyWithoutOpeningNetworkVideo() = runComposeUiTest {
        val saved = cache.copy(bvid = mark.video.bvid, cid = mark.video.cid)
        val data = shelf.copy(notes = listOf(later, earlier), offline = listOf(saved))
        var online: ResumePlayback? = null
        var offline: CacheEntry? = null
        setContent {
            MaterialTheme {
                Box(Modifier.size(970.dp, 560.dp)) {
                    MinePage(profile, data, {}, {}, {}, {}, { online = it }, { offline = it }, {}, {}, { _, _ -> }, {})
                }
            }
        }
        onNodeWithText("2 条笔记").performClick()
        onNodeWithText("0:04").performClick()
        runOnIdle { assertEquals(earlier.playback, online) }
        onNodeWithText("已缓存").performClick()
        onNode(hasText("海边日记") and hasAnyAncestor(hasTestTag("mine-list"))).performClick()
        runOnIdle {
            assertEquals(saved, offline)
            assertEquals(earlier.playback, online)
        }
    }
}
