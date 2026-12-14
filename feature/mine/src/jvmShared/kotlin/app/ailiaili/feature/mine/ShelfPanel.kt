package app.ailiaili.feature.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import coil3.compose.AsyncImage
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch

@Composable
internal fun ShelfPanel(
    shelf: MineShelf, status: ProfileState, action: (MineAction) -> Unit, refresh: () -> Unit,
    onResume: (ResumePlayback) -> Unit, onLocal: (CacheEntry) -> Unit, onFolder: (FavFolder) -> Unit,
    onCreate: () -> Unit, onPin: (Long, Boolean) -> Unit, onEdit: (TimeNote) -> Unit,
    loading: Set<ShelfType>, failed: Set<ShelfType>, creator: ShelfCreator?, clearCreator: () -> Unit,
    onPickCreator: (() -> Unit)?, onProfile: (() -> Unit)?, searching: Boolean, search: (Boolean) -> Unit,
    mobileExtras: (@Composable (ShelfType) -> Unit)?,
) {
    val tabs = if (creator == null) ShelfType.entries else listOf(ShelfType.Video, ShelfType.Notes)
    var chosen by rememberSaveable { mutableStateOf<ShelfType?>(null) }
    var filter by rememberSaveable(creator?.key) { mutableStateOf(VideoFilter.All) }
    var query by rememberSaveable { mutableStateOf("") }
    val guest = status == ProfileState.Guest || status == ProfileState.Expired
    val tab = chosen?.takeIf { it in tabs } ?: if (shelf.videos.isEmpty() && shelf.folders.isNotEmpty()) ShelfType.Folder else ShelfType.Video
    val result = remember(shelf, creator?.key, query, filter) { shelf.results(creator?.key, query, filter) }
    val filtered = query.isNotBlank()
    val stateHolder = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val stateKey = when {
        filtered -> "search"
        tab == ShelfType.Video -> "videos-$filter"
        else -> tab.name
    }
    val general = rememberShelfScroll(tab, filter, filtered)
    val list = if (creator == null) general else key(creator.key) { rememberShelfScroll(tab, filter, filtered) }
    LaunchedEffect(query) { if (filtered) list.scrollToItem(0) }
    val canReturn by remember(list) { derivedStateOf { list.canScrollBackward && list.firstVisibleItemIndex > 0 } }
    val top = { scope.launch { list.scrollToItem(0) }; Unit }
    val sections = if (!filtered) listOf(tab) else tabs.filter { result.size(it) > 0 || it in failed || it in loading }
    AliStagePanel(Modifier.fillMaxSize().testTag("mine-shelf"), PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        if (searching) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BiliSearchField(query, { query = it }, null, "搜索视频、笔记或收藏夹",
                    Modifier.weight(1f), autoFocus = true, accessibilityLabel = "搜索我的资料库")
                TextButton(onClick = { search(false); query = "" }) { Text("取消") }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("我的资料库", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (canReturn && onProfile == null) AliStageIconButton(Icons.Filled.VerticalAlignTop, "回到资料库顶部", top)
                if (onProfile != null) AliStageIconButton(Icons.Filled.AccountCircle, "查看账号资料", onProfile)
                if (onPickCreator != null) AliStageIconButton(Icons.Filled.PeopleOutline, "按 UP 主回看", onPickCreator)
                if (tab == ShelfType.Folder && !guest) AliStageIconButton(Icons.Filled.CreateNewFolder, "新建收藏夹", onCreate)
                BiliHeaderAction(Icons.Filled.Search, "搜索资料库", { search(true) },
                    showLabel = LocalWindowForm.current.useRail && onPickCreator == null)
            }
        }
        if (creator != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("只看  ${creator.name}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                AliStageIconButton(Icons.Filled.Close, "取消 UP 主筛选", clearCreator)
            }
        }
        if (!filtered) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                val counts = maxWidth >= 375.dp
                AliStageTabs(tabs.map { if (counts && result.size(it) > 0) "${it.label} ${result.size(it)}" else it.label },
                    tabs.indexOf(tab), { if (tab == tabs[it]) top(); chosen = tabs[it] }, Modifier.fillMaxWidth())
            }
            if (tab == ShelfType.Video && shelf.videos.isNotEmpty()) {
                VideoFilters(filter) { filter = it }
            }
        }
        AliTabContent(stateKey, Modifier.weight(1f)) { target ->
            stateHolder.SaveableStateProvider(target) {
                var expanded by rememberSaveable(creator?.key, query) { mutableStateOf<String?>(null) }
                MineList(list, "mine-list") {
                    if (mobileExtras != null && !filtered && tab != ShelfType.Folder) item("extras") { mobileExtras(tab) }
                    if (sections.isEmpty()) item {
                        ShelfHint("没找到相关内容", "试试标题、UP 主、BV 号或笔记里的词。", "清除搜索") { query = "" }
                    }
                    sections.forEach { type ->
                        val count = result.size(type)
                        if (filtered) item("section:$type") {
                            Text("${type.label} · $count", Modifier.padding(start = 6.dp, top = 12.dp, bottom = 6.dp),
                                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        val source = if (type == ShelfType.Video) "离线视频" else type.label
                        if (type in loading && count == 0) item("loading:$type") {
                            BiliLoadingState(Modifier.fillMaxWidth().padding(12.dp), label = "正在读取$source…")
                        } else if (type in failed && type !in loading) item("error:$type") {
                            TextButton(onClick = refresh) { Text("${source}加载失败，点此重试") }
                        } else if (count == 0 && !filtered) item("empty:$type") {
                            when (type) {
                                ShelfType.Video -> if (filter != VideoFilter.All) {
                                    ShelfHint("没有符合条件的视频", "可以换一个筛选条件。", "查看全部视频") { filter = VideoFilter.All }
                                } else ShelfHint("还没有视频", "在本机续看、记笔记或下载的视频都会出现在这里。", "去首页看看") { action(MineAction.Home) }
                                ShelfType.Notes -> ShelfHint("还没有时间笔记", "点视频标题旁的书签，保存想回看的片段。", "查看视频") { chosen = ShelfType.Video }
                                ShelfType.Folder -> if (guest) ShelfHint("登录后查看收藏夹", "常用收藏夹可以置顶在这里。", "登录") { action(MineAction.Login) }
                                    else ShelfHint("还没有收藏夹", "把同一主题的视频收在一起。", "新建收藏夹", onCreate)
                            }
                        }
                        when (type) {
                            ShelfType.Video -> {
                                fun videos(rows: List<ShelfVideo>) {
                                    items(rows, key = { "video:${it.key}" }, contentType = { "video" }) { video ->
                                        val open = expanded == video.key
                                        LibraryVideo(video, open, filter == VideoFilter.Saved && !filtered, onResume, onLocal) {
                                            expanded = if (open) null else video.key
                                        }
                                    }
                                }
                                val rows = result.videos
                                val index = if (expanded == null) -1 else rows.indexOfFirst { it.key == expanded }
                                if (index < 0) videos(rows) else {
                                    videos(rows.subList(0, index + 1))
                                    noteRows(rows[index].notes, "inline", onResume, onEdit)
                                    videos(rows.subList(index + 1, rows.size))
                                }
                            }
                            ShelfType.Notes -> result.groups.forEach { group ->
                                item("group:${group.first().playback.mediaKey}", contentType = "noteHeader") { NoteHeader(group) }
                                noteRows(group, "timeline", onResume, onEdit)
                            }
                            ShelfType.Folder -> items(result.folders, key = { "folder:${it.id}" }, contentType = { "folder" }) { folder ->
                                FolderRow(folder, folder.id in shelf.pins, { onFolder(folder) }, onPin)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberShelfScroll(tab: ShelfType, filter: VideoFilter, filtered: Boolean): LazyListState {
    val search = rememberLazyListState()
    val notes = rememberLazyListState()
    val folders = rememberLazyListState()
    val videos = VideoFilter.entries.map { rememberLazyListState() }
    if (filtered) return search
    return when (tab) {
        ShelfType.Notes -> notes
        ShelfType.Folder -> folders
        ShelfType.Video -> videos[filter.ordinal]
    }
}

@Composable
private fun VideoFilters(filter: VideoFilter, select: (VideoFilter) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp)) {
        if (maxWidth >= 425.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoFilter.entries.forEach { option ->
                    BiliFilterChip(filter == option, { select(option) }, { Text(option.label) })
                }
            }
        } else {
            var expanded by remember { mutableStateOf(false) }
            Box {
                BiliAssistChip(filter.label, { expanded = true }, leadingIcon = {
                    Icon(Icons.Filled.Tune, "筛选视频", Modifier.size(16.dp))
                })
                AliStageMenu(expanded, { expanded = false }) {
                    VideoFilter.entries.forEach { option ->
                        AliStageMenuOption(option.label, option == filter) { select(option); expanded = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryVideo(
    video: ShelfVideo, expanded: Boolean, preferOffline: Boolean, play: (ResumePlayback) -> Unit, local: (CacheEntry) -> Unit, toggle: () -> Unit,
) {
    val mark = video.resume
    val cache = video.cache
    val colors = MaterialTheme.colorScheme
    val duration = mark?.durationMs ?: cache?.durationMs ?: 0L
    val secondary = listOf(video.author, video.part).filter { it.isNotBlank() && it != video.title }.joinToString(" · ")
    val narrow = LocalWindowForm.current.widthClass == WidthClass.Compact
    VideoListRow(
        title = video.title, cover = video.cover, coverWidth = if (narrow) 78.dp else 112.dp, coverPlaceholder = false,
        videoActions = false, badge = if (duration > 0) formatClock(duration) else "",
        coverProgress = if (mark != null && duration > 0) mark.positionMs.toFloat() / duration else null,
        onClick = {
            when {
                cache != null && preferOffline -> local(cache)
                mark != null -> play(mark)
                cache != null -> local(cache)
                else -> play(video.notes.first().playback)
            }
        },
        meta = {
            Detail(secondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (mark != null) Text(
                    if (video.remaining > 0) "还剩 ${formatClock(video.remaining)}" else "看到 ${formatClock(mark.positionMs)}",
                    Modifier.padding(vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = colors.primary,
                )
                if (video.notes.isNotEmpty()) {
                    Row(Modifier.clip(MaterialTheme.shapes.small).background(colors.primaryContainer)
                        .mineButton(if (expanded) "收起笔记" else "展开笔记", toggle).padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${video.notes.size} 条笔记", style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
                        Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null,
                            Modifier.size(16.dp), tint = colors.onPrimaryContainer)
                    }
                }
                if (cache != null) {
                    Row(Modifier.clip(MaterialTheme.shapes.small).mineButton("播放离线版本") { local(cache) }
                        .padding(horizontal = 3.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Filled.OfflinePin, null, Modifier.size(15.dp), tint = colors.primary)
                        Text("离线播放", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    }
                }
            }
        },
        trailing = {
            if (!narrow) Icon(Icons.Filled.PlayCircle, null, tint = colors.primary)
        },
    )
}

@Composable
private fun NoteHeader(group: List<TimeNote>) {
    val clipboard = LocalClipboardManager.current
    val mark = group.first().playback
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium)
        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(mark.video.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Detail(listOf(mark.partLabel, mark.video.author).filter(String::isNotBlank).joinToString(" · "))
        }
        AliStageIconButton(Icons.Filled.ContentCopy, "复制本组 ${group.size} 条笔记", {
            clipboard.setText(AnnotatedString(group.outline()))
            QuickActions.showToast("已复制 ${group.size} 条笔记和时间点")
        })
    }
}

private fun LazyListScope.noteRows(
    notes: List<TimeNote>, prefix: String, play: (ResumePlayback) -> Unit, edit: (TimeNote) -> Unit,
) {
    items(notes, key = { "$prefix:${it.id}" }, contentType = { "note" }) { note ->
        val time = formatClock(note.playback.positionMs)
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).mineButton("跳转到 $time") { play(note.playback) }
            .padding(start = 12.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(time, Modifier.aliMaterial(AliMaterial.Accent, MaterialTheme.shapes.small).padding(6.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelMedium)
            Text(note.text.ifBlank { "时间标记" }, Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium)
            AliStageIconButton(Icons.Filled.Edit, "编辑 $time 的笔记", { edit(note) })
        }
    }
}

@Composable
private fun ShelfHint(title: String, message: String, label: String, click: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = click) { Text(label) }
    }
}

@Composable
private fun Detail(text: String) {
    if (text.isNotBlank()) Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FolderRow(folder: FavFolder, pinned: Boolean, open: () -> Unit, pin: (Long, Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).mineButton("打开收藏夹", open).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(70.dp, 51.dp).clip(MaterialTheme.shapes.small).background(colors.primaryContainer),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Folder, null, tint = colors.onPrimaryContainer)
            if (folder.cover.isNotBlank()) AsyncImage(cdnThumb(folder.cover, 180, 128), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(folder.title.ifBlank { "收藏夹" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Detail("${folder.count} 个视频" + if (folder.privateFolder) " · 私密" else "")
        }
        AliStageIconButton(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
            (if (pinned) "取消置顶" else "置顶") + folder.title, { pin(folder.id, !pinned) }, selected = pinned)
    }
}

@Composable
internal fun NoteReview(notes: List<TimeNote>, open: (ResumePlayback) -> Unit) {
    if (notes.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val day = remember { localDateTimeParts(epochMs() / 1000) }
    val offset = day.year * 372 + day.month * 31 + day.day
    var step by rememberSaveable { mutableIntStateOf(0) }
    val note = notes[(offset + step) % notes.size]
    val mark = note.playback
    AliStagePanel(Modifier.fillMaxWidth(), PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
        BiliSectionHeader("笔记回顾", if (notes.size > 1) "换一条" else null) { step = (step + 1) % notes.size }
        AliTabContent(note.id) {
            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).mineButton("回到笔记时间点") { open(mark) }
                .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (note.text.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(3.dp, 20.dp).background(colors.primary, MaterialTheme.shapes.small))
                        Text(note.text, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(listOf(mark.video.title, mark.partLabel).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.PlayCircle, null, Modifier.size(19.dp), tint = colors.primary)
                    Text("从 ${formatClock(mark.positionMs)} 播放", color = colors.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
