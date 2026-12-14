package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SubtitleLabel(shown: String, size: Int) {
    Text(
        shown,
        modifier = Modifier
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .aliMaterial(AliMaterial.Playback, MaterialTheme.shapes.small, elevated = true)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        color = AliColors.StageInk,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = size.sp,
            lineHeight = (size * 1.4f).sp,
            shadow = Shadow(Color.Black.copy(alpha = .7f), Offset(0f, 1f), 3f),
        ),
        textAlign = TextAlign.Center,
    )
}
