package app.ailiaili.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppIconTest {
    @Test
    fun savedAndPreviewIconsUseTheSameArtworkAndKeepTransparentCorners() = runComposeUiTest {
        var hex by mutableStateOf("")
        var mode by mutableStateOf(ThemeMode.Light)
        lateinit var preview: (Color?) -> Unit
        lateinit var current: Painter
        lateinit var saved: Painter
        setContent {
            BiliTheme(mode, hex, fontPath = SystemUiFontPath) {
                preview = LocalAccentPreview.current
                current = appIconPainter()
                saved = appIconPainter(LocalSavedPalette.current)
            }
        }
        fun checkIcon(painter: Painter, palette: AccentPalette) {
            val pixels = painter.renderAppIcon(128).toPixelMap()
            assertEquals(0f, pixels[0, 0].alpha)
            assertEquals(palette.pale, pixels[64, 8])
            assertTrue((32..95).any { y -> (10..117).any { x -> pixels[x, y] == palette.deep } })
        }
        runOnIdle {
            checkIcon(current, AccentPalette.fromHex("2B6A5A"))
            checkIcon(saved, AccentPalette.fromHex("2B6A5A"))
            hex = "E3ECFF"
        }
        runOnIdle {
            checkIcon(current, AccentPalette.PaleBlue)
            hex = "ECEDE7"
        }
        runOnIdle {
            val ivory = AccentPalette.Ivory
            assertEquals(Color(0xFFECEDE7), ivory.colorScheme(false, BackgroundTint.Rich).background)
            checkIcon(current, ivory)
            preview(Color(0xFF35A6BB))
        }
        runOnIdle {
            checkIcon(current, AccentPalette.fromHex("35A6BB"))
            checkIcon(saved, AccentPalette.Ivory)
            preview(null)
            mode = ThemeMode.Dark
        }
        runOnIdle { checkIcon(current, AccentPalette.Ivory) }
    }
}
