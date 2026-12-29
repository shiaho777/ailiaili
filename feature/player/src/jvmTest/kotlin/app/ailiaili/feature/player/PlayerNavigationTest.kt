package app.ailiaili.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import app.ailiaili.core.designsystem.AliStageSeekBar
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.data.PlaybackMark
import app.ailiaili.core.model.Episode
import app.ailiaili.core.model.VideoPage
import app.ailiaili.core.model.normalizeDesktopShortcuts
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class PlayerNavigationTest {
    @Test
    fun collectionUsesExactPartsAndOnlyFallsBackToUniqueVideos() {
        val episodes = listOf(Episode("A", 1, "one"), Episode("B", 2, "two"), Episode("A", 3, "three"))
        assertEquals(2, episodes.collectionIndex("A", 3))
        assertEquals(-1, episodes.collectionIndex("A", 9))
        assertEquals(1, episodes.collectionIndex("B", 9))
        assertEquals(-1, episodes.collectionIndex("C", 1))
        val finished = PlaybackMark(90_000, 3, 100_000)
        val marks = mapOf(1L to finished, 2L to finished.copy(updatedAt = 2))
        fun progress(items: List<Episode> = episodes, current: Int = 0) =
            CollectionProgress(items, current) { marks[it.cid] }
        assertEquals(CollectionSuggestion(2, "接着看第 3 集"), progress().suggestion)
        assertNull(progress(current = 2).suggestion)
        assertNull(progress(episodes.reversed()).suggestion)
        assertNull(CollectionProgress(episodes, 0) { null }.suggestion)
        val legacy = CollectionProgress(episodes, 0) { PlaybackMark(25_000, it.cid) }
        assertNull(legacy.suggestion)
        assertEquals("上次看到 0:25", legacy.label(2))
    }

    @Test
    fun collectionResumeDoesNotChangePlaybackUntilPressed() = runComposeUiTest {
        val episodes = listOf(Episode("A", 1, "one"), Episode("B", 2, "two"), Episode("B", 3, "three"))
        val progress = CollectionProgress(episodes, 0) {
            when (it.cid) {
                2L -> PlaybackMark(99_000, 1, 100_000)
                3L -> PlaybackMark(514_000, 2, 900_000)
                else -> null
            }
        }
        var selection: Episode? = null
        setContent {
            MaterialTheme {
                CollectionEpisodes("教程", episodes, 0, rememberLazyListState(), progress,
                    { selection = it }, Modifier.size(320.dp, 440.dp))
            }
        }
        onNodeWithText("正在播放").assertIsDisplayed()
        onNodeWithText("已看完").assertIsDisplayed()
        onNodeWithText("上次看到 8:34").assertIsDisplayed()
        assertNull(selection)
        onNodeWithText("继续第 3 集 · 8:34").assertIsDisplayed().performClick()
        assertEquals(episodes[2], selection)
    }

    @Test
    fun resolvesTimeFromFrozenOriginAndRejectsOutOfBoundsInput() {
        fun target(input: String) = jumpTarget(input, 90500, 5400000)
        assertEquals(0L, target("0"))
        assertEquals(83000L, target("1:23"))
        assertEquals(3723000L, target(" 1：02：03 "))
        assertEquals(120500L, target("+30"))
        assertEquals(500L, target("-1:30"))
        assertEquals(2700000L, target("50%"))
        for (input in listOf(" ", "+", "1:60", "0:00:60", "1::2", "0.2", "1:30:00", "-91", "100%", "1:2:3:4", "99999999999999999")) {
            assertNull(target(input), input)
        }
        assertNull(jumpTarget("0", 0, 0))
        assertEquals(40500L, remainingTime(19000L, 100000L, 2f))
    }

    @Test
    fun oldCustomShortcutsWinOverNewDefaults() {
        val keys = normalizeDesktopShortcuts(mapOf(DesktopShortcut.Fullscreen to "T", DesktopShortcut.Mute to "J"))
        assertEquals("T", keys[DesktopShortcut.Fullscreen])
        assertEquals("J", keys[DesktopShortcut.Mute])
        assertEquals("", keys[DesktopShortcut.Theater])
        assertEquals("", keys[DesktopShortcut.JumpToTime])
    }

    @Test
    fun jumpDialogShowsDestinationAndOnlySubmitsValidInput() = runComposeUiTest {
        var position: Long? = null
        setContent {
            MaterialTheme {
                PlayerJumpDialog(JumpOrigin(10000, 90000, "video"), emptyList(), 2f, { position = it }, {}, {})
            }
        }
        val input = onNode(hasSetTextAction())
        input.performTextInput("1:60")
        onNodeWithText("跳转").assertIsNotEnabled()
        input.performKeyInput { pressKey(Key.Enter) }
        assertNull(position)
        input.performTextReplacement("+30")
        onNodeWithText("跳到 0:40", substring = true).assertIsDisplayed()
        input.performKeyInput { pressKey(Key.Enter) }
        assertEquals(40000L, position)
    }

    @Test
    fun longPartListSearchLocatesOriginalItemAndRestoresCurrent() = runComposeUiTest {
        val pages = (1..100).map { VideoPage(1000L + it, it, "第 $it 章", 300) }
        var selection: VideoPage? = null
        setContent {
            MaterialTheme {
                Box(Modifier.size(330.dp, 420.dp)) {
                    PlayerParts(pages, 69, rememberLazyListState(), { 60000L }, { selection = it }, {},
                        currentDurationMs = 299500L)
                }
            }
        }
        onNodeWithText("第 70 章").assertIsDisplayed()
        onNodeWithText("正在播放 · 4:59").assertIsDisplayed()
        val input = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找分集")))
        input.performTextInput("p82")
        onNodeWithText("第 82 章").assertIsDisplayed().performClick()
        assertEquals(pages[81], selection)
        input.performTextReplacement("不存在")
        onNodeWithText("没有匹配的分集").assertIsDisplayed()
        onNodeWithText("定位当前  P70").performClick()
        onNodeWithText("第 70 章").assertIsDisplayed()
    }

    @Test
    fun bufferedTimelineCommitsTouchAndAccessibilitySeeksOnce() = runComposeUiTest {
        var position by mutableFloatStateOf(.2f)
        var ready by mutableStateOf(false)
        val seeks = mutableListOf<Float>()
        setContent {
            MaterialTheme {
                val loaded = ready
                AliStageSeekBar(
                    value = position,
                    enabled = loaded,
                    onValueChange = { position = it },
                    onValueChangeFinished = { if (loaded) seeks += position },
                    buffered = .75f,
                    modifier = Modifier.size(360.dp, 28.dp).testTag("timeline"),
                )
            }
        }
        runOnIdle { ready = true }
        val slider = onNodeWithTag("timeline")
        slider.performTouchInput { click(center) }
        runOnIdle { assertEquals(.5f, seeks.single(), .02f) }
        slider.performTouchInput { swipe(center, Offset(width * .8f, center.y), 260) }
        runOnIdle {
            assertEquals(2, seeks.size)
            assertEquals(.818f, seeks.last(), .01f)
        }
        slider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(.25f) }
        runOnIdle {
            assertEquals(3, seeks.size)
            assertEquals(.25f, seeks.last(), .01f)
        }
    }

    @Test
    fun timelinePreviewsOnEntryWithoutAnExtraMoveOrSeek() = runComposeUiTest {
        var hover = -1f
        setContent {
            Box(Modifier.size(400.dp, 120.dp).testTag("stage")) {
                Box(Modifier.size(400.dp, 28.dp).timelineMouse("clip", true, { hover = it },
                    { error("unexpected drag") }, { error("unexpected seek") }))
            }
        }
        val stage = onNodeWithTag("stage")
        repeat(2) {
            stage.performMouseInput { moveTo(Offset(center.x, 14f)) }
            runOnIdle { assertEquals(.5f, hover, .01f) }
            stage.performMouseInput { moveTo(center) }
            runOnIdle { assertEquals(-1f, hover) }
        }
    }

    @Test
    fun mouseScrubCommitsReleasePositionOnceEvenOutsideTrack() = runComposeUiTest {
        val seeks = mutableListOf<Float>()
        var drag = 0f
        setContent {
            MaterialTheme {
                AliStageSeekBar(
                    value = 0.2f, onValueChange = { drag = it }, onValueChangeFinished = { seeks += drag },
                    modifier = Modifier.size(420.dp, 28.dp).testTag("seek")
                        .timelineMouse("media", true, {}, { drag = it }, { seeks += drag }),
                )
            }
        }
        val bar = onNodeWithTag("seek")
        bar.performMouseInput {
            moveTo(Offset(width * .2f, center.y))
            press()
            moveTo(Offset(width * .8f, center.y))
        }
        runOnIdle { assertTrue(seeks.isEmpty()) }
        bar.performMouseInput { release() }
        runOnIdle { assertTrue(seeks.single() in 0.79f..0.83f) }
        bar.performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(width + 90f, -5f))
            release()
        }
        runOnIdle {
            assertEquals(2, seeks.size)
            assertEquals(1f, seeks.last())
        }
    }
}
