package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
        IconButton(onClick = { request(comment) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.DeleteOutline, "删除评论", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun CommentDeletion?.visibleComments(comments: List<Comment>): List<Comment> =
    if (this == null || deletedIds.isEmpty()) comments else comments.filterNot { it.rpid in deletedIds }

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
    target?.takeIf(session::ownsComment)?.let { comment ->
        AliStageDialog(
            onDismissRequest = { if (!deleting) target = null },
            title = { Text("删除评论") },
            text = { Text("确定删除这条评论？删除后无法恢复。") },
            dismissButton = {
                TextButton(onClick = { target = null }, enabled = !deleting) { Text("取消") }
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        if (deleting) return@TextButton
                        deleting = true
                        scope.launch {
                            repository.deleteComment(oid, comment, type)
                                .onSuccess { QuickActions.showToast("评论已删除") }
                                .onFailure { QuickActions.showToast(it.message ?: "删除评论失败") }
                            target = null
                            deleting = false
                        }
                    },
                ) {
                    Text(if (deleting) "删除中…" else "删除", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    return CommentDeletion(deletedIds, session) { target = it }
}
