package app.ailiaili.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.ExternalLinkDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.BiliSectionHeader
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.InteractionNotice
import app.ailiaili.core.model.MessageCounts
import app.ailiaili.core.model.MsgSession
import app.ailiaili.core.model.NoticeKind
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.cdnThumb
import app.ailiaili.core.model.formatRelativeTime
import coil3.compose.AsyncImage

internal enum class BrowserNotice(val kind: NoticeKind?, val label: String, val path: String, val icon: ImageVector) {
    Replies(NoticeKind.Replies, "回复我的", "reply", Icons.AutoMirrored.Filled.Reply),
    Mentions(NoticeKind.Mentions, "提到我", "at", Icons.Filled.AlternateEmail),
    Likes(NoticeKind.Likes, "收到的赞", "love", Icons.Filled.ThumbUp),
    System(null, "系统通知", "system", Icons.Filled.Notifications);

    fun count(counts: MessageCounts?): Int = when (this) {
        Replies -> counts?.replies
        Mentions -> counts?.mentions
        Likes -> counts?.likes
        System -> counts?.system
    } ?: 0

    companion object {
        fun forKind(kind: NoticeKind) = entries.first { it.kind == kind }
    }
}

@Composable
internal fun ConfirmNoticeLink(destination: BrowserNotice, dismiss: () -> Unit) {
    ExternalLinkDialog("消息中心 · ${destination.label}", "https://message.bilibili.com/#/${destination.path}", dismiss)
}

@Composable
internal fun NoticeCategories(
    counts: MessageCounts?,
    compact: Boolean,
    onNotice: (NoticeKind) -> Unit,
    onSystem: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = if (compact) 10.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BrowserNotice.entries.chunked(if (compact) 4 else 2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 10.dp)) {
                row.forEach { entry ->
                    val interaction = remember { MutableInteractionSource() }
                    val unread = entry.count(counts)
                    val label = @Composable {
                        Text(
                            entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    val badge = @Composable {
                        if (unread > 0) BiliBadge(
                            text = if (unread > 99) "99+" else unread.toString(),
                            tone = BiliBadgeTone.Accent, style = BiliBadgeStyle.Solid,
                        )
                    }
                    val modifier = Modifier.weight(1f)
                        .aliMaterial(if (unread > 0) AliMaterial.Accent else AliMaterial.Inset, MaterialTheme.shapes.medium)
                        .aliControlFeedback(interaction)
                        .clickable(interaction, indication = null, role = Role.Button) {
                            if (entry.kind != null) onNotice(entry.kind) else onSystem()
                        }
                    if (compact) {
                        Column(modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(30.dp)) {
                                Icon(entry.icon, null, Modifier.size(22.dp).align(Alignment.Center), tint = colors.primary)
                                Box(Modifier.align(Alignment.TopEnd)) { badge() }
                            }
                            label()
                        }
                    } else {
                        Row(
                            modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(36.dp).background(colors.surface, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(entry.icon, null, Modifier.size(20.dp), tint = colors.primary)
                            }
                            Box(Modifier.weight(1f)) { label() }
                            badge()
                            if (unread == 0 || entry.kind == null) Icon(
                                if (entry.kind == null) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.ChevronRight, null,
                                Modifier.size(17.dp), tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MessageOverview(
    vm: InboxViewModel,
    state: LazyListState,
    categories: @Composable () -> Unit,
    onOpen: (MsgSession) -> Unit,
    onOpenLink: (UrlHit) -> Unit,
) {
    val sessions = vm.conversations
    val unread = sessions.filter { it.unread > 0 }
    val drafts = sessions.filter { it.talkerId in vm.drafts }
    val shares = remember(sessions) {
        sessions.mapNotNull { session ->
            val link = session.sharedVideo?.let { UrlHit.Video(it.bvid) } ?: session.preview.messageLink()
            link?.let { session to it }
        }.distinctBy { it.second }.take(6)
    }
    LazyColumn(
        state = state, modifier = Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
        contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { BiliSectionHeader("互动通知") }
        item { categories() }
        item { BiliSectionHeader("发起私信", modifier = Modifier.padding(top = 10.dp)) }
        item { NewConversation(vm, onOpen) }
        if (unread.isNotEmpty()) {
            item {
                BiliSectionHeader(
                    "${unread.size} 个会话有新消息", action = "查看最早未读",
                    modifier = Modifier.padding(top = 8.dp), onAction = { onOpen(unread.last()) },
                )
            }
        } else if (!vm.inbox.loading && vm.inbox.error == null && drafts.isEmpty() && shares.isEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.DoneAll, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        if (sessions.isEmpty()) "暂无私信" else "当前列表没有未读私信",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (drafts.isNotEmpty()) {
            item { BiliSectionHeader("继续编辑", modifier = Modifier.padding(top = 8.dp)) }
            items(drafts, key = { it.talkerId }) { session ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(session.face, session.name, 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(session.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text(vm.drafts[session.talkerId].orEmpty(), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton({ onOpen(session) }) { Text("继续写") }
                }
            }
        }
        if (shares.isNotEmpty()) {
            item { BiliSectionHeader("最近分享", modifier = Modifier.padding(top = 10.dp)) }
            items(shares) { (session, hit) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val cover = session.sharedVideo?.cover.orEmpty()
                    if (cover.isNotBlank()) {
                        AsyncImage(
                            model = cdnThumb(cover, 176, 100), contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(88.dp, 50.dp).clip(MaterialTheme.shapes.small),
                        )
                    } else Avatar(session.face, session.name, 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(session.preview, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text(session.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton({ onOpenLink(hit) }) { Text(hit.actionLabel) }
                }
            }
        }
    }
}

@Composable
internal fun NoticeList(
    kind: NoticeKind,
    pager: MessagePager<InteractionNotice>,
    dock: Dp,
    onBack: () -> Unit,
    onOpenLink: (UrlHit) -> Unit,
    onWeb: () -> Unit,
    onRefresh: () -> Unit,
) {
    val title = BrowserNotice.forKind(kind).label
    val state = rememberLazyListState()
    Column(Modifier.fillMaxSize().padding(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AliStageIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回消息概览", onBack)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AliStageIconButton(Icons.AutoMirrored.Filled.OpenInNew, "在浏览器打开$title", onWeb)
        }
        LoadBox(pager.loading, pager.error, pager.items.isEmpty(), "暂无相关通知", onRefresh) {
            LazyColumn(
                state = state, modifier = Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
                contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 8.dp, bottom = dock + 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(pager.items, key = { it.id }) { notice ->
                    val hit = remember(notice) { notice.url.messageLink() }
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        Modifier.fillMaxWidth().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
                            .aliControlFeedback(interaction)
                            .clickable(interaction, indication = null, role = Role.Button, enabled = hit != null) {
                                hit?.let(onOpenLink)
                            }.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val avatarInteraction = remember { MutableInteractionSource() }
                        Box(
                            Modifier.clip(CircleShape).aliControlFeedback(avatarInteraction)
                                .clickable(avatarInteraction, indication = null, role = Role.Button, enabled = notice.actorId > 0, onClickLabel = "查看个人空间") {
                                    onOpenLink(UrlHit.Space(notice.actorId))
                                },
                        ) { Avatar(notice.face, notice.actor, 38.dp) }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(notice.actor, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                Text(formatRelativeTime(notice.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (notice.text.isNotBlank()) Text(notice.text, style = MaterialTheme.typography.bodyMedium)
                            if (notice.context.isNotBlank()) Text(
                                notice.context, Modifier.fillMaxWidth().aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.small).padding(10.dp),
                                maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hit != null) Text(hit.actionLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (pager.error != null) item { BiliPaginationFooter(pager.loading, pager.error, onRefresh, retryLabel = "刷新通知") }
                if (pager.next != null) item { BiliPaginationFooter(pager.paging, pager.pageError, pager::more) }
            }
        }
    }
}
