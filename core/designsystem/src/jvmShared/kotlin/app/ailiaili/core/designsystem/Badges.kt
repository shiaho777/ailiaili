package app.ailiaili.core.designsystem

import ui.feice.mochi.basic.MochiSurface
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 小状态标：直播中、清晰度、未读数、等级、私密、更新至第 N 话。
 * 和统计胶囊分开：Badge 只表达状态/短标签，不承载“数值 + 单位”的统计。
 */
enum class BiliBadgeTone { Accent, Neutral, Dark, Success, Warning }

enum class BiliBadgeStyle { Solid, Soft, Outline }

enum class BiliBadgeSize { Small, Medium }

private data class BadgePalette(
    val container: Color,
    val content: Color,
    val border: BorderStroke?,
)

@Composable
private fun badgePalette(tone: BiliBadgeTone, style: BiliBadgeStyle): BadgePalette {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .36f
    val accent = when (tone) {
        BiliBadgeTone.Accent -> MaterialTheme.colorScheme.primary
        BiliBadgeTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        BiliBadgeTone.Dark -> Color.White
        BiliBadgeTone.Success -> if (dark) Color(0xFF9ED4AA) else Color(0xFF28633E)
        BiliBadgeTone.Warning -> if (dark) Color(0xFFEFC181) else Color(0xFF795019)
    }
    return when (style) {
        BiliBadgeStyle.Solid -> when (tone) {
            BiliBadgeTone.Dark -> BadgePalette(
                Color.Black.copy(alpha = 0.72f),
                Color.White,
                null,
            )
            BiliBadgeTone.Neutral -> BadgePalette(
                MaterialTheme.colorScheme.onSurface,
                MaterialTheme.colorScheme.surface,
                null,
            )
            BiliBadgeTone.Accent -> BadgePalette(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                null,
            )
            else -> BadgePalette(accent, if (dark) AliColors.Ink else Color.White, null)
        }
        BiliBadgeStyle.Soft -> when (tone) {
            BiliBadgeTone.Accent -> BadgePalette(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                null,
            )
            BiliBadgeTone.Dark -> BadgePalette(
                Color.Black.copy(alpha = 0.5f),
                Color.White,
                null,
            )
            BiliBadgeTone.Neutral -> BadgePalette(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.onSurfaceVariant,
                null,
            )
            else -> BadgePalette(accent.copy(alpha = 0.16f), accent, null)
        }
        BiliBadgeStyle.Outline -> BadgePalette(
            Color.Transparent,
            accent,
            BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        )
    }
}

@Composable
fun BiliBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BiliBadgeTone = BiliBadgeTone.Neutral,
    style: BiliBadgeStyle = BiliBadgeStyle.Soft,
    size: BiliBadgeSize = BiliBadgeSize.Small,
) {
    if (text.isBlank()) return
    val palette = badgePalette(tone, style)
    val small = size == BiliBadgeSize.Small
    val shape = MaterialTheme.shapes.extraSmall
    MochiSurface(
        modifier = if (palette.border == null) modifier else modifier.border(palette.border, shape),
        shape = shape,
        color = palette.container,
        contentColor = palette.content,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(
                horizontal = if (small) 6.dp else 9.dp,
                vertical = if (small) 2.dp else 4.dp,
            ),
            color = palette.content,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
