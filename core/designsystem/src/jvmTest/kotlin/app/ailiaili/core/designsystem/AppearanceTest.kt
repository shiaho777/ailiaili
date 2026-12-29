package app.ailiaili.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.AppearanceOptions
import app.ailiaili.core.model.LayoutMode
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.NavigationStyle
import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.ThemePalette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalTestApi::class)
class AppearanceTest {
    @Test
    fun snowPaletteUsesTheSameColorsForMochiMaterialAndPreview() = runComposeUiTest {
        val black = Color(0xFF1F2226)
        val grey = Color(0xFF919AA4)
        val white = Color(0xFFE6E8E5)
        setContent {
            for (mode in listOf(ThemeMode.Light, ThemeMode.Dark)) {
                val dark = mode == ThemeMode.Dark
                BiliTheme(mode, fontPath = SystemUiFontPath) {
                    val colors = MaterialTheme.colorScheme
                    val preview = appearanceColors(mode, null, false, BackgroundTint.Standard)
                    assertEquals(if (dark) black else white, colors.background)
                    assertEquals(if (dark) white else black, colors.primary)
                    assertEquals(grey, colors.secondaryContainer)
                    assertEquals(black, colors.onSecondaryContainer)
                    assertEquals(white, colors.playbackAccent())
                    assertEquals(colors.primary, preview.primary)
                    assertEquals(colors.background, MochiTheme.colorScheme.background)
                    assertEquals(grey, MochiTheme.colorScheme.secondaryContainer)
                    assertEquals(AccentPalette(white, black), LocalSavedPalette.current)
                }
            }
            val oled = appearanceColors(ThemeMode.Dark, null, false, BackgroundTint.Standard, AppearanceOptions(pureBlack = true))
            assertEquals(Color.Black, oled.background)
            assertEquals(grey, oled.secondaryContainer)
            assertNotEquals(Color.Black, oled.surfaceContainer)
        }
    }

    @Test
    fun snowPaletteKeepsSmallTextLegibleAcrossTintLevels() {
        for (dark in listOf(false, true)) for (tint in BackgroundTint.entries) {
            val colors = AccentPalette.Default.colorScheme(dark, tint)
            with(colors) {
                val surfaces = listOf(background, surface, surfaceContainerLowest, surfaceContainerLow, surfaceContainer,
                    surfaceContainerHigh, surfaceContainerHighest, surfaceBright, surfaceDim, surfaceVariant, selectionSurface)
                for (fill in surfaces) for (ink in listOf(onSurface, onSurfaceVariant, primary)) {
                    assertTrue(contrastRatio(fill, ink) >= 4.5f, "$tint $ink on $fill")
                }
                for ((fill, ink) in listOf(primary to onPrimary, primaryContainer to onPrimaryContainer,
                    secondary to onSecondary, secondaryContainer to onSecondaryContainer,
                    tertiary to onTertiary, tertiaryContainer to onTertiaryContainer, selectionSurface to onSelectionSurface)) {
                    assertTrue(contrastRatio(fill, ink) >= 4.5f, "$tint $ink on $fill")
                }
            }
        }
    }

    @Test
    fun materialAndMochiRolesFollowTheSelectedAlgorithm() = runComposeUiTest {
        val seed = Color(0xFFB0507A)
        setContent {
            for (palette in ThemePalette.entries) {
                for (dark in listOf(false, true)) {
                    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light
                    val reference = if (dark) darkColorScheme(seed, palette.style, pureBlackDark = true)
                        else lightColorScheme(seed, palette.style)
                    val options = AppearanceOptions(palette, pureBlack = true, serifTitles = true)
                    BiliTheme(mode, seed.accentHex(), fontPath = SystemUiFontPath, appearance = options) {
                        val scheme = MaterialTheme.colorScheme
                        assertEquals(reference.primary, scheme.primary)
                        assertEquals(reference.secondaryContainer, scheme.secondaryContainer)
                        assertEquals(reference.onTertiaryContainer, scheme.onTertiaryContainer)
                        assertEquals(reference.background, scheme.background)
                        assertEquals(reference.surfaceContainerHigh, MochiTheme.colorScheme.surfaceContainerHigh)
                        assertEquals(FontFamily.Serif, MaterialTheme.typography.titleLarge.fontFamily)
                        assertNotEquals(FontFamily.Serif, MaterialTheme.typography.bodyLarge.fontFamily)
                        if (dark) {
                            assertEquals(Color.Black, scheme.background)
                            assertNotEquals(Color.Black, scheme.surfaceContainerHigh)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun fixedPaletteIgnoresSeedAndTintButRespectsBlackMode() = runComposeUiTest {
        setContent {
            val options = AppearanceOptions(pureBlack = true, nothingPalette = true)
            val fixed = appearanceColors(ThemeMode.Dark, Color.Green, false, BackgroundTint.Rich, options)
            assertEquals(nothingColorScheme(true).primary, fixed.primary)
            assertEquals(Color.Black, fixed.surface)
            assertEquals(nothingColorScheme(true).surfaceContainerHigh, fixed.surfaceContainerHigh)
        }
    }

    @Test
    fun displayOverridesRespectAvailableSpace() {
        assertEquals(320..580, appearanceWidthRange(400))
        assertEquals(1152..1920, appearanceWidthRange(1600))
        val phone = WindowForm.from(1200.dp, 750.dp, NavigationStyle.Sidebar, LayoutMode.Phone)
        assertFalse(phone.useRail)
        assertFalse(phone.splitPlayer)
        assertFalse(WindowForm.from(780.dp, 710.dp).splitPlayer)
        assertTrue(WindowForm.from(780.dp, 710.dp, layout = LayoutMode.Tablet).splitPlayer)
        assertFalse(WindowForm.from(390.dp, 780.dp, layout = LayoutMode.Tablet).splitPlayer)
    }

    @Test
    fun narrowWindowsKeepReachableNavigation() {
        assertFalse(WindowForm.from(390.dp, 820.dp, NavigationStyle.Sidebar).useRail)
        assertFalse(WindowForm.from(1100.dp, 750.dp, NavigationStyle.Bottom).useRail)
        assertTrue(WindowForm.from(1100.dp, 750.dp, NavigationStyle.Rail).useRail)
    }
}
