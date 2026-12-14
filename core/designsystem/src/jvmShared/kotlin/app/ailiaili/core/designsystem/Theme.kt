package app.ailiaili.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.designsystem.resources.Res
import app.ailiaili.core.designsystem.resources.misans_regular
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.ThemeMode
import org.jetbrains.compose.resources.Font

fun AccentPalette.colorScheme(dark: Boolean, tint: BackgroundTint = BackgroundTint.Standard): ColorScheme {
    val strength = when (tint) {
        BackgroundTint.Soft -> if (dark) .14f else .38f
        BackgroundTint.Standard -> if (dark) .32f else .76f
        BackgroundTint.Rich -> if (dark) .52f else 1f
    }
    val tone = if (dark) deep else pale
    fun layer(neutral: Color, weight: Float = 1f) = tone.copy(alpha = strength * weight).compositeOver(neutral)
    return if (dark) {
        val bright = layer(Color(0xFF343434))
        val supporting = readableAccent(readableAccent(Color(0xFFA6A8B0), bright, dark = true), deep, dark = true)
        darkColorScheme(
            primary = pale,
            onPrimary = deep,
            primaryContainer = deep,
            onPrimaryContainer = pale,
            secondary = supporting,
            onSecondary = Color(0xFF1B1B1F),
            secondaryContainer = layer(Color(0xFF242424)),
            onSecondaryContainer = AliColors.StageInk,
            tertiary = Color(0xFF9CCBA6),
            onTertiary = Color(0xFF15351F),
            tertiaryContainer = Color(0xFF1F3A27),
            onTertiaryContainer = Color(0xFFC9E8D0),
            error = Color(0xFFF2AFA6),
            onError = Color(0xFF411B17),
            errorContainer = Color(0xFF49302B),
            onErrorContainer = Color(0xFFFFCFC6),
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
            outline = Color(0xFF85858C),
            outlineVariant = layer(Color(0xFF424242)),
            inversePrimary = deep,
            inverseSurface = Color(0xFFEAEAEE),
            inverseOnSurface = AliColors.Ink,
            surfaceTint = Color.Transparent,
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = deep,
            onPrimary = pale,
            primaryContainer = pale,
            onPrimaryContainer = deep,
            secondary = Color(0xFF51535C),
            onSecondary = Color.White,
            secondaryContainer = layer(Color(0xFFE9E9E9), .44f),
            onSecondaryContainer = AliColors.Ink,
            tertiary = Color(0xFF3F7A52),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDFF0E3),
            onTertiaryContainer = Color(0xFF24502F),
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
            outline = Color(0xFF767880),
            outlineVariant = layer(Color(0xFFCDCDCD), .36f),
            inversePrimary = pale,
            inverseSurface = Color(0xFF1B1B1F),
            inverseOnSurface = AliColors.StageInk,
            surfaceTint = Color.Transparent,
            scrim = Color.Black,
        )
    }
}

const val SystemUiFontPath = ":system"

val LocalAccentPreview = compositionLocalOf<(Color?) -> Unit> { {} }

val LocalBiliFontFamily = compositionLocalOf<FontFamily?> { null }

private val AliRippleConfiguration = RippleConfiguration(
    rippleAlpha = RippleAlpha(draggedAlpha = .08f, focusedAlpha = .15f, hoveredAlpha = .05f, pressedAlpha = 0f),
)

@Composable
fun BiliTheme(
    mode: ThemeMode,
    accentHex: String = "",
    followSystem: Boolean = false,
    fontPath: String = "",
    backgroundTint: BackgroundTint = BackgroundTint.Standard,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val preview = remember { mutableStateOf<Color?>(null) }
    val previewAccent = remember { { color: Color? -> preview.value = color } }
    val systemAccent = platformDynamicAccent(dark, followSystem)
    val savedPalette = remember(accentHex, systemAccent) {
        systemAccent?.let(AccentPalette::from) ?: AccentPalette.fromHex(accentHex)
    }
    val palette = remember(preview.value, savedPalette) { preview.value?.let(AccentPalette::from) ?: savedPalette }
    val target = remember(palette, dark, backgroundTint) { palette.colorScheme(dark, backgroundTint) }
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
    val typography = remember(fontFamily) {
        fontFamily?.let { BiliTypography.withFontFamily(it) } ?: BiliTypography
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalBiliFontFamily provides fontFamily,
        LocalAccentPreview provides previewAccent,
        LocalIconPalette provides palette,
        LocalSavedPalette provides savedPalette,
        LocalRippleConfiguration provides AliRippleConfiguration,
    ) {
        MaterialExpressiveTheme(
            colorScheme = target,
            motionScheme = MotionScheme.standard(),
            shapes = BiliShapes,
            typography = typography,
            content = content,
        )
    }
}

@Composable
fun biliPageColor(): Color = androidx.compose.material3.MaterialTheme.colorScheme.background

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
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val BiliTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp),
        headlineMedium = base.headlineMedium.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp),
        headlineSmall = base.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.3).sp),
        titleLarge = base.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp),
        titleMedium = base.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = base.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = base.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
    )
}
