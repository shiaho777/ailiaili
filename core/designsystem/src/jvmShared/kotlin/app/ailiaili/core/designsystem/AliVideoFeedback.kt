package app.ailiaili.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun AliVideoGlyph(icon: ImageVector, modifier: Modifier, tint: Color = Color.White) {
    Box(modifier) {
        Icon(
            icon, null, Modifier.matchParentSize().offset(y = 1.dp).blur(2.dp, BlurredEdgeTreatment.Unbounded),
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
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val accent = aliPlaybackAccent()
    val tint = if (hovered) accent else Color.White
    val button = modifier.heightIn(min = 44.dp)
        .biliPressScale(interaction, .92f)
        .aliControlFeedback(interaction, focusColor = accent, surfaceFeedback = false)
        .clickable(interaction, null, role = Role.Button, onClick = onClick)
    val symbol = @Composable {
        val diameter = if (compact) 26.dp else if (primary) 52.dp else 38.dp
        Box(
            Modifier.size(diameter).drawBehind {
                if (progress != null) {
                    val stroke = Stroke(if (compact) 2.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(Color.White.copy(alpha = .28f), style = stroke)
                    drawArc(accent, -90f, 360f * progress().coerceIn(0f, 1f), false, style = stroke)
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            AliVideoGlyph(icon, Modifier.size(diameter * (if (progress != null) .68f else if (primary) .9f else .74f)), tint)
        }
    }
    if (compact) {
        Row(
            button.padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            symbol()
            AliVideoText(label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    } else {
        Column(
            button.widthIn(min = 72.dp).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            symbol()
            AliVideoText(label, color = tint)
        }
    }
}
