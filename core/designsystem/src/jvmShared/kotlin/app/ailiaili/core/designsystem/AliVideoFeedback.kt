package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiProgressRing

@Composable
fun AliVideoGlyph(icon: ImageVector, modifier: Modifier, tint: Color = Color.White, shadowRadius: Dp = 2.dp) {
    Box(modifier) {
        Icon(
            icon, null, Modifier.matchParentSize().offset(y = 1.dp).blur(shadowRadius, BlurredEdgeTreatment.Unbounded),
            tint = Color.Black.copy(alpha = .85f),
        )
        Icon(icon, null, Modifier.matchParentSize(), tint = tint)
    }
}

@Composable
fun AliVideoText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
    color: Color = Color.White,
    maxLines: Int = 1,
) {
    Text(
        text, modifier, color = color, textAlign = TextAlign.Center,
        style = style.copy(shadow = Shadow(Color.Black, Offset(0f, 1f), 4f)),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun AliVideoAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    primary: Boolean = false,
    progress: (() -> Float)? = null,
) {
    val accent = aliPlaybackAccent()
    val diameter = if (compact) 26.dp else if (primary) 52.dp else 38.dp
    val symbol: @Composable () -> Unit = {
        val glyph = @Composable {
            AliVideoGlyph(icon, Modifier.size(diameter * (if (progress != null) .68f else if (primary) .9f else .74f)))
        }
        if (progress != null) {
            MochiProgressRing(
                progress = progress().coerceIn(0f, 1f),
                size = diameter,
                strokeWidth = if (compact) 2.dp else 3.dp,
                color = accent,
                trackColor = Color.White.copy(alpha = .28f),
                content = glyph,
            )
        } else Box(Modifier.size(diameter), contentAlignment = Alignment.Center) { glyph() }
    }
    StageButton(
        onClick,
        if (compact) modifier else modifier.widthIn(min = 72.dp),
        ink = Color.White,
        padding = if (compact) PaddingValues(horizontal = 4.dp) else PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        if (compact) {
            symbol()
            AliVideoText(label, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelMedium)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                symbol()
                AliVideoText(label)
            }
        }
    }
}
