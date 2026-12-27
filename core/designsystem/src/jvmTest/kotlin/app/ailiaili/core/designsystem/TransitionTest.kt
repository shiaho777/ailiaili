package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion

@OptIn(ExperimentalTestApi::class)
class TransitionTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun loadedCoverStopsRequestingFramesWithoutRemountingTheImage() {
        var loading by mutableStateOf(true)
        var mounts = 0
        val scene = ImageComposeScene(width = 160, height = 90)
        try {
            scene.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    BiliCoverSkeleton(loading, Modifier.fillMaxSize()) {
                        DisposableEffect(Unit) {
                            mounts++
                            onDispose { }
                        }
                    }
                }
            }
            fun frames(start: Int) {
                repeat(30) { scene.render((start + it) * 16_000_000L).close() }
            }
            frames(0)
            assertTrue(scene.hasInvalidations())
            loading = false
            frames(30)
            assertFalse(scene.hasInvalidations())
            loading = true
            frames(60)
            assertTrue(scene.hasInvalidations())
            assertEquals(1, mounts)
        } finally {
            scene.close()
        }
    }

    @Test
    fun routeCanReverseWithoutRecomposingThePageEveryFrame() = runComposeUiTest {
        var pages by mutableStateOf(listOf("home"))
        var updates = 0
        var instances = 0
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                StageNavigation(pages, {}, { it }, { StageMotion.Detail }, true) { name ->
                    if (name == "detail") {
                        SideEffect { updates++ }
                        DisposableEffect(Unit) {
                            instances++
                            onDispose { instances-- }
                        }
                    }
                    Box(Modifier.fillMaxSize()) { Text(name) }
                }
            }
        }
        runOnIdle { pages += "detail" }
        onNodeWithText("detail").assertIsDisplayed()
        runOnIdle { assertTrue(updates in 1..6, "updates=$updates") }
        mainClock.autoAdvance = false
        runOnUiThread { pages = listOf("home") }
        mainClock.advanceTimeBy(64)
        runOnUiThread { pages += "detail" }
        mainClock.autoAdvance = true
        onNodeWithText("detail").assertIsDisplayed()
        runOnIdle { assertEquals(1, instances); pages = listOf("home") }
        onNodeWithText("home").assertIsDisplayed()
        runOnIdle { assertEquals(0, instances) }
    }

    @Test
    fun menuReopensMidExitWithoutDuplicatingItsActions() = runComposeUiTest {
        var open by mutableStateOf(true)
        var mounted = 0
        var selections = 0
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                Box(Modifier.fillMaxSize()) {
                    AliStageMenu(open, { open = false }) {
                        DisposableEffect(Unit) {
                            mounted++
                            onDispose { mounted-- }
                        }
                        BiliMenuItem("排序", { selections++; open = false })
                    }
                }
            }
        }
        onNodeWithText("排序").assertIsDisplayed()
        mainClock.autoAdvance = false
        runOnUiThread { open = false }
        mainClock.advanceTimeBy(48)
        runOnUiThread { assertEquals(1, mounted); open = true }
        mainClock.autoAdvance = true
        onNodeWithText("排序").performClick()
        runOnIdle {
            assertEquals(1, selections)
            assertEquals(0, mounted)
        }
    }

    @Test
    fun dialogAndSheetKeepTheirPayloadUntilMochiFinishesClosing() = runComposeUiTest {
        var payload by mutableStateOf<String?>("确认")
        var large by mutableStateOf(false)
        var reduced by mutableStateOf(false)
        var mounted = 0
        setContent {
            BiliTheme(ThemeMode.Light, fontPath = SystemUiFontPath) {
                CompositionLocalProvider(LocalMochiReduceMotion provides reduced) {
                    StageOverlay(payload) { label ->
                        AliStageDialog(
                            onDismissRequest = { payload = null },
                            spacious = large,
                            text = {
                                DisposableEffect(Unit) {
                                    mounted++
                                    onDispose { mounted-- }
                                }
                                Text(label)
                            },
                        )
                    }
                }
            }
        }
        for (sheet in listOf(false, true)) {
            runOnIdle { large = sheet; payload = "确认" }
            onNodeWithText("确认").assertIsDisplayed()
            mainClock.autoAdvance = false
            runOnUiThread { payload = null }
            mainClock.advanceTimeBy(48)
            runOnUiThread { assertEquals(1, mounted); payload = "再次打开" }
            mainClock.autoAdvance = true
            onNodeWithText("再次打开").assertIsDisplayed()
            runOnIdle { assertEquals(1, mounted); payload = null }
            onNodeWithText("再次打开").assertDoesNotExist()
            runOnIdle { assertEquals(0, mounted) }
        }
        runOnIdle { reduced = true; large = false; payload = "减少动画" }
        onNodeWithText("减少动画").assertIsDisplayed()
        runOnIdle { payload = null }
        onNodeWithText("减少动画").assertDoesNotExist()
    }
}
