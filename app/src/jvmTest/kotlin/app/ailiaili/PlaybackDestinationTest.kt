package app.ailiaili

import androidx.lifecycle.SavedStateHandle
import app.ailiaili.core.model.VideoItem
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackDestinationTest {
    @Test
    fun videoMetadataSurvivesOpeningAndRestoringAPlayer() {
        val item = VideoItem(
            bvid = "BV1", cid = 1, aid = 2, title = "title", author = "author", cover = "cover",
            ownerMid = 3, durationSec = 4, viewCount = 5, likeCount = 6, danmakuCount = 7,
            coinCount = 8, favoriteCount = 9, ownerFace = "face", pubdate = 10,
        )
        val saved = SavedStateHandle()
        ShellViewModel(saved).push(item.playDestination(2000, 11))
        val route = ShellViewModel(saved).current as Dest.Play
        assertEquals(item, route.videoItem())
        assertEquals(2000L, route.startAtMs)
        assertEquals(11L, route.epId)
    }
}
