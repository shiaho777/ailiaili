package app.ailiaili.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(ExperimentalTestApi::class)
class PlayerTransportTest {
    @Test
    fun firstSeekUsesTheLoadedMediaAndFollowsQueueChanges() = runComposeUiTest {
        var progress by mutableStateOf(TransportProgress())
        var media by mutableStateOf("")
        val seeks = mutableListOf<Long>()
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                PlayerTransport(
                    progress, live = false, playing = false, ended = false,
                    onScrubbing = {}, onSeek = { seeks += it }, returnOrigin = null, onReturn = {}, onTogglePlay = {},
                    volumeControl = {}, fullscreen = false, compact = true,
                    mediaKey = media, speed = 1f, notes = emptyList(), onJump = {}, theater = false,
                    onTheater = null, actions = {}, onToggleFullscreen = {},
                )
            }
        }
        for (length in listOf(60000L, 120000L)) {
            runOnIdle {
                media = length.toString()
                progress = TransportProgress()
            }
            runOnIdle { progress.duration = length }
            onNodeWithContentDescription("播放进度").performTouchInput { click(center) }
        }
        runOnIdle { assertEquals(listOf(30000L, 60000L), seeks) }
    }

    @Test
    fun changingProgressLeavesActionAndVolumeContentAlone() = runComposeUiTest {
        val progress = TransportProgress().apply { duration = 60000L }
        var actions = 0
        var volume = 0
        setContent {
            BiliTheme(ThemeMode.Dark, accentHex = "#ECECE6") {
                PlayerTransport(
                    progress, live = false, playing = true, ended = false,
                    onScrubbing = {}, onSeek = {}, returnOrigin = null, onReturn = {}, onTogglePlay = {},
                    volumeControl = { SideEffect { volume++ } }, fullscreen = false, compact = false,
                    mediaKey = "one", speed = 1f, notes = emptyList(), onJump = {}, theater = false,
                    onTheater = null, actions = { SideEffect { actions++ } }, onToggleFullscreen = {},
                )
            }
        }
        onNodeWithText("0:00 / 1:00").assertExists()
        val initial = runOnIdle { actions to volume }
        repeat(50) { tick ->
            runOnIdle {
                progress.position = (tick + 1) * 200L
                progress.buffered = progress.position + 10000
            }
        }
        onNodeWithText("0:10 / 1:00").assertExists()
        runOnIdle {
            assertEquals(1 to 1, initial)
            assertEquals(initial, actions to volume)
            progress.drag = .5f
            progress.dragging = true
        }
        onNodeWithText("0:30 / 1:00").assertExists()
    }

    @Test
    fun previewCacheHonorsBothBoundsAndRefreshesRecentlyUsedImages() {
        val cache = ShotCache(limitBytes = 1200, maxSheets = 2)
        val small = ImageBitmap(10, 10)
        cache["one"] = small
        cache["two"] = small
        assertSame(small, cache["one"])
        cache["three"] = small
        assertNull(cache["two"])
        assertSame(small, cache["one"])
        val large = ImageBitmap(15, 15)
        cache["four"] = large
        assertNull(cache["one"])
        assertNull(cache["three"])
        assertSame(large, cache["four"])
        cache["five"] = ImageBitmap(20, 20)
        assertNull(cache["five"])
        assertSame(large, cache["four"])
        repeat(10000) { cache[it.toString()] = small }
        assertNull(cache["9997"])
        assertSame(small, cache["9998"])
        assertSame(small, cache["9999"])
    }
}
