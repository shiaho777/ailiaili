package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.ViewChapter
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class VideoOverviewTest {
    private val repo = "https://github.com/YuHao2006/pvz_perf"
    private val toy = "https://www.bilibili.com/toy/pvz_perf/index.html"
    private val desc = "仓库链接$repo\ntoy链接：$toy\n0:21 玩法介绍"

    @Test
    fun resourcesKeepLabelsPathsAndUnstructuredProse() {
        val prose = "其他说明 $toy 提取码 1234\n两个地址 $toy $repo"
        val parts = descriptionParts("$desc\n$prose")
        assertEquals("0:21 玩法介绍\n$prose", parts.body)
        assertEquals(listOf(VideoResource("仓库链接", "github.com", repo),
            VideoResource("toy链接", "bilibili.com", toy)), parts.links)
        assertEquals(listOf("PVZ", "植物大战僵尸"), videoTags(listOf(" PVZ ", "pvz", "植物大战僵尸", "")))
    }

    @Test
    fun externalLinksCannotMasqueradeAsVideosAndTimedLinksKeepTheirTarget() {
        val id = "BV1xx411c7mD"
        assertEquals(id, linkedVideo("https://www.bilibili.com/video/$id"))
        assertNull(linkedVideo("https://www.bilibili.com/video/$id/?p=3&t=40"))
        assertNull(linkedVideo("https://www.bilibili.com.example.com/video/$id"))
        assertNull(linkedVideo("https://other.test/?q=$id"))
        assertNull(linkedVideo(toy))
    }

    @Test
    fun momentsMergeValidChaptersWithDescriptionTimes() {
        assertEquals(listOf(0L to "开始", 21000L to "操作", 25000L to ""),
            overviewMoments("0:21，0:25，2:00 https://a.test/0:26",
                listOf(ViewChapter(0, 20, "开始"), ViewChapter(21, 25, "操作"), ViewChapter(45, 47, "无效")), 45000))
    }

    @Test
    fun confirmedSupportOnlyAddsMissingActionsWithinBudget() {
        val folder = FavFolder(12, "默认收藏夹", 0, privateFolder = true)
        val data = SupportStatus(3.0, 1, false, listOf(FavFolder(1, "别的", 3), folder))
        assertEquals(SupportPlan(1, true, folder), data.plan(2, true))
        assertEquals(SupportPlan(1, false, null), data.plan(1, false))
        assertEquals(0, data.copy(balance = .9).limit)
        assertEquals(0, data.copy(given = 2).limit)
        assertTrue(data.copy(given = 2, liked = true, folders = listOf(folder.copy(favored = true))).plan(2, true).actions.isEmpty())
    }

    @Test
    fun descriptionCopiesOriginalConfirmsLinksAndSeeks() = runComposeUiTest {
        var copied = ""
        var opened = ""
        var time = -1L
        setContent {
            MaterialTheme {
                Column(Modifier.width(336.dp)) {
                    var expanded by remember { mutableStateOf(false) }
                    VideoDescription(desc, true, false, listOf("PVZ", "pvz"), emptyList(), 30000, expanded,
                        { expanded = it }, {}, { value, _ -> copied = value }, {}, { opened = it }, {}, { time = it })
                }
            }
        }
        onNodeWithText("0:21").performClick()
        assertEquals(21000L, time)
        onNodeWithContentDescription("复制链接 · 仓库链接").performClick()
        assertEquals(repo, copied)
        onNodeWithText("toy链接").performClick()
        assertEquals("", opened)
        onNodeWithText("取消").performClick()
        assertEquals("", opened)
        onNodeWithText("toy链接").performClick()
        onNodeWithText("继续打开").performClick()
        assertEquals(toy, opened)
        onNodeWithText("看原文").performClick()
        onNodeWithText(desc).assertIsDisplayed()
        onNodeWithContentDescription("复制完整简介").performClick()
        assertEquals(desc, copied)
        onNodeWithText("#pvz").assertDoesNotExist()
    }

    @Test
    fun momentShareFreezesTheCurrentPartWhenOpeningMenu() = runComposeUiTest {
        var time = 45678L
        var copied = ""
        setContent {
            MaterialTheme {
                VideoShareButton(Modifier, true, rememberVideoShareAction("BVfirst", "BVnext", 3, position = { time },
                    onCopy = { value, _ -> copied = value }, share = {}))
            }
        }
        onNodeWithText("分享").performClick()
        time = 81000L
        onNodeWithText("复制此刻 · 0:45").performClick()
        assertEquals("https://www.bilibili.com/video/BVnext/?p=3&t=45", copied)
    }

    @Test
    fun adaptiveActionsKeepEveryButtonAtPhoneAndDesktopWidths() = runComposeUiTest {
        var width by mutableStateOf(686.dp)
        val clicks = mutableListOf<String>()
        setContent {
            MaterialTheme {
                Box(Modifier.width(width)) {
                    OverviewBar(creator = { Text("作者") }, reactions = {
                        listOf("点赞", "投币", "收藏").forEach { name ->
                            VideoReaction(Icons.Filled.Star, name, 27888, false, false) { clicks += name }
                        }
                    }, tools = { labeled ->
                        listOf("稍后", "分享", "缓存").forEach { name ->
                            VideoTool(Icons.Filled.Share, name, name, labeled) { clicks += name }
                        }
                    })
                }
            }
        }
        for (size in listOf(686, 448, 300)) {
            runOnIdle { width = size.dp }
            listOf("点赞，27888", "投币，27888", "收藏，27888", "稍后", "分享", "缓存").forEach { name ->
                onNodeWithContentDescription(name).assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
            }
        }
        assertEquals(List(3) { listOf("点赞", "投币", "收藏", "稍后", "分享", "缓存") }.flatten(), clicks)
    }
}
