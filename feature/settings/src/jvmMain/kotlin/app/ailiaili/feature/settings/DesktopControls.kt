package app.ailiaili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageMenu
import app.ailiaili.core.designsystem.AliStageMenuOption
import app.ailiaili.core.designsystem.BiliInput
import app.ailiaili.core.designsystem.DefaultThemeSeed
import app.ailiaili.core.designsystem.LocalWindowSize
import app.ailiaili.core.designsystem.SettingsPicker
import app.ailiaili.core.designsystem.StageAction
import app.ailiaili.core.model.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalComposeUiApi::class)
suspend fun prepareDesktopControls() {
    if (!System.getProperty("os.name").startsWith("Mac")) return
    withFrameNanos { }
    delay(750)
    withContext(Dispatchers.Default) {
        try {
            val prefs = AppSettings()
            val scene = ImageComposeScene(width = 860, height = 620)
            try {
                scene.setContent {
                    CompositionLocalProvider(LocalWindowSize provides DpSize(860.dp, 620.dp)) {
                        SettingsSearchLayout(prefs, false, true, false, false, {}) {
                            SettingsWorkspace(SettingsSection.Look, true, null, {}, {}) { _, requester ->
                                val pane = SettingsPane(prefs, {}, true, null, requester)
                                pane.AppearanceSettings()
                                pane.PlaybackSettings(windows = false)
                            }
                        }
                        Box {
                            AliStageMenu(true, {}) { AliStageMenuOption("自动", true) {} }
                        }
                        SettingsPicker("画质", listOf("自动", "高清"), 0, "自动", initiallyExpanded = true) {}
                        AliStageDialog({}, heading = "设置", text = { BiliInput("", {}) }, primary = StageAction("关闭") {})
                        AccentEditor(DefaultThemeSeed, {}, {})
                    }
                }
                scene.render(0L).close()
                scene.render(16_000_000L).close()
            } finally {
                scene.close()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            System.err.println("Desktop control warmup skipped (${e.javaClass.simpleName})")
        }
    }
}
