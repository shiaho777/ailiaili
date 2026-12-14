package app.ailiaili.feature.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class VideoShareActionTest {
    @Test
    fun sharesTheNewQueueSelectionWhileTheRouteStillPointsToTheFirstVideo() = runComposeUiTest {
        val detailBvid = mutableStateOf<String?>(null)
        val urls = mutableListOf<String>()
        setContent {
            MaterialTheme { VideoShareButton(Modifier, true, rememberVideoShareAction("BVfirst", detailBvid.value, onCopy = { url, _ -> urls.add(url) }, share = {})) }
        }
        onNodeWithText("分享").performClick()
        onNodeWithText("复制视频链接").performClick()
        runOnIdle { detailBvid.value = "BVnext" }
        onNodeWithText("分享").performClick()
        onNodeWithText("复制视频链接").performClick()
        runOnIdle {
            assertEquals(listOf("https://www.bilibili.com/video/BVfirst", "https://www.bilibili.com/video/BVnext"), urls)
        }
    }
}
