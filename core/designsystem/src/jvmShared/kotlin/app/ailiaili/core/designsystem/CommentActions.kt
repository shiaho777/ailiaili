package app.ailiaili.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.formatCount

@Composable
fun CommentActions(
    comment: Comment,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onReply: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        val count = formatCount(comment.like.toLong())
        ReactionButton(Icons.Filled.ThumbUp, count, "点赞", comment.liked, onLike)
        ReactionButton(Icons.Filled.ThumbDown, "", "点踩", comment.disliked, onDislike)
        ReactionButton(Icons.AutoMirrored.Filled.Reply, "回复", "回复", null, onReply)
        trailing?.invoke()
    }
}

@Composable
private fun ReactionButton(icon: ImageVector, text: String, label: String, active: Boolean?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        targetValue = if (active == true) colors.primary else colors.onSurfaceVariant,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "comment reaction",
    )
    val pill by animateFloatAsState(
        targetValue = if (active == true) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Spatial),
        label = "comment reaction pill",
    )
    Row(
        Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .biliPressScale(interaction, .94f)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surfaceContainerHigh.copy(alpha = .9f * pill))
            .aliControlFeedback(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (text.isNotEmpty() && text != label) "$label，$text" else label
                if (active != null) stateDescription = if (active) "已$label" else "未$label"
            }.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint)
        if (text.isNotEmpty()) Text(text, color = tint, style = MaterialTheme.typography.labelMedium)
    }
}
