package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.Session
import kotlinx.coroutines.launch

class CommentDeletion internal constructor(
    val deletedIds: Set<Long>,
    private val session: Session,
    private val request: (Comment) -> Unit,
) {
    @Composable
    fun Button(comment: Comment) {
        if (!session.ownsComment(comment) || comment.rpid <= 0 || comment.rpid in deletedIds) return
        val colors = MaterialTheme.colorScheme
        val interaction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .size(36.dp)
                .biliPressScale(interaction, .9f)
                .clip(CircleShape)
                .aliControlFeedback(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = { request(comment) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.DeleteOutline, "删除评论", Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
    }
}

fun CommentDeletion?.visibleComments(comments: List<Comment>): List<Comment> =
    if (this == null || deletedIds.isEmpty()) comments else comments.filterNot { it.rpid in deletedIds }

@Composable
private fun DeletionAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .heightIn(min = 40.dp)
            .biliPressScale(interaction, .97f)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surfaceContainerHigh)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (busy) BiliBusyIndicator(Modifier.size(16.dp), color = colors.onSurfaceVariant)
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface.copy(alpha = if (enabled) 1f else .38f),
            maxLines = 1,
        )
    }
}

@Composable
fun rememberCommentDeletion(oid: Long, type: Int = 1): CommentDeletion? {
    if (oid <= 0 || type <= 0) return null
    val repository = AppGraph.repo
    val session by repository.session.collectAsState()
    val deletions by repository.deletedComments.collectAsState()
    val deletedIds = remember(oid, type, deletions) {
        deletions.filter { it.oid == oid && it.type == type }.mapTo(mutableSetOf()) { it.rpid }
    }
    val scope = rememberCoroutineScope()
    var target by remember(oid, type, session.dedeUserId, session.loggedIn) { mutableStateOf<Comment?>(null) }
    var deleting by remember(oid, type, session.dedeUserId, session.loggedIn) { mutableStateOf(false) }
    StageOverlay(target?.takeIf(session::ownsComment)) { comment ->
        AliStageDialog(
            onDismissRequest = { if (!deleting) target = null },
            title = { Text("删除评论") },
            text = { Text("确定删除这条评论？删除后无法恢复。") },
            dismissButton = {
                DeletionAction("取消", onClick = { target = null }, enabled = !deleting)
            },
            confirmButton = {
                DeletionAction(
                    label = if (deleting) "删除中…" else "删除",
                    enabled = !deleting,
                    busy = deleting,
                    onClick = {
                        if (deleting) return@DeletionAction
                        deleting = true
                        scope.launch {
                            repository.deleteComment(oid, comment, type)
                                .onSuccess { QuickActions.showToast("评论已删除") }
                                .onFailure { QuickActions.showToast(it.message ?: "删除评论失败") }
                            target = null
                            deleting = false
                        }
                    },
                )
            },
        )
    }
    return CommentDeletion(deletedIds, session) { target = it }
}
