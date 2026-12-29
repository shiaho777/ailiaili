package app.ailiaili.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

data class AccentPalette(val pale: Color, val deep: Color) {
    companion object {
        val PaleBlue = AccentPalette(AliColors.PaleBlue, AliColors.DeepBlue)
        val Mint = AccentPalette(Color(0xFFDCF3E5), Color(0xFF19543E))
        val Blush = AccentPalette(Color(0xFFFFE3EC), Color(0xFF802F50))
        val Lavender = AccentPalette(Color(0xFFEBE5F6), Color(0xFF554071))
        val Ivory = AccentPalette(Color(0xFFECEDE7), Color(0xFF484639))
        val Default = AccentPalette(Color(0xFFE6E8E5), Color(0xFF1F2226))

        private val presets = listOf(Ivory, PaleBlue, Mint, Blush, Lavender).associateBy { it.pale }

        fun fromHex(hex: String): AccentPalette = parseAccentHex(hex)?.let(::from) ?: Default

        fun from(color: Color): AccentPalette {
            val seed = color.convert(ColorSpaces.Srgb)
            presets[seed]?.let { return it }
            val hsv = AccentHsv.from(seed)
            val light = seed.luminance()
            val pale = if (light in 0.73f..0.86f) seed else {
                hsv.tone(.74f + hsv.brightness * .10f, hsv.saturation.coerceAtMost(.32f))
            }
            val deep = if (light in 0.035f..0.075f) seed else {
                hsv.tone(.036f + hsv.brightness * .032f, (hsv.saturation * 3.6f).coerceAtMost(.9f))
            }
            return AccentPalette(pale, deep)
        }
    }
}

data class AccentHsv(val hue: Float, val saturation: Float, val brightness: Float) {
    val color: Color get() = Color.hsv(hue, saturation, brightness)

    internal fun tone(luminance: Float, saturation: Float): Color {
        fun sample(level: Float) = if (level < .5f) Color.hsv(hue, saturation, 2f * level)
            else Color.hsv(hue, saturation * (2f - 2f * level), 1f)
        var low = 0f
        var high = 1f
        repeat(11) {
            val level = (low + high) / 2f
            if (sample(level).luminance() < luminance) low = level else high = level
        }
        return sample(high)
    }

    companion object {
        fun from(color: Color, previousHue: Float = 0f): AccentHsv {
            val (r, g, b) = color.convert(ColorSpaces.Srgb)
            val max = maxOf(r, g, b)
            val span = max - minOf(r, g, b)
            if (span == 0f) return AccentHsv(previousHue, 0f, max)
            val sector = when (max) {
                r -> (g - b) / span
                g -> (b - r) / span + 2f
                else -> (r - g) / span + 4f
            }
            return AccentHsv((sector * 60f + 360f) % 360f, span / max, max)
        }
    }
}

fun parseAccentHex(hex: String): Color? {
    val raw = hex.trim().removePrefix("#")
    if (raw.length != 6 || raw.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    return Color(0xFF000000 or raw.toLong(16))
}

fun Color.accentHex(): String = (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()
