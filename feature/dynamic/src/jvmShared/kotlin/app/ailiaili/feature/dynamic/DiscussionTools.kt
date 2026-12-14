package app.ailiaili.feature.dynamic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.formatCount

internal data class DiscussionFilter(
    val query: String = "",
    val author: Boolean = false,
    val pictures: Boolean = false,
    val conversations: Boolean = false,
) {
    val active get() = query.isNotBlank() || author || pictures || conversations

    fun matches(comment: Comment, owner: Long): Boolean {
        if (author && !(comment.up || owner > 0 && owner == comment.mid)) return false
        if (pictures && comment.pictures.isEmpty()) return false
        val keyword = query.trim()
        return keyword.isEmpty() || comment.name.contains(keyword, true) || comment.message.contains(keyword, true)
    }
}

internal data class DiscussionGroup(
    val root: Comment,
    val replies: List<Comment>,
    val loadedCount: Int,
)

internal fun filterDiscussion(
    roots: List<Comment>,
    extras: Map<Long, List<Comment>>,
    deleted: Set<Long>,
    owner: Long,
    filter: DiscussionFilter,
    focus: Long?,
): List<DiscussionGroup> = roots.mapNotNull { root ->
    if (root.rpid in deleted || focus != null && focus != root.rpid) return@mapNotNull null
    val all = extras[root.rpid] ?: root.replies
    val replies = all.filterNot { it.rpid in deleted }
    if (focus != null || !filter.active) return@mapNotNull DiscussionGroup(root, replies, all.size)
    if (filter.conversations && replies.isEmpty() && root.replyCount <= all.size) return@mapNotNull null
    val hits = replies.filter { filter.matches(it, owner) }
    if (hits.isEmpty() && !filter.matches(root, owner)) return@mapNotNull null
    DiscussionGroup(root, hits, all.size)
}

@Composable
internal fun DiscussionBar(
    vm: DynamicDetailViewModel,
    total: Long,
    focused: Comment?,
    matches: Int,
    onResetPosition: () -> Unit,
    onSort: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(colors.background)
            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        if (focused != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AliStageIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回评论列表", vm::leaveDiscussion)
                Column(Modifier.weight(1f)) {
                    Text("楼中楼 · ${maxOf(focused.replyCount, vm.replyExtra[focused.rpid]?.size ?: 0)} 条回复",
                        style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 1)
                    Text(focused.name + " · " + focused.message.ifBlank { "图片" }, style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BiliAssistChip("回到主评", onResetPosition)
            }
        } else if (vm.searching) {
            val filter = vm.filter
            fun update(next: DiscussionFilter) {
                vm.filter = next
                onResetPosition()
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BiliSearchField(
                    filter.query, { update(filter.copy(query = it)) }, null,
                    "搜索已加载的评论和回复", Modifier.weight(1f),
                    autoFocus = true, accessibilityLabel = "搜索评论或用户名",
                )
                AliStageIconButton(Icons.Filled.Close, "退出评论搜索", vm::leaveDiscussion)
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 2.dp, top = 6.dp, bottom = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                BiliFilterChip(filter.author, { update(filter.copy(author = !filter.author)) }, { Text("UP 主") })
                BiliFilterChip(filter.pictures, { update(filter.copy(pictures = !filter.pictures)) }, { Text("有图") })
                BiliFilterChip(filter.conversations, { update(filter.copy(conversations = !filter.conversations)) }, { Text("有回复") })
                if (filter.active) Text("$matches 组", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 390.dp
                val tiny = maxWidth < 310.dp
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (total > 0 && (!tiny || total < 1000)) "评论 ${formatCount(total)}" else "评论",
                        modifier = Modifier.weight(1f).padding(start = 6.dp), maxLines = 1,
                        color = colors.onSurface, style = MaterialTheme.typography.titleMedium,
                    )
                    AliStageTabs(
                        labels = listOf("热门", "最新"),
                        selected = if (vm.commentMode == 3) 0 else 1,
                        onSelect = { onSort(if (it == 0) 3 else 2) },
                        modifier = Modifier.width(if (compact) 118.dp else 158.dp),
                        underline = true,
                    )
                    AliStageIconButton(Icons.Filled.Search, "搜索和筛选评论", { vm.searching = true })
                    if (vm.refreshingComments) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            BiliBusyIndicator(Modifier.size(18.dp))
                        }
                    } else {
                        AliStageIconButton(Icons.Filled.Refresh, "刷新评论", {
                            vm.loadComments(reset = true)
                            onResetPosition()
                        })
                    }
                }
            }
        }
    }
}
