package app.ailiaili.core.designsystem

import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.resources.Res
import app.ailiaili.core.designsystem.resources.misans_regular
import app.ailiaili.core.model.AppearanceOptions
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.HeaderStyle
import app.ailiaili.core.model.ThemeMode
import org.jetbrains.compose.resources.Font
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.nothing.NothingColors
import ui.feice.mochi.nothing.nothingControlPalette
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.LocalMochiIconProvider
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.darkColorScheme as darkMochiColors
import ui.feice.mochi.theme.lightColorScheme as lightMochiColors

fun AccentPalette.colorScheme(dark: Boolean, tint: BackgroundTint = BackgroundTint.Standard): ColorScheme {
    if (this == AccentPalette.Default) return snowColors(dark).tinted(tint).materialColors()
    val roles = if (dark) darkMochiColors(deep, PaletteStyle.Expressive) else lightMochiColors(deep, PaletteStyle.Expressive)
    val strength = when (tint) {
        BackgroundTint.Soft -> if (dark) .14f else .38f
        BackgroundTint.Standard -> if (dark) .32f else .76f
        BackgroundTint.Rich -> if (dark) .52f else 1f
    }
    val tone = if (dark) deep else pale
    val neutralOutline = if (dark) Color(0xFF929298) else Color(0xFF76787F)
    fun layer(neutral: Color, weight: Float = 1f) = tone.copy(alpha = strength * weight).compositeOver(neutral)
    val outline = lerp(roles.outline, neutralOutline, .7f)
    val outlineVariant = lerp(roles.outlineVariant, layer(if (dark) Color(0xFF555555) else Color(0xFFC5C5C5), .28f), .78f)
    return if (dark) {
        val bright = layer(Color(0xFF343434))
        val supporting = readableAccent(readableAccent(Color(0xFFA6A8B0), bright, dark = true), deep, dark = true)
        darkColorScheme(
            primary = pale,
            onPrimary = deep,
            primaryContainer = deep,
            onPrimaryContainer = pale,
            secondary = roles.secondary,
            onSecondary = roles.onSecondary,
            secondaryContainer = roles.secondaryContainer,
            onSecondaryContainer = roles.onSecondaryContainer,
            tertiary = roles.tertiary,
            onTertiary = roles.onTertiary,
            tertiaryContainer = roles.tertiaryContainer,
            onTertiaryContainer = roles.onTertiaryContainer,
            error = roles.error,
            onError = roles.onError,
            errorContainer = roles.errorContainer,
            onErrorContainer = roles.onErrorContainer,
            background = layer(Color(0xFF090909)),
            onBackground = AliColors.StageInk,
            surface = layer(Color(0xFF181818)),
            onSurface = AliColors.StageInk,
            surfaceVariant = layer(Color(0xFF272727)),
            onSurfaceVariant = supporting,
            surfaceBright = bright,
            surfaceDim = layer(Color(0xFF090909)),
            surfaceContainerLowest = layer(Color(0xFF0D0D0D)),
            surfaceContainerLow = layer(Color(0xFF121212)),
            surfaceContainer = layer(Color(0xFF202020)),
            surfaceContainerHigh = layer(Color(0xFF272727)),
            surfaceContainerHighest = layer(Color(0xFF313131)),
            outline = outline,
            outlineVariant = outlineVariant,
            inversePrimary = deep,
            inverseSurface = Color(0xFFEAEAEE),
            inverseOnSurface = AliColors.Ink,
            surfaceTint = roles.primary,
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = deep,
            onPrimary = pale,
            primaryContainer = pale,
            onPrimaryContainer = deep,
            secondary = roles.secondary,
            onSecondary = roles.onSecondary,
            secondaryContainer = roles.secondaryContainer,
            onSecondaryContainer = roles.onSecondaryContainer,
            tertiary = roles.tertiary,
            onTertiary = roles.onTertiary,
            tertiaryContainer = roles.tertiaryContainer,
            onTertiaryContainer = roles.onTertiaryContainer,
            error = roles.error,
            onError = roles.onError,
            errorContainer = roles.errorContainer,
            onErrorContainer = roles.onErrorContainer,
            background = layer(Color.White),
            onBackground = AliColors.Ink,
            surface = layer(Color.White, .4f),
            onSurface = AliColors.Ink,
            surfaceVariant = layer(Color(0xFFEAEAEA), .44f),
            onSurfaceVariant = Color(0xFF51535C),
            surfaceBright = layer(Color.White, .24f),
            surfaceDim = layer(Color(0xFFDEDEDE), .5f),
            surfaceContainerLowest = layer(Color.White, .16f),
            surfaceContainerLow = layer(Color(0xFFF1F1F1), .26f),
            surfaceContainer = layer(Color(0xFFE6E6E6), .36f),
            surfaceContainerHigh = layer(Color(0xFFE0E0E0), .36f),
            surfaceContainerHighest = layer(Color(0xFFD9D9D9), .36f),
            outline = outline,
            outlineVariant = outlineVariant,
            inversePrimary = pale,
            inverseSurface = Color(0xFF1B1B1F),
            inverseOnSurface = AliColors.StageInk,
            surfaceTint = roles.primary,
            scrim = Color.Black,
        )
    }
}

fun themeIconPalette(accentHex: String, nothingPalette: Boolean, systemAccent: Color? = null): AccentPalette {
    val seed = if (nothingPalette) NothingColors.Accent else systemAccent ?: parseAccentHex(accentHex)
    return seed?.let(AccentPalette::from) ?: AccentPalette.Default
}

const val SystemUiFontPath = ":system"

val LocalAccentPreview = compositionLocalOf<(Color?) -> Unit> { {} }

val LocalBiliFontFamily = compositionLocalOf<FontFamily?> { null }

private val AliRippleConfiguration = RippleConfiguration(
    rippleAlpha = RippleAlpha(draggedAlpha = .16f, focusedAlpha = .10f, hoveredAlpha = .08f, pressedAlpha = .10f),
)

@Composable
fun BiliTheme(
    mode: ThemeMode,
    accentHex: String = "",
    followSystem: Boolean = false,
    fontPath: String = "",
    backgroundTint: BackgroundTint = BackgroundTint.Standard,
    appearance: AppearanceOptions = AppearanceOptions(),
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val preview = remember { mutableStateOf<Color?>(null) }
    val previewAccent = remember { { color: Color? -> preview.value = color } }
    val systemAccent = platformDynamicAccent(dark, followSystem && !appearance.nothingPalette)
    val savedPalette = remember(accentHex, systemAccent, appearance.nothingPalette) {
        themeIconPalette(accentHex, appearance.nothingPalette, systemAccent)
    }
    val palette = remember(preview.value, savedPalette) { preview.value?.let(AccentPalette::from) ?: savedPalette }
    val seed = preview.value ?: parseAccentHex(accentHex)
    val target = appearanceColors(mode, seed, systemAccent != null && preview.value == null, backgroundTint, appearance, animate = preview.value == null)
    val fontFamily = if (fontPath == SystemUiFontPath) {
        null
    } else {
        val importedFont = remember(fontPath) {
            if (fontPath.isBlank()) null else loadFontFamily(fontPath)
        }
        importedFont ?: run {
            val regular = Font(Res.font.misans_regular)
            remember(regular) { FontFamily(regular) }
        }
    }
    val typography = remember(fontFamily, appearance.serifTitles) {
        val base = fontFamily?.let { BiliTypography.withFontFamily(it) } ?: BiliTypography
        if (appearance.serifTitles) base.withSerifTitles() else base
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppearance provides appearance,
        LocalMochiIconProvider provides MochiLucide.Provider,
        ui.feice.mochi.navigation.LocalMochiPredictiveBack provides appearance.predictiveBack,
        androidx.compose.material3.LocalContentColor provides target.onSurface,
        LocalBiliFontFamily provides fontFamily,
        LocalAccentPreview provides previewAccent,
        LocalIconPalette provides palette,
        LocalSavedPalette provides savedPalette,
        LocalRippleConfiguration provides AliRippleConfiguration,
    ) {
        MaterialExpressiveTheme(
            colorScheme = target,
            motionScheme = MotionScheme.expressive(),
            shapes = BiliShapes,
            typography = typography,
        ) {
            val materials = remember(appearance.headerStyle) {
                val edge = when (appearance.headerStyle) {
                    HeaderStyle.Plain -> null
                    HeaderStyle.SolidFade -> MochiScrollEdge.of(MochiTopBarStyle.SolidFade)
                    HeaderStyle.TranslucentFade -> MochiScrollEdge.of(MochiTopBarStyle.TranslucentFade)
                }
                MochiMaterials(scrollEdge = edge)
            }
            MochiMaterialTheme(dark = dark, materials = materials, useMochiControls = true) {
                val controls = if (appearance.nothingPalette) nothingControlPalette(dark) else LocalMochiControlPalette.current
                MochiHostTheme(
                    colors = MochiTheme.colorScheme,
                    textStyles = MochiTheme.textStyles,
                    shapes = MochiTheme.shapes,
                    motionScheme = expressiveMotion,
                    materials = materials,
                    shadows = MochiTheme.shadows,
                    contentColor = ui.feice.mochi.theme.LocalContentColor.current,
                    textStyle = ui.feice.mochi.theme.LocalTextStyle.current,
                ) {
                    ProvideMochiOverscroll {
                        androidx.compose.runtime.CompositionLocalProvider(LocalMochiControlPalette provides controls, content = content)
                    }
                }
            }
        }
    }
}

@Composable
fun biliPageColor(): Color = androidx.compose.material3.MaterialTheme.colorScheme.background

private fun Typography.withSerifTitles() = copy(
    displayLarge = displayLarge.copy(fontFamily = FontFamily.Serif),
    displayLargeEmphasized = displayLargeEmphasized.copy(fontFamily = FontFamily.Serif),
    displayMedium = displayMedium.copy(fontFamily = FontFamily.Serif),
    displayMediumEmphasized = displayMediumEmphasized.copy(fontFamily = FontFamily.Serif),
    displaySmall = displaySmall.copy(fontFamily = FontFamily.Serif),
    displaySmallEmphasized = displaySmallEmphasized.copy(fontFamily = FontFamily.Serif),
    headlineLarge = headlineLarge.copy(fontFamily = FontFamily.Serif),
    headlineLargeEmphasized = headlineLargeEmphasized.copy(fontFamily = FontFamily.Serif),
    headlineMedium = headlineMedium.copy(fontFamily = FontFamily.Serif),
    headlineMediumEmphasized = headlineMediumEmphasized.copy(fontFamily = FontFamily.Serif),
    headlineSmall = headlineSmall.copy(fontFamily = FontFamily.Serif),
    headlineSmallEmphasized = headlineSmallEmphasized.copy(fontFamily = FontFamily.Serif),
    titleLarge = titleLarge.copy(fontFamily = FontFamily.Serif),
    titleLargeEmphasized = titleLargeEmphasized.copy(fontFamily = FontFamily.Serif),
    titleMedium = titleMedium.copy(fontFamily = FontFamily.Serif),
    titleMediumEmphasized = titleMediumEmphasized.copy(fontFamily = FontFamily.Serif),
    titleSmall = titleSmall.copy(fontFamily = FontFamily.Serif),
    titleSmallEmphasized = titleSmallEmphasized.copy(fontFamily = FontFamily.Serif),
)

private fun Typography.withFontFamily(family: FontFamily): Typography {
    fun TextStyle.withFamily() = copy(fontFamily = family)
    return copy(
        displayLarge = displayLarge.withFamily(),
        displayMedium = displayMedium.withFamily(),
        displaySmall = displaySmall.withFamily(),
        headlineLarge = headlineLarge.withFamily(),
        headlineMedium = headlineMedium.withFamily(),
        headlineSmall = headlineSmall.withFamily(),
        titleLarge = titleLarge.withFamily(),
        titleMedium = titleMedium.withFamily(),
        titleSmall = titleSmall.withFamily(),
        bodyLarge = bodyLarge.withFamily(),
        bodyMedium = bodyMedium.withFamily(),
        bodySmall = bodySmall.withFamily(),
        labelLarge = labelLarge.withFamily(),
        labelMedium = labelMedium.withFamily(),
        labelSmall = labelSmall.withFamily(),
        displayLargeEmphasized = displayLargeEmphasized.withFamily(),
        displayMediumEmphasized = displayMediumEmphasized.withFamily(),
        displaySmallEmphasized = displaySmallEmphasized.withFamily(),
        headlineLargeEmphasized = headlineLargeEmphasized.withFamily(),
        headlineMediumEmphasized = headlineMediumEmphasized.withFamily(),
        headlineSmallEmphasized = headlineSmallEmphasized.withFamily(),
        titleLargeEmphasized = titleLargeEmphasized.withFamily(),
        titleMediumEmphasized = titleMediumEmphasized.withFamily(),
        titleSmallEmphasized = titleSmallEmphasized.withFamily(),
        bodyLargeEmphasized = bodyLargeEmphasized.withFamily(),
        bodyMediumEmphasized = bodyMediumEmphasized.withFamily(),
        bodySmallEmphasized = bodySmallEmphasized.withFamily(),
        labelLargeEmphasized = labelLargeEmphasized.withFamily(),
        labelMediumEmphasized = labelMediumEmphasized.withFamily(),
        labelSmallEmphasized = labelSmallEmphasized.withFamily(),
    )
}

private val BiliShapes = Shapes(
    extraSmall = MochiRoundedRectangle(4.dp),
    small = MochiRoundedRectangle(8.dp),
    medium = MochiRoundedRectangle(12.dp),
    large = MochiRoundedRectangle(16.dp),
    extraLarge = MochiRoundedRectangle(28.dp),
)

private val BiliTypography = Typography().let { base ->
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    )
}
