package app.ailiaili.feature.player

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.VideoDetail
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class VideoStatsTest {
    private val sample = VideoDetail(
        "BV1btH36uEru", 42, 222, "演示", "", "作者", 100, "", "简介",
        1725566, 36792, 1255, 9120, 54783, 4896, 1014, replyCount = 6902,
    )

    @Test
    fun ratesHandleSmallCountsAndUnavailableViews() {
        assertEquals("21.32", perThousand(36792, 1725566))
        assertEquals("—", perThousand(8, 0))
        assertEquals("—", perThousand(null, 100))
        assertEquals("0.00", perThousand(0, 123))
        assertEquals("<0.01", perThousand(1, Long.MAX_VALUE))
        assertEquals("1,500.00", perThousand(3, 2))
    }

    @Test
    fun refreshChangesOnlyCountsForTheSameVideo() {
        val updated = sample.copy(title = "新标题", cid = 111, desc = "另一分 P", coined = true,
            viewCount = 12, danmakuCount = 13, replyCount = 14, likeCount = 15, coinCount = 16,
            favoriteCount = 17, shareCount = 18)
        assertEquals(updated.copy(title = sample.title, cid = sample.cid, desc = sample.desc, coined = false),
            sample.withVideoStats(updated))
        assertSame(sample, sample.withVideoStats(updated.copy(bvid = "BVother")))
        assertSame(sample, sample.withVideoStats(updated.copy(hasFullStats = false)))
    }

    @Test
    fun flatDialogKeepsDataWhenRefreshFailsAndCopiesFreshCountsWithoutClosing() = runComposeUiTest {
        var current by mutableStateOf(sample)
        var mode by mutableStateOf(ThemeMode.Dark)
        var copied = ""
        var attempts = 0
        var visible by mutableStateOf(true)
        setContent {
            BiliTheme(mode, accentHex = "#ECECE6") {
                if (visible) VideoStatsDialog(current.title, current, { text, _ -> copied = text }, { visible = false },
                    { current = current.withVideoStats(it) }) {
                    if (++attempts == 1) Result.failure(IllegalStateException("断网"))
                    else Result.success(sample.copy(viewCount = 2000000, likeCount = 40000))
                }
            }
        }
        fun checkFill() {
            val dialog = onNode(isDialog())
            val image = dialog.captureToImage().toPixelMap()
            val origin = dialog.fetchSemanticsNode().boundsInRoot.topLeft
            val title = onNodeWithText("视频数据").fetchSemanticsNode().boundsInRoot
            val button = onNodeWithText("复制数据").fetchSemanticsNode().boundsInRoot
            val x = (title.left - origin.x).toInt() - 6
            assertEquals(image[x, (title.center.y - origin.y).toInt()], image[x, (button.center.y - origin.y).toInt()])
        }
        checkFill()
        runOnIdle { mode = ThemeMode.Light }
        checkFill()
        onNodeWithText("1,725,566").assertIsDisplayed().performClick()
        assertEquals("1725566", copied)
        onNodeWithText("36,792").performClick()
        assertEquals("36792", copied)
        onNodeWithContentDescription("复制 BV 号").performClick()
        assertEquals(sample.bvid, copied)
        onNodeWithContentDescription("刷新视频数据").performClick()
        onNodeWithText("更新失败", substring = true).assertIsDisplayed()
        onNodeWithText("1,725,566").assertIsDisplayed()
        onNodeWithContentDescription("刷新视频数据").performClick()
        onNodeWithText("2,000,000").assertIsDisplayed()
        onNodeWithText("20.00").assertIsDisplayed()
        onNodeWithText("复制数据").performClick()
        assertContains(copied, sample.bvid)
        assertContains(copied, "播放\t2000000")
        assertContains(copied, "点赞\t40000\t20.00")
        assertContains(copied, "弹幕\t1255")
        onNodeWithContentDescription("关闭视频数据").performClick()
        onNodeWithText("视频数据").assertDoesNotExist()
    }
}
