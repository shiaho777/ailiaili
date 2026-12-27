package app.ailiaili.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.model.*
import com.google.zxing.qrcode.decoder.Decoder
import java.lang.reflect.Proxy
import kotlin.test.*
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalTestApi::class)
class VideoActionDialogTest {
    private val id = "BV1xx411c7mD"
    private val parts = listOf(VideoPage(11, 1, "春", 220), VideoPage(22, 2, "夏", 130),
        VideoPage(33, 3, "秋", 160), VideoPage(44, 4, "冬", 210))

    @Test
    fun qrEncodesExactPartTimeAndKeepsAQuietZone() {
        val url = shareAddress(id, 3, 83500)
        val code = shareQr(url)
        val inner = code.enclosingRectangle
        assertEquals(4, inner[0])
        val modules = Array(inner[3]) { y -> BooleanArray(inner[2]) { x -> code[x + inner[0], y + inner[1]] } }
        assertEquals(url, Decoder().decode(modules).text)
        assertEquals(UrlHit.Video(id, 3, 83000), UrlParser.parse(url))
    }

    @Test
    fun shareValidatesDurationAndCopiesCustomTime() = runComposeUiTest {
        var copied = ""
        setContent {
            MaterialTheme {
                VideoShareButton(Modifier, true, rememberVideoShareAction(id, id, page = 2, title = "旅行", duration = 90000, position = { 50000 },
                    onCopy = { url, _ -> copied = url }, share = {}))
            }
        }
        onNodeWithText("分享").performClick()
        onNodeWithText("复制此刻 · 0:50").assertExists()
        onNodeWithText("指定起播时间").performClick()
        onNodeWithText("复制此刻 · 0:50").assertDoesNotExist()
        onNode(hasSetTextAction()).performTextReplacement("1:30")
        onNodeWithText("复制时间链接").assertIsNotEnabled()
        onNodeWithContentDescription("视频链接二维码").assertDoesNotExist()
        onNode(hasSetTextAction()).performTextReplacement("1:23")
        onNodeWithContentDescription("视频链接二维码").assertExists()
        onNodeWithText("复制时间链接").performClick()
        assertEquals(shareAddress(id, 2, 83000), copied)
    }

    @Test
    fun coinDialogChecksContributionBeforeConfirmingAndSupportsRetry() = runComposeUiTest {
        var attempts = 0
        var submitted: SupportPlan? = null
        setContent {
            MaterialTheme {
                VideoSupportDialog(1, "旅行", false, false, null, {}, {}, {}, { submitted = it }) { _, _ ->
                    if (++attempts == 1) error("读取失败")
                    SupportStatus(2.5, 1, false, emptyList())
                }
            }
        }
        onNodeWithText("重新核对").performClick()
        onNodeWithText("2 枚").assertIsNotEnabled()
        onNodeWithText("投后剩余 1.5 枚").assertIsDisplayed()
        onNodeWithText("同时点赞").performClick()
        assertNull(submitted)
        onNodeWithText("投 1 枚并点赞").performClick()
        assertEquals(SupportPlan(1, true, null), submitted)
    }

    @Test
    fun unavailableLikeStatusStillAllowsCoinOnly() = runComposeUiTest {
        var submitted: SupportPlan? = null
        setContent {
            MaterialTheme {
                VideoSupportDialog(1, "旅行", false, false, null, {}, {}, {}, { submitted = it }) { _, _ ->
                    SupportStatus(2.0, 0, null, emptyList())
                }
            }
        }
        onNodeWithText("同时点赞").assertDoesNotExist()
        onNodeWithText("投 1 枚").performClick()
        assertEquals(SupportPlan(1, false, null), submitted)
    }

    @Test
    fun favoriteChangesSurviveCreationAndFailedSave() = runComposeUiTest {
        val unknown = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        var submitted: FolderChanges? = null
        var attempts = 0
        val fake = object : BiliRepository by unknown {
            override val session = MutableStateFlow(Session())
            override suspend fun videoFavFolders(aid: Long) = Result.success(listOf(FavFolder(1, "默认收藏夹", 2, true)))
            override suspend fun createFavFolder(title: String, privateFolder: Boolean): Result<FavFolder?> {
                assertTrue(privateFolder)
                return Result.success(FavFolder(3, title, 0, privateFolder = true))
            }
            override suspend fun dealFavorite(aid: Long, add: Collection<Long>, remove: Collection<Long>): Result<Unit> {
                assertEquals(listOf(3L), add.toList())
                assertEquals(listOf(1L), remove.toList())
                return if (++attempts == 1) Result.failure(Exception("重试保存")) else Result.success(Unit)
            }
        }
        setContent {
            MaterialTheme { VideoFavoriteDialog(1, "旅行", emptyList(), {}, { submitted = it }, fake) }
        }
        onNodeWithText("默认收藏夹").performClick()
        onNodeWithText("新建收藏夹").performClick()
        onNode(hasSetTextAction()).performTextReplacement("默认收藏夹")
        onNodeWithText("创建并选中").assertIsNotEnabled()
        onNode(hasSetTextAction()).performTextReplacement("私人")
        onNodeWithText("私密收藏夹").performClick()
        onNodeWithText("创建并选中").performClick()
        onNodeWithText("私人").assertIsOn()
        onNodeWithText("保存").performClick()
        onNodeWithText("重试保存").assertIsDisplayed()
        onNodeWithText("私人").assertIsOn()
        onNodeWithText("保存").performClick()
        runOnIdle { assertEquals(FolderChanges(setOf(1), setOf(3)), submitted) }
    }

    @Test
    fun partFilterKeepsHiddenSelectionsAndExcludesCacheAndQueue() = runComposeUiTest {
        var selected by mutableStateOf(setOf(11L))
        setContent {
            var query by remember { mutableStateOf("") }
            var onlySelected by remember { mutableStateOf(false) }
            MaterialTheme {
                Box(Modifier.size(344.dp, 475.dp)) {
                    DownloadPartPicker(parts, 11L, mapOf(22L to DownloadPhase.Paused), mapOf(11L to 80), selected,
                        true, query, { query = it }, onlySelected, { onlySelected = it }, rememberLazyListState()) { selected = it }
                }
            }
        }
        onNodeWithText("P2  夏").assertIsNotEnabled()
        onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("搜索分 P"))).performTextInput("秋")
        onNodeWithText("选中未缓存 · 1").performClick()
        assertEquals(setOf(11L, 33L), selected)
        onNodeWithText("取消这 1 项").performClick()
        assertEquals(setOf(11L), selected)
    }

    @Test
    fun jobsPreserveExtrasAndOnlyTheCurrentPartHasTheEpisodeId() {
        val video = VideoDetail(id, 1, 11, "旅行", "", "作者", 1, "", "", 0, 0, 0, 0, 0, 0, 60, parts)
        val jobs = buildRequests(video, parts, setOf(11, 33), 33, 88, 80, "local", true, false)
        assertEquals(listOf(11L, 33L), jobs.map { it.cid })
        assertEquals(listOf(0L, 88L), jobs.map { it.epId })
        assertTrue(jobs.all { it.includeDanmaku && !it.includeSubtitles && it.qn == 80 && it.destination == "local" })
    }
}
