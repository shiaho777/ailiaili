package app.ailiaili.feature.space

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.BiliBackHeader
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.cdnThumb
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

@Composable
fun RelationsRoute(mid: Long, followers: Boolean, onBack: () -> Unit, onSpace: (Long) -> Unit) {
    val session by AppGraph.repo.session.collectAsState()
    val title = if (followers) "粉丝" else "关注"
    var refresh by remember { mutableIntStateOf(0) }
    RegisterPageRefresh { refresh++ }
    var page by remember(mid, followers, refresh, session.dedeUserId) { mutableIntStateOf(1) }
    var users by remember(mid, followers, refresh, session.dedeUserId) { mutableStateOf<List<FollowUser>>(emptyList()) }
    var loading by remember(mid, followers, refresh, session.dedeUserId) { mutableStateOf(true) }
    var more by remember(mid, followers, refresh, session.dedeUserId) { mutableStateOf(false) }
    var error by remember(mid, followers, refresh, session.dedeUserId) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var query by remember(mid, followers, session.dedeUserId) { mutableStateOf("") }
    val list = rememberLazyListState()
    fun next() {
        if (!loading && more && error == null) {
            loading = true
            page++
        }
    }
    LaunchedEffect(mid, followers, page, refresh, retry, session.dedeUserId) {
        loading = true
        error = null
        val result = if (followers) AppGraph.repo.followers(mid, page) else AppGraph.repo.followings(mid, page)
        result.onSuccess { loaded ->
            val merged = (users + loaded.items).distinctBy { it.mid }
            more = loaded.hasMore && merged.size > users.size
            users = merged
        }.onFailure { error = it.message ?: "列表加载失败" }
        loading = false
    }
    val shown = remember(users, query) {
        val needle = query.trim()
        users.filter { it.name.contains(needle, ignoreCase = true) }
    }
    LaunchedEffect(query, shown.isEmpty(), more, loading, error) {
        if (query.isNotBlank() && shown.isEmpty() && more && !loading && error == null) {
            delay(300)
            next()
        }
    }
    LaunchedEffect(list, users.size, shown.size, more) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }.collect { index ->
            if (index >= 0 && index >= shown.size - 4) next()
        }
    }
    Scaffold(topBar = { BiliBackHeader(title, onBack) }) { padding ->
        AliStageBody(Modifier.padding(padding), maxWidth = 800.dp) {
            BiliSearchField(
                value = query,
                onValueChange = {
                    query = it
                    list.requestScrollToItem(0)
                },
                onSearch = null,
                placeholder = "搜索$title",
                accessibilityLabel = "搜索$title",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LoadBox(
                loading = shown.isEmpty() && (loading || more && query.isNotBlank() && error == null),
                error = error,
                empty = shown.isEmpty(),
                emptyText = if (query.isBlank()) "暂无$title" else "没有匹配的用户",
                onRetry = { retry++ },
            ) {
                LazyColumn(
                    Modifier.fillMaxSize().smoothWheelScroll(list, LocalWheelSpeed.current),
                    state = list,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(shown, key = { it.mid }) { user ->
                        val interaction = remember { MutableInteractionSource() }
                        ListItem(
                            headlineContent = { Text(user.name) },
                            supportingContent = if (user.sign.isBlank()) null else {
                                { Text(user.sign, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            },
                            leadingContent = {
                                val avatar = Modifier.size(44.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                if (user.face.isBlank()) {
                                    Icon(Icons.Filled.Person, null, avatar.padding(10.dp))
                                } else {
                                    AsyncImage(cdnThumb(user.face, 120), null, avatar, contentScale = ContentScale.Crop)
                                }
                            },
                            modifier = Modifier.aliControlFeedback(interaction, leadingMark = true)
                                .clickable(interaction, indication = null, role = Role.Button, onClickLabel = "查看主页") {
                                    onSpace(user.mid)
                                },
                        )
                    }
                    if (loading || error != null || more) {
                        item {
                            BiliPaginationFooter(loading, error, { if (error != null) retry++ else next() })
                        }
                    }
                }
            }
        }
    }
}
