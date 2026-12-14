package app.ailiaili.feature.space

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.designsystem.shellBottomClearance
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.cdnThumb
import coil3.compose.AsyncImage

import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.AliTabContent
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.accountViewModel

private class RelationsModel(mid: Long) : ViewModel() {
    private val repo = AppGraph.repo
    val fans = numberedPages(viewModelScope, FollowUser::mid) { repo.followers(mid, it) }
    val following = numberedPages(viewModelScope, FollowUser::mid) { repo.followings(mid, it) }
}

internal fun hiddenRelations(message: String?) = message != null &&
    ("隐私设置" in message || "列表不可见" in message || "不公开" in message)

internal fun FollowUser.matchesPerson(term: String) = name.contains(term, true) ||
    sign.contains(term, true) || mid.toString().contains(term)

@Composable
fun RelationsRoute(
    mid: Long, followers: Boolean, onBack: () -> Unit, onSpace: (Long) -> Unit, onLogin: () -> Unit, visible: Boolean,
) {
    val session by AppGraph.repo.session.collectAsState()
    val model = accountViewModel("relations-$mid") { RelationsModel(mid) }
    var fans by rememberSaveable(mid, followers) { mutableStateOf(followers) }
    val holder = rememberSaveableStateHolder()
    val page = if (fans) model.fans else model.following
    val title = if (fans) "粉丝" else "关注"
    if (visible && session.loggedIn) RegisterPageRefresh(page::refresh)
    LaunchedEffect(page, session.loggedIn) {
        if (session.loggedIn && page.rows.isEmpty() && page.error == null) page.load()
    }
    Column(Modifier.fillMaxSize()) {
        AliStagePageHeader(title, onBack = onBack) {
            if (session.loggedIn) AliStageIconButton(Icons.Filled.Refresh, "刷新$title", page::refresh, enabled = !page.loading)
        }
        if (!session.loggedIn) {
            BiliEmptyState("登录后查看$title", action = { TextButton(onLogin) { Text("登录") } })
            return@Column
        }
        AliStageBody(Modifier.weight(1f), maxWidth = 800.dp) {
            AliStageTabs(listOf("粉丝", "关注"), if (fans) 0 else 1, { fans = it == 0 },
                Modifier.fillMaxWidth().padding(horizontal = 14.dp), underline = true)
            AliTabContent(fans, Modifier.weight(1f)) {
                holder.SaveableStateProvider(title) {
                    if (hiddenRelations(page.error)) {
                        BiliEmptyState(
                            "${title}列表未公开", message = "这位 UP 主设置了访问权限",
                            icon = Icons.Filled.Lock, modifier = Modifier.fillMaxSize(),
                        )
                        return@SaveableStateProvider
                    }
                    var query by rememberSaveable { mutableStateOf("") }
                    val list = rememberLazyListState()
                    val shown = remember(page.rows, query) { page.rows.filter { it.matchesPerson(query.trim()) } }
                    val navBottom = shellBottomClearance()
                    LaunchedEffect(list, shown.size, query, visible) {
                        if (query.isNotBlank() || !visible || shown.isEmpty()) return@LaunchedEffect
                        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }.collect { index ->
                            if (index >= 0 && index >= shown.size - 4 && page.error == null) page.load()
                        }
                    }
                    Column {
                        BiliSearchField(
                            query, { query = it; list.requestScrollToItem(0) }, null,
                            "在已加载的 ${page.rows.size} 人中搜索昵称、UID 或签名", accessibilityLabel = "搜索$title",
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        LazyColumn(
                            Modifier.weight(1f).smoothWheelScroll(list, LocalWheelSpeed.current), state = list,
                            contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 12.dp + navBottom),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(shown, key = { it.mid }) { user -> RelationRow(user) { onSpace(user.mid) } }
                            if (shown.isEmpty() && !page.loading && page.error == null) item {
                                BiliEmptyState(if (query.isBlank()) "暂无$title" else "已加载用户中没有匹配项")
                            }
                            item { PagerFooter(page, shown.size, true) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationRow(user: FollowUser, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .biliPressScale(interaction, .985f)
            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
            .aliControlFeedback(interaction, leadingMark = true)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "查看主页",
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val avatar = Modifier.size(44.dp).clip(CircleShape).background(colors.surfaceContainerHigh)
        if (user.face.isBlank()) {
            Icon(Icons.Filled.Person, null, avatar.padding(10.dp), tint = colors.onSurfaceVariant)
        } else {
            AsyncImage(cdnThumb(user.face, 120), null, avatar, contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                user.name,
                color = colors.onSurface,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("UID ${user.mid}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            if (user.sign.isNotBlank()) {
                Text(
                    user.sign,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
