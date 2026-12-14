package app.ailiaili.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.ailiaili.core.designsystem.*

@Composable
internal fun VideoActionDialog(
    icon: ImageVector,
    title: String,
    video: String,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AliStageDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        keepActionsVisible = true,
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(44.dp).background(colors.primaryContainer, MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = colors.onPrimaryContainer)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (video.isNotBlank()) Text(video, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariant)
                }
                AliStageIconButton(Icons.Filled.Close, "关闭$title", onDismiss, enabled = !busy)
            }
        },
        text = content,
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!error.isNullOrBlank()) Text(error, Modifier.heightIn(max = 62.dp).verticalScroll(rememberScrollState()),
                    color = colors.error, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically, content = footer)
            }
        },
    )
}

@Composable
internal fun ActionConfirm(label: String, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    Button(onClick, enabled = enabled && !busy, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) {
        if (busy) BiliBusyIndicator(Modifier.size(18.dp)) else Text(label, maxLines = 1)
    }
}

@Composable
internal fun ActionSection(label: String, detail: String = "") {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
