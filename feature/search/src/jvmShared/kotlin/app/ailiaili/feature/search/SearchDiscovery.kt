package app.ailiaili.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.PinnedSearch
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.formatClock

internal enum class SearchSuggestionSource { Recent, Trending, Link, Pinned }

internal data class SearchSuggestion(val value: String, val label: String, val source: SearchSuggestionSource, val pin: PinnedSearch? = null)

internal fun searchSuggestions(draft: String, recent: List<String>, hot: List<String>, pins: List<PinnedSearch> = emptyList()): List<SearchSuggestion> {
    val query = draft.trim()
    if (query.isEmpty()) return emptyList()
    val candidates = pins.map { SearchSuggestion(it.keyword, it.keyword, SearchSuggestionSource.Pinned, it) } +
        recent.map { SearchSuggestion(it, it, SearchSuggestionSource.Recent) } +
        hot.map { SearchSuggestion(it, it, SearchSuggestionSource.Trending) }
    return candidates.asSequence()
        .filter { it.value.contains(query, ignoreCase = true) && (it.pin != null || !it.value.equals(query, ignoreCase = true)) }
        .distinctBy { it.value.lowercase() }
        .sortedBy { !it.value.startsWith(query, ignoreCase = true) }
        .take(5)
        .toList()
}

internal fun linkSuggestion(raw: String, hit: UrlHit): SearchSuggestion? {
    val label = when (hit) {
        is UrlHit.Video -> listOfNotNull(
            "打开视频",
            hit.page?.let { "第 $it P" },
            hit.positionMs?.let(::formatClock),
        ).joinToString(" · ")
        is UrlHit.ShortLink -> "打开 B 站短链接"
        is UrlHit.Live -> "打开直播间"
        is UrlHit.Space -> "打开 UP 主空间"
        is UrlHit.Post -> "打开动态"
        is UrlHit.Keyword -> return null
    }
    return SearchSuggestion(raw, label, SearchSuggestionSource.Link)
}

internal val ContentKind.searchLabel get() = when (this) {
    ContentKind.Video -> "视频"
    ContentKind.Live -> "直播"
    ContentKind.User -> "用户"
    ContentKind.Bangumi -> "番剧"
}

@Composable
internal fun SearchDiscovery(
    history: List<String>, trends: SearchTrends, pins: List<PinnedSearch>,
    kind: ContentKind, order: SearchOrder, recording: Boolean, onRecording: (Boolean) -> Unit,
    onSearch: (String) -> Unit, onFill: (String) -> Unit, onRemove: (Set<String>) -> Unit,
    openPin: (PinnedSearch) -> Unit, setPinned: (PinnedSearch, Boolean) -> Unit, refresh: () -> Unit,
) {
    var managing by remember(history) { mutableStateOf(false) }
    var selected by remember(history) { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var allPins by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    fun finish() {
        managing = false
        selected = emptySet()
        confirm = false
    }
    fun remove() {
        onRemove(selected)
        finish()
    }
    if (confirm) AliStageDialog(
        onDismissRequest = { confirm = false },
        title = { Text("清空最近搜索？") },
        text = { Text("会删除本机的 ${selected.size} 条最近搜索。常用搜索不受影响。") },
        dismissButton = { TextButton({ confirm = false }) { Text("取消") } },
        confirmButton = { TextButton(::remove) { Text("清空", color = colors.error) } },
    )
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 720.dp && maxHeight >= 240.dp
        val personal: @Composable (Modifier) -> Unit = { modifier ->
            DiscoveryPanel(modifier, wide, header = {
                if (managing) {
                    TextButton({ selected = if (selected.size == history.size) emptySet() else history.toSet() }) {
                        Text(if (selected.size == history.size) "取消全选" else "全选")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton({ if (selected.size == history.size) confirm = true else remove() }, enabled = selected.isNotEmpty()) {
                        Text(if (selected.isEmpty()) "删除" else "删除 ${selected.size} 条",
                            color = if (selected.isEmpty()) colors.onSurfaceVariant else colors.error)
                    }
                    TextButton(::finish) { Text("完成") }
                } else {
                    PanelTitle(Icons.Filled.History, "最近搜索")
                    Spacer(Modifier.weight(1f))
                    BiliFilterChip(!recording, { onRecording(!recording) }, { Text("不记录") },
                        leadingIcon = if (!recording) ({ Icon(Icons.Filled.Check, null, Modifier.size(15.dp)) }) else null)
                    if (history.isNotEmpty()) TextButton({ managing = true }) { Text("管理") }
                }
            }) {
                if (pins.isNotEmpty() && !managing) {
                    Row(Modifier.fillMaxWidth().padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("常用搜索", style = MaterialTheme.typography.labelLarge, color = colors.primary,
                            modifier = Modifier.weight(1f))
                        if (pins.size > 3) TextButton({ allPins = !allPins }) {
                            Text(if (allPins) "收起" else "全部 ${pins.size} 条")
                        }
                    }
                    (if (allPins) pins else pins.take(3)).forEach { pin ->
                        val detail = if (pin.kind == ContentKind.Video) "${pin.kind.searchLabel} · ${pin.toQuery().order.label}" else pin.kind.searchLabel
                        SearchRow(pin.keyword, { openPin(pin) }, icon = Icons.Filled.PushPin, detail = detail) {
                            AliStageIconButton(Icons.Filled.Close, "取消固定：${pin.keyword} · $detail", { setPinned(pin, false) }, iconSize = 17.dp)
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = colors.outlineVariant.copy(alpha = .4f))
                }
                if (history.isEmpty()) Text(if (recording) "搜索过的关键词会出现在这里" else "本次搜索不写入本机历史",
                    Modifier.padding(14.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                val visible = if (wide || expanded || managing) history else history.take(4)
                visible.forEach { word ->
                    key(word) {
                        if (managing) {
                            SearchRow(word, { selected = if (word in selected) selected - word else selected + word },
                                checked = word in selected)
                        } else {
                            val pin = PinnedSearch(word, kind, if (kind == ContentKind.Video) order.value else SearchOrder.Relevance.value)
                            val pinned = pin in pins
                            SearchRow(word, { onSearch(word) }, icon = Icons.Filled.History) {
                                AliStageIconButton(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    if (pinned) "取消固定：$word" else "固定搜索：$word",
                                    { setPinned(pin, !pinned) }, selected = pinned, iconSize = 17.dp)
                                FillButton(word, onFill)
                            }
                        }
                    }
                }
                if (!wide && history.size > 4 && !managing) TextButton({ expanded = !expanded }, Modifier.fillMaxWidth()) {
                    Text(if (expanded) "收起" else "显示全部 ${history.size} 条")
                }
            }
        }
        val trending: @Composable (Modifier) -> Unit = { modifier ->
            DiscoveryPanel(modifier, wide, header = {
                PanelTitle(Icons.AutoMirrored.Filled.TrendingUp, "热搜")
                Spacer(Modifier.weight(1f))
                if (trends.loading) BiliBusyIndicator(Modifier.padding(12.dp).size(18.dp))
                else BiliHeaderAction(Icons.Filled.Refresh, "刷新热搜", refresh, showLabel = true, tonal = false)
            }) {
                if (trends.failed) Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (trends.words.isEmpty()) "热搜加载失败" else "刷新失败，仍显示上次的热搜",
                        Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    TextButton(refresh) { Text("重试") }
                } else if (trends.words.isEmpty()) {
                    Text(if (trends.loading) "正在获取热搜…" else "暂无热搜", Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                trends.words.forEachIndexed { index, word ->
                    SearchRow(word, { onSearch(word) }, rank = index + 1) { FillButton(word, onFill) }
                }
            }
        }
        if (wide) Row(Modifier.fillMaxSize().padding(top = 6.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            personal(Modifier.weight(1f))
            trending(Modifier.weight(1f))
        } else {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxWidth().smoothWheelScroll(scroll, LocalWheelSpeed.current).verticalScroll(scroll)
                .padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                personal(Modifier.fillMaxWidth())
                trending(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DiscoveryPanel(
    modifier: Modifier, independent: Boolean, header: @Composable RowScope.() -> Unit, body: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    AliStagePanel(modifier, PaddingValues(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically, content = header)
        HorizontalDivider(Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
        Column(if (independent) Modifier.smoothWheelScroll(scroll, LocalWheelSpeed.current).verticalScroll(scroll) else Modifier,
            content = body)
    }
}

@Composable
private fun PanelTitle(icon: ImageVector, label: String) {
    Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
    Text(label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun FillButton(word: String, onFill: (String) -> Unit) {
    AliStageIconButton(Icons.Filled.NorthWest, "填入搜索框：$word", { onFill(word) }, iconSize = 17.dp)
}

@Composable
internal fun SearchSuggestionPanel(
    suggestions: List<SearchSuggestion>, selectedIndex: Int, onSelect: (SearchSuggestion) -> Unit,
    onFill: (String) -> Unit, query: String, modifier: Modifier,
) {
    val list = rememberLazyListState()
    LaunchedEffect(selectedIndex, suggestions) {
        if (selectedIndex < 0) list.scrollToItem(0)
        else {
            val layout = list.layoutInfo
            val visible = layout.visibleItemsInfo.any {
                it.index == selectedIndex && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!visible) list.scrollToItem(selectedIndex)
        }
    }
    LazyColumn(modifier.aliMaterial(AliMaterial.Floating, MaterialTheme.shapes.large, elevated = true)
        .smoothWheelScroll(list, LocalWheelSpeed.current).padding(6.dp), state = list) {
        itemsIndexed(suggestions) { index, suggestion ->
            SearchRow(suggestion.label, { onSelect(suggestion) }, highlighted = index == selectedIndex, query = query,
                icon = when (suggestion.source) {
                    SearchSuggestionSource.Recent -> Icons.Filled.History
                    SearchSuggestionSource.Trending -> Icons.AutoMirrored.Filled.TrendingUp
                    SearchSuggestionSource.Link -> Icons.Filled.Link
                    SearchSuggestionSource.Pinned -> Icons.Filled.PushPin
                },
                detail = suggestion.pin?.let { if (it.kind == ContentKind.Video) "${it.kind.searchLabel} · ${it.toQuery().order.label}" else it.kind.searchLabel }.orEmpty(),
            ) {
                if (suggestion.source != SearchSuggestionSource.Link) FillButton(suggestion.value, onFill)
            }
        }
    }
}

@Composable
private fun SearchRow(
    label: String, onSelect: () -> Unit, icon: ImageVector? = null, detail: String = "", rank: Int? = null,
    highlighted: Boolean = false, checked: Boolean? = null, query: String = "", actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val action = if (checked == null) Modifier.clickable(source, null, role = Role.Button, onClick = onSelect)
        else Modifier.toggleable(checked, source, null, role = Role.Checkbox) { onSelect() }
    val active = highlighted || checked == true
    val ink = if (active) colors.onPrimaryContainer else colors.onSurface
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 46.dp).clip(MaterialTheme.shapes.medium)
            .then(if (active) Modifier.background(colors.primaryContainer) else Modifier)
            .aliControlFeedback(source, leadingMark = true)
            .then(if (highlighted) Modifier.semantics { selected = true } else Modifier)
            .then(action).padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                checked != null -> Checkbox(checked, null, Modifier.size(24.dp))
                rank != null -> {
                    val top = rank <= 3
                    Box(Modifier.size(25.dp).then(if (top) Modifier.background(
                        if (rank == 1) colors.primary else colors.primaryContainer, MaterialTheme.shapes.small,
                    ) else Modifier), contentAlignment = Alignment.Center) {
                        Text(rank.toString(), color = when {
                            rank == 1 -> colors.onPrimary
                            top -> colors.onPrimaryContainer
                            else -> colors.onSurfaceVariant
                        }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                icon != null -> Icon(icon, null, Modifier.size(19.dp), tint = if (detail.isEmpty()) colors.onSurfaceVariant else colors.primary)
            }
            val match = label.indexOf(query.trim(), ignoreCase = true)
            Text(buildAnnotatedString {
                append(label)
                if (match >= 0 && query.isNotBlank()) addStyle(SpanStyle(fontWeight = FontWeight.Bold,
                    color = if (active) ink else colors.primary), match, match + query.trim().length)
            }, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.bodyMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        actions()
    }
}
