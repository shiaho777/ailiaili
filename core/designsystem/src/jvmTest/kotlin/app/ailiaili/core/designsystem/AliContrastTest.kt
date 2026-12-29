package app.ailiaili.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AliContrastTest {
    private val lightScheme = AccentPalette.Default.colorScheme(false)
    private val darkScheme = AccentPalette.Default.colorScheme(true)

    @Test
    fun themeAndPlaybackAccentsHaveReadableForegrounds() {
        assertTrue(contrastRatio(AliColors.StageInk, AliColors.Ink) >= 4.5f)
        assertTrue(contrastRatio(AliColors.StageMuted, AliColors.StagePanel) >= 4.5f)
        for (scheme in listOf(lightScheme, darkScheme)) {
            assertTrue(contrastRatio(scheme.playbackAccent(), AliColors.StagePanel) >= 4.5f)
            assertTrue(contrastRatio(scheme.playbackAccent(), AliColors.Ink) >= 4.5f)
            assertTrue(contrastRatio(scheme.onBackground, scheme.background) >= 4.5f)
            assertTrue(contrastRatio(scheme.onSurfaceVariant, scheme.surfaceContainerLow) >= 4.5f)
            assertTrue(contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 4.5f)
            assertTrue(contrastRatio(scheme.onSurfaceVariant, scheme.surfaceContainerHighest) >= 4.5f)
            assertTrue(contrastRatio(scheme.primary, scheme.surfaceContainerHigh) >= 4.5f)
            assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f)
            assertTrue(contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5f)
        }
    }

    @Test
    fun selectionAndPlaybackUseTheIvoryIconColors() {
        val lightScheme = AccentPalette.Ivory.colorScheme(false)
        val darkScheme = AccentPalette.Ivory.colorScheme(true)
        val pale = Color(0xFFECEDE7)
        val deep = Color(0xFF484639)
        assertEquals(pale, lightScheme.primaryContainer)
        assertEquals(deep, lightScheme.onPrimaryContainer)
        assertEquals(deep, lightScheme.primary)
        assertEquals(deep, darkScheme.primaryContainer)
        assertEquals(pale, darkScheme.onPrimaryContainer)
        assertEquals(pale, darkScheme.primary)
        for ((base, dark) in listOf(lightScheme to false, darkScheme to true)) {
            assertEquals(pale, base.playbackAccent())
            assertEquals(base.background, AccentPalette.from(pale).colorScheme(dark).background)
        }
    }

    @Test
    fun ivorySurfacesStayWarmWhileVideoStaysNeutral() {
        val light = AccentPalette.Ivory.colorScheme(false)
        val dark = AccentPalette.Ivory.colorScheme(true)
        for (scheme in listOf(light, dark)) {
            assertTrue(scheme.primary.blue < minOf(scheme.primary.green, scheme.primary.red))
            assertTrue(contrastRatio(scheme.primaryContainer, scheme.surface) in 1.1f..1.65f)
        }
        assertTrue(light.background.luminance() < light.surface.luminance())
        val darkLevels = listOf(
            dark.background,
            dark.surfaceContainerLow,
            dark.fillFor(AliMaterial.Panel),
            dark.fillFor(AliMaterial.Inset),
            dark.fillFor(AliMaterial.Floating),
            dark.surfaceContainerHighest,
        )
        for (color in darkLevels + listOf(light.background, light.surface)) {
            assertTrue(color.blue < minOf(color.green, color.red))
        }
        for (color in listOf(AliColors.StageMedia, AliColors.StagePanel)) {
            assertTrue(color.blue - color.red < .04f)
        }
        assertTrue(darkLevels.zipWithNext().all { (lower, higher) -> lower.luminance() < higher.luminance() })
        assertTrue(contrastRatio(dark.background, dark.surfaceContainerHighest) < 2f)
        assertTrue(light.playbackAccent().blue < light.playbackAccent().red)
        assertEquals(dark.primary, dark.playbackAccent())
    }

    @Test
    fun adjustsCustomAccentsThatBlendIntoTheSurface() {
        val lightSurface = lightScheme.surfaceContainerHigh
        val darkSurface = darkScheme.surfaceContainerHigh
        val requested = listOf(Color.White, Color.Black, AliColors.DeepBlue, AliColors.PaleBlue)
        for (accent in requested) {
            assertTrue(contrastRatio(readableAccent(accent, lightSurface, dark = false), lightSurface) >= 4.5f)
            assertTrue(contrastRatio(readableAccent(accent, darkSurface, dark = true), darkSurface) >= 4.5f)
        }
        assertEquals(AliColors.Ink, readableAccent(AliColors.Ink, lightSurface, dark = false))
    }

    @Test
    fun customSeedsTintEveryLayerAndKeepControlsReadable() {
        val seeds = listOf(Color.White, Color.Black, Color(0xFF10B981), Color(0xFFAA8C62))
        for ((base, dark) in listOf(lightScheme to false, darkScheme to true)) {
            for (seed in seeds) {
                val scheme = AccentPalette.from(seed).colorScheme(dark)
                val floating = scheme.fillFor(AliMaterial.Floating)
                assertNotEquals(base.background, scheme.background)
                assertNotEquals(base.surface, scheme.surface)
                assertEquals(AliColors.StagePanel, scheme.fillFor(AliMaterial.Playback))
                assertNotEquals(base.fillFor(AliMaterial.Inset), scheme.fillFor(AliMaterial.Inset))
                assertNotEquals(base.fillFor(AliMaterial.Floating), floating)
                assertTrue(scheme.primaryContainer != base.primaryContainer)
                assertTrue(
                    contrastRatio(scheme.onSurfaceVariant, floating) >= 4.5f,
                    "Supporting text on $floating with seed $seed and dark=$dark",
                )
                assertTrue(contrastRatio(scheme.primary, floating) >= 4.5f, "Accent on $floating with seed $seed and dark=$dark")
                assertTrue(contrastRatio(scheme.playbackAccent(), AliColors.StagePanel) >= 4.5f)
                assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f)
                assertTrue(contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5f)
            }
        }
    }
}
