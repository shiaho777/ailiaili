package app.ailiaili.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.AppearanceOptions
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.ThemePalette
import kotlin.math.roundToInt
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.crossfadeOrChange
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.effect.content.revealIfShadeChanges
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.isDark

val LocalSystemWidth = compositionLocalOf { 0 }

fun appearanceWidthRange(width: Int): IntRange {
    if (width <= 0) return 320..1920
    return (width * .72f).roundToInt().coerceIn(320, 1920)..(width * 1.45f).roundToInt().coerceIn(320, 1920)
}

internal val LocalAppearance = compositionLocalOf { AppearanceOptions() }
private val LocalReveal = compositionLocalOf<MochiThemeRevealState?> { null }

internal val ThemePalette.style: PaletteStyle
    get() = when (this) {
        ThemePalette.TonalSpot -> PaletteStyle.TonalSpot
        ThemePalette.Expressive -> PaletteStyle.Expressive
        ThemePalette.Vibrant -> PaletteStyle.Vibrant
        ThemePalette.Neutral -> PaletteStyle.Neutral
    }

internal fun ThemeMode.schemeMode(wallpaper: Boolean) = when (this) {
    ThemeMode.System -> if (wallpaper) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
    ThemeMode.Light -> if (wallpaper) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
    ThemeMode.Dark -> if (wallpaper) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
}

@Composable
fun AppearanceRevealHost(content: @Composable () -> Unit) {
    val reveal = rememberMochiThemeRevealState()
    CompositionLocalProvider(LocalReveal provides reveal) {
        MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) { content() }
    }
}

@Composable
fun BiliTheme(settings: AppSettings, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val width = minOf(maxWidth, maxHeight).value.roundToInt().coerceAtLeast(1)
        val requested = settings.appearance.smallestWidth
        val scaled = remember(width, requested, density) {
            if (requested == 0 || width !in 320..1920) density
            else Density(density.density * width / requested.coerceIn(appearanceWidthRange(width)), density.fontScale)
        }
        CompositionLocalProvider(LocalSystemWidth provides width, LocalDensity provides scaled) {
            AppearanceRevealHost {
                BiliTheme(
                    settings.theme, settings.accentHex, settings.accentFollowSystem, settings.fontPath,
                    settings.backgroundTint, settings.appearance, content,
                )
            }
        }
    }
}

@Composable
fun rememberAppearanceTransition(): (ThemeMode?, () -> Unit) -> Unit {
    val reveal = LocalReveal.current
    val systemDark = isSystemInDarkTheme()
    val dark = ui.feice.mochi.theme.MochiTheme.colorScheme.isDark
    return remember(reveal, systemDark, dark) {
        { mode, apply ->
            if (mode == null) reveal.crossfadeOrChange(apply)
            else reveal.revealIfShadeChanges(dark, mode.schemeMode(false).isDark(systemDark), change = apply)
        }
    }
}

val DefaultThemeSeed = Color(0xFF919AA4)

@Composable
fun appearanceColors(
    mode: ThemeMode,
    seed: Color?,
    wallpaper: Boolean,
    tint: BackgroundTint,
    options: AppearanceOptions = LocalAppearance.current,
    animate: Boolean = false,
): ColorScheme {
    val schemeMode = mode.schemeMode(wallpaper)
    val dark = schemeMode.isDark(isSystemInDarkTheme())
    val base = when {
        options.nothingPalette -> nothingColorScheme(dark)
        seed == null && !wallpaper -> remember(dark) { snowColors(dark) }
        else -> remember(schemeMode, seed, options.palette) {
            ThemeController(schemeMode, seed ?: DefaultThemeSeed, options.palette.style)
        }.colorScheme(dark)
    }
    val target = remember(base, options.pureBlack, options.nothingPalette, tint) {
        val colors = if (options.nothingPalette) base else base.tinted(tint)
        colors.withPureBlackDark(options.pureBlack)
    }
    val colors = animateMochiColorScheme(target, animate && LocalReveal.current?.isRevealing != true)
    return remember(colors) { colors.materialColors() }
}

internal fun snowColors(dark: Boolean): MochiColorScheme {
    val (white, black) = AccentPalette.Default
    val paper = if (dark) black else white
    val ink = if (dark) white else black
    val base = if (dark) ui.feice.mochi.theme.darkColorScheme(DefaultThemeSeed)
        else ui.feice.mochi.theme.lightColorScheme(DefaultThemeSeed)
    return base.copy(
        primary = ink, onPrimary = paper, inversePrimary = paper,
        primaryContainer = if (dark) Color(0xFF39434E) else Color(0xFFC4CDD5),
        onPrimaryContainer = ink,
        secondary = if (dark) Color(0xFFC2CAD2) else Color(0xFF38414A),
        onSecondary = paper, secondaryContainer = DefaultThemeSeed, onSecondaryContainer = black,
        tertiary = if (dark) Color(0xFFD3D9DD) else Color(0xFF323A42),
        onTertiary = paper,
        tertiaryContainer = if (dark) Color(0xFF363B40) else Color(0xFFD2D7D9),
        onTertiaryContainer = ink,
        background = paper, onBackground = ink, surface = paper, onSurface = ink,
        surfaceTint = DefaultThemeSeed,
        inverseSurface = ink, inverseOnSurface = paper,
        surfaceVariant = if (dark) Color(0xFF393F46) else Color(0xFFCED3D6),
        onSurfaceVariant = if (dark) Color(0xFFBBC3CB) else Color(0xFF414951),
        outline = if (dark) DefaultThemeSeed else Color(0xFF69737D),
        outlineVariant = if (dark) Color(0xFF535C66) else Color(0xFFB2BAC0),
        surfaceDim = if (dark) Color(0xFF191C20) else Color(0xFFC9CFD2),
        surfaceContainerLowest = if (dark) Color(0xFF191C20) else Color(0xFFF9FAF8),
        surfaceContainerLow = if (dark) Color(0xFF262A2F) else Color(0xFFF1F3F0),
        surfaceContainer = if (dark) Color(0xFF2D3238) else Color(0xFFDEE2E2),
        surfaceContainerHigh = if (dark) Color(0xFF343A41) else Color(0xFFD5DADC),
        surfaceContainerHighest = if (dark) Color(0xFF3C434B) else Color(0xFFCBD1D5),
        surfaceBright = if (dark) Color(0xFF414850) else Color(0xFFF9FAF8),
    )
}

internal fun MochiColorScheme.tinted(tint: BackgroundTint): MochiColorScheme {
    if (tint == BackgroundTint.Standard) return this
    fun layer(color: Color): Color {
        if (tint == BackgroundTint.Rich) return lerp(color, primaryContainer, .24f)
        val grey = color.red * .2126f + color.green * .7152f + color.blue * .0722f
        return lerp(color, Color(grey, grey, grey), .7f)
    }
    return copy(
        background = layer(background), surface = layer(surface), surfaceVariant = layer(surfaceVariant),
        surfaceDim = layer(surfaceDim), surfaceBright = layer(surfaceBright),
        surfaceContainerLowest = layer(surfaceContainerLowest), surfaceContainerLow = layer(surfaceContainerLow),
        surfaceContainer = layer(surfaceContainer), surfaceContainerHigh = layer(surfaceContainerHigh),
        surfaceContainerHighest = layer(surfaceContainerHighest),
    )
}

internal fun MochiColorScheme.materialColors(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer, inversePrimary = inversePrimary,
        secondary = secondary, onSecondary = onSecondary, secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer, tertiary = tertiary, onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
        background = background, onBackground = onBackground, surface = surface, onSurface = onSurface,
        surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant, surfaceTint = surfaceTint,
        inverseSurface = inverseSurface, inverseOnSurface = inverseOnSurface,
        error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = onErrorContainer,
        outline = outline, outlineVariant = outlineVariant, scrim = scrim, surfaceBright = surfaceBright,
        surfaceDim = surfaceDim, surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow, surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh, surfaceContainerHighest = surfaceContainerHighest,
    )
}
