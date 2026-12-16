package app.ailiaili.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.network.LiveDanmaku

@Composable
internal fun LiveChatList(messages: List<LiveDanmaku>, end: Long = messages.size.toLong(), onSpace: (Long) -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (messages.isEmpty()) {
            Text(
                "等待弹幕…",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            return@Column
        }
        val first = (messages.size - 80).coerceAtLeast(0)
        for (index in first until messages.size) {
            key(end - messages.size + index) {
                LiveChatRow(messages[index], onSpace)
            }
        }
    }
}

@Composable
private fun LiveChatRow(message: LiveDanmaku, onSpace: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (message.admin) {
            BiliBadge(text = "房管", style = BiliBadgeStyle.Solid)
        } else if (message.guard > 0) {
            BiliBadge(
                text = when (message.guard) {
                    1 -> "总督"
                    2 -> "提督"
                    else -> "舰长"
                },
                tone = BiliBadgeTone.Warning,
                style = BiliBadgeStyle.Solid,
            )
        }
        if (message.medalName.isNotBlank()) {
            BiliBadge(
                text = "${message.medalName}${message.medalLevel}".take(12),
                tone = BiliBadgeTone.Neutral,
                style = BiliBadgeStyle.Soft,
            )
        }
        if (message.user.isNotBlank()) {
            val hasProfile = message.uid > 0
            Text(
                message.user,
                modifier = if (hasProfile) {
                    Modifier.clickable(role = Role.Button, onClickLabel = "查看用户主页") { onSpace(message.uid) }
                } else {
                    Modifier
                },
                color = if (hasProfile) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            message.text,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
