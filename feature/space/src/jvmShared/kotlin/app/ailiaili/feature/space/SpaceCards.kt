package app.ailiaili.feature.space

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import coil3.compose.AsyncImage

@Composable
private fun Modifier.action(label: String, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return biliPressScale(interaction, .98f).aliControlFeedback(interaction)
        .clickable(interaction, null, role = Role.Button, onClickLabel = label, onClick = onClick)
}

@Composable
private fun ExpandText(text: String, lines: Int) {
    if (text.isBlank()) return
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var clipped by remember(text) { mutableStateOf(false) }
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) Int.MAX_VALUE else lines,
        onTextLayout = { if (!expanded) clipped = it.hasVisualOverflow }, overflow = TextOverflow.Ellipsis)
    if (clipped || expanded) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起" else "展开全文") }
}

@Composable
internal fun Profile(
    vm: SpaceViewModel, self: Boolean, loggedIn: Boolean, login: () -> Unit, relations: (Boolean) -> Unit,
) {
    val info = vm.info
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    var preview by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (info == null) {
        if (vm.loading) BiliLoadingState(label = "正在加载资料")
        else BiliErrorState(vm.error ?: "资料加载失败", vm::refresh)
        return
    }
    if (preview) AvatarPreviewDialog(info.face, info.name, { preview = false }, QuickActions::showToast)
    if (confirm) AliStageDialog(
        onDismissRequest = { confirm = false },
        title = { Text("取消关注 ${info.name}？") },
        confirmButton = { TextButton({ confirm = false; if (vm.followed == true) vm.toggleFollow() }) { Text("取消关注") } },
        dismissButton = { TextButton({ confirm = false }) { Text("继续关注") } },
    )
    AliStagePanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val avatar = Modifier.size(if (LocalWindowForm.current.useRail) 66.dp else 50.dp).clip(CircleShape)
                .background(colors.surfaceContainerHigh)
            if (info.face.isBlank()) Icon(Icons.Filled.Person, null, avatar.padding(10.dp))
            else AsyncImage(cdnThumb(info.face, 180), "预览头像", avatar.action("预览头像") { preview = true },
                contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(info.name, Modifier.weight(1f, false), style = MaterialTheme.typography.titleLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (info.level > 0) BiliBadge("LV${info.level}")
                }
                Text("UID ${vm.mid}", Modifier.action("复制 UID") {
                    clipboard.setText(AnnotatedString(vm.mid.toString()))
                    QuickActions.showToast("已复制 UID")
                }.padding(vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            AliStageIconButton(Icons.Filled.Link, "复制空间链接", {
                clipboard.setText(AnnotatedString("https://space.bilibili.com/${vm.mid}"))
                QuickActions.showToast("已复制空间链接")
            })
            if (!self) {
                val followed = vm.followed
                BiliHeaderAction(
                    when (followed) {
                        true -> Icons.Filled.Check
                        null -> if (loggedIn) Icons.Filled.Refresh else Icons.Filled.Add
                        false -> Icons.Filled.Add
                    },
                    when {
                        !loggedIn -> "登录关注"
                        vm.checkingRelation -> "查询中"
                        followed == null -> "重试查询"
                        followed -> "已关注"
                        else -> "关注"
                    },
                    { if (!loggedIn) login() else if (followed == true) confirm = true else vm.toggleFollow() },
                    showLabel = LocalWindowForm.current.useRail || followed != null, enabled = !vm.followBusy && !vm.checkingRelation,
                )
            }
        }
        if (info.sign.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            ExpandText(info.sign, 2)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium).padding(vertical = 4.dp)) {
            MetricStat(formatCount(info.follower).ifBlank { "0" }, "粉丝", Modifier.weight(1f)) { relations(true) }
            MetricStat(formatCount(info.following).ifBlank { "0" }, "关注", Modifier.weight(1f)) { relations(false) }
            val total = vm.uploads.base.total.takeIf { it > 0 } ?: info.videoCount
            MetricStat(if (total > 0) formatCount(total) else if (vm.uploads.base.loading) "…" else "查看",
                "投稿", Modifier.weight(1f)) { vm.select(SpaceSection.Videos) }
        }
        vm.error?.let { BiliPaginationFooter(false, it, vm::refresh) }
    }
}

@Composable
internal fun ResumeRow(match: ResumePlayback, onVideo: (VideoItem) -> Unit) {
    VideoListRow(
        "继续观看 · ${match.video.title}", match.video.cover, { onVideo(match.video) }, panel = true,
        badge = formatClock(match.positionMs), coverWidth = 108.dp, aid = match.video.aid,
        coverProgress = match.positionMs.toFloat() / match.durationMs,
        meta = {
            val label = match.partLabel.takeIf(String::isNotBlank)?.let { "$it · " }.orEmpty()
            Text("${label}看到 ${formatClock(match.positionMs)} / ${formatClock(match.durationMs)}",
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

internal fun postAllowed(entry: DynamicEntry): Boolean {
    if (!ContentFilter.allowsCreator(entry.authorMid, entry.authorName)) return false
    if (entry.original?.let { !postAllowed(it) } == true) return false
    val text = listOfNotNull(entry.video?.title, entry.desc, entry.post?.title, entry.post?.text).joinToString(" ")
    return ContentFilter.allowsTitle(text) && entry.video?.let(ContentFilter::allows) != false
}

@Composable
internal fun PostCard(
    entry: DynamicEntry, onVideo: (VideoItem) -> Unit, onPost: (String) -> Unit, onAuthor: (VideoItem) -> Unit,
) {
    val post = entry.post
    val pictures = post?.pics.orEmpty()
    val clipboard = LocalClipboardManager.current
    var preview by remember(entry.id) { mutableStateOf<String?>(null) }
    preview?.let { url ->
        AvatarPreviewDialog(url, entry.authorName, { preview = null }, QuickActions::showToast, urls = pictures)
    }
    AliStagePanel(Modifier.fillMaxWidth().action("查看动态详情") { onPost(entry.id) }, PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiliBadge(if (entry.forwarded) "转发" else if (entry.video != null) "视频" else "图文")
            if (entry.pubTs > 0) Text(formatRelativeTime(entry.pubTs), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            AliStageIconButton(Icons.Filled.Link, "复制动态链接", {
                clipboard.setText(AnnotatedString("https://t.bilibili.com/${entry.id}"))
                QuickActions.showToast("已复制动态链接")
            })
            TextButton({ onPost(entry.id) }) { Text("查看动态") }
        }
        entry.original?.let { source ->
            TextButton({ onAuthor(VideoItem(author = source.authorName, ownerMid = source.authorMid)) }) {
                Text("转发自 ${source.authorName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!post?.title.isNullOrBlank()) Text(post.title, style = MaterialTheme.typography.titleMedium)
        ExpandText(listOfNotNull(entry.desc, entry.original?.desc, post?.text).filter(String::isNotBlank).distinct().joinToString("\n"), 4)
        entry.video?.let { VideoLine(it, onVideo) }
        if (pictures.isNotEmpty()) LazyRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(pictures) { index, url ->
                AsyncImage(cdnThumb(url, 420), "查看图片 ${index + 1} / ${pictures.size}",
                    Modifier.size(if (pictures.size == 1) 176.dp else 128.dp).clip(MaterialTheme.shapes.medium)
                        .action("预览图片") { preview = url }, contentScale = ContentScale.Crop)
            }
        }
        if (post != null) MetaRow(listOf(
            MetaSpec(Icons.Filled.ThumbUp, formatCount(post.likeCount).ifBlank { "0" }, if (post.liked) MetricTone.Like else MetricTone.Neutral),
            MetaSpec(Icons.Filled.ChatBubbleOutline, if (post.commentsClosed) "评论已关闭" else formatCount(post.commentCount).ifBlank { "0" }),
            MetaSpec(Icons.Filled.Share, formatCount(post.forwardCount).ifBlank { "0" }),
        ), Modifier.padding(top = 8.dp), maxItems = 3)
    }
}

@Composable
internal fun CollectionCard(item: SpaceCollection, onClick: () -> Unit) {
    val cover = item.cover.ifBlank { item.videos.firstOrNull()?.cover.orEmpty() }
    Column(Modifier.fillMaxWidth().action("打开${item.title}", onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            if (cover.isNotBlank()) AsyncImage(cdnThumb(cover, 640), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Filled.VideoLibrary, null, Modifier.align(Alignment.Center), tint = MaterialTheme.colorScheme.primary)
            BiliBadge("${if (item.series) "系列" else "合集"} · ${item.count} 个视频",
                Modifier.align(Alignment.BottomEnd).padding(6.dp), tone = BiliBadgeTone.Dark, style = BiliBadgeStyle.Solid)
        }
        Text(item.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun FolderRow(folder: FavFolder, compact: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
        .action("打开${folder.title}", onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(if (compact) 44.dp else 94.dp).height(54.dp).clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            if (folder.cover.isBlank()) Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
            else AsyncImage(cdnThumb(folder.cover, 220), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(folder.title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${folder.count} 个视频", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        if (!compact) Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun CollectionPreview(
    set: SpaceCollection, previews: List<VideoItem>, term: String,
    onVideo: (VideoItem) -> Unit, open: () -> Unit,
) {
    AliStagePanel {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.fillMaxWidth(.35f)) { CollectionCard(set, open) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BiliSectionHeader("选集预览", "查看全部", onAction = open)
                previews.sortedByDescending { term.isNotBlank() && it.spaceMatches(term) }.take(3).forEach { video ->
                    Row(Modifier.fillMaxWidth().action("播放${video.title}") { onVideo(video) }.padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(video.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(video.durationText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
