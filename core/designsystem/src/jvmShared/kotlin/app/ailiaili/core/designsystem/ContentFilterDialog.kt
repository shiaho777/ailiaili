package app.ailiaili.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
fun rememberContentFilterEditor(): () -> Unit {
    var open by remember { mutableStateOf(false) }
    if (open) ContentFilterDialog(onDismiss = { open = false })
    return remember { { open = true } }
}

@Composable
private fun ContentFilterDialog(onDismiss: () -> Unit) {
    val session by AppGraph.repo.session.collectAsState()
    key(session.dedeUserId, session.loggedIn) {
        FilterEditor(session.loggedIn, onDismiss)
    }
}

@Composable
private fun FilterEditor(loggedIn: Boolean, onDismiss: () -> Unit) {
    val draft = remember { mutableStateOf(ContentFilter.rules) }
    var include by remember {
        mutableStateOf(draft.value.includedCount > 0 || draft.value.blockedCount == 0)
    }
    val importing = remember { mutableStateOf(false) }
    AliStageDialog(
        onDismissRequest = onDismiss,
        title = { Text("内容筛选") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AliStageTabs(listOf("只看", "屏蔽"), if (include) 0 else 1, { include = it == 0 }, Modifier.fillMaxWidth())
                Text("两组条件同时生效，屏蔽优先。", style = MaterialTheme.typography.bodyMedium)
                RuleFields(draft, importing, include, loggedIn, AppGraph.repo, 460.dp)
            }
        },
        confirmButton = {
            FilterAction("应用", enabled = !importing.value && draft.value != ContentFilter.rules, emphasized = true, onClick = {
                ContentFilter.applyRules(draft.value)
                onDismiss()
            })
        },
        dismissButton = { FilterAction("取消", onClick = onDismiss) },
    )
}

@Composable
fun InlineContentFilters(
    candidates: List<VideoItem>,
    repo: BiliRepository,
    onApplied: () -> Unit,
    toolbar: @Composable (rules: @Composable () -> Unit) -> Unit,
) {
    val session by repo.session.collectAsState()
    val saved = ContentFilter.rules
    key(session.accountKey) {
        var include by remember(saved) { mutableStateOf<Boolean?>(null) }
        val draft = remember(saved) { mutableStateOf(saved) }
        val importing = remember(saved) { mutableStateOf(false) }
        val current = draft.value
        val editing = include
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            toolbar {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (positive in listOf(true, false)) {
                        val count = if (positive) current.includedCount else current.blockedCount
                        val label = if (positive) "只看" else "屏蔽"
                        BiliFilterChip(
                            selected = editing == positive,
                            onClick = { include = if (editing == positive && current == saved && !importing.value) null else positive },
                            label = { Text(if (count == 0) label else "$label $count", maxLines = 1) },
                        )
                    }
                }
            }
            if (editing != null) {
                val matches = remember(current, candidates) { candidates.count(current::allows) }
                Column(
                    Modifier.fillMaxWidth().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RuleFields(
                        draft, importing, editing, session.loggedIn, repo,
                        maxHeight = (LocalWindowSize.current.height * .33f).coerceIn(116.dp, 238.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "本页预览 $matches / ${candidates.size}", Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilterAction(if (current == saved) "收起" else "取消", {
                            draft.value = saved
                            include = null
                            importing.value = false
                        })
                        FilterAction("应用到全局", {
                            ContentFilter.applyRules(current, repo)
                            onApplied()
                        }, enabled = !importing.value && current != saved, emphasized = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleFields(
    values: MutableState<ContentRules>,
    busy: MutableState<Boolean>,
    include: Boolean,
    loggedIn: Boolean,
    repo: BiliRepository,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    var draft by values
    var importing by busy
    var showUps by remember { mutableStateOf(false) }
    var showTitles by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val state = key(include) { rememberLazyListState() }
    LazyColumn(
        modifier.fillMaxWidth().heightIn(max = maxHeight).smoothWheelScroll(state, LocalWheelSpeed.current),
        state = state,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = if (include) "include-keywords" else "block-keywords") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (include) "用空格或逗号分词。两栏都填时需各命中一个词，屏蔽优先。"
                    else "用空格或逗号分词。标题或 UP 主命中任意一个词就隐藏。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val title: @Composable (Modifier) -> Unit = { modifier ->
                    FilterField(
                        modifier = modifier,
                        value = if (include) draft.includeTitle else draft.title,
                        onValueChange = { draft = if (include) draft.copy(includeTitle = it) else draft.copy(title = it) },
                        label = "标题关键词", prefix = "标题",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                }
                val creator: @Composable (Modifier) -> Unit = { modifier ->
                    FilterField(
                        modifier = modifier,
                        value = if (include) draft.includeUp else draft.up,
                        onValueChange = { draft = if (include) draft.copy(includeUp = it) else draft.copy(up = it) },
                        label = "UP 主名称关键词", prefix = "UP 主",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    )
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 500.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            title(Modifier.weight(1f))
                            creator(Modifier.weight(1f))
                        }
                    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        title(Modifier)
                        creator(Modifier)
                    }
                }
            }
        }
        if (!include && draft.blockedUps.isNotEmpty()) {
            item(key = "authors") {
                RuleSection("已屏蔽的 UP 主", draft.blockedUps.size, showUps) { showUps = !showUps }
            }
            if (showUps) items(draft.blockedUps) { rule ->
                RuleRow(rule.name.ifBlank { "UID ${rule.mid}" }) {
                    draft = draft.copy(blockedUps = draft.blockedUps - rule)
                }
            }
        }
        if (!include && draft.blockedTitles.isNotEmpty()) {
            item(key = "titles") {
                RuleSection("已屏蔽的标题", draft.blockedTitles.size, showTitles) { showTitles = !showTitles }
            }
            if (showTitles) items(draft.blockedTitles, key = { "title-$it" }) { title ->
                RuleRow(title) { draft = draft.copy(blockedTitles = draft.blockedTitles - title) }
            }
        }
        if (!include && loggedIn) item(key = "import") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterAction(if (importing) "正在导入…" else "导入 B 站黑名单", enabled = !importing, onClick = {
                    importing = true
                    importMessage = null
                    scope.launch {
                        val result = repo.blockedUsers()
                        ensureActive()
                        result.onSuccess { incoming ->
                            val updated = draft.withImportedUps(incoming)
                            val count = updated.blockedUps.size - draft.blockedUps.size
                            draft = updated
                            importMessage = when {
                                count > 0 -> "已添加 $count 位 UP 主，应用后生效"
                                updated.blockedUps.size >= 200 -> "已达到 200 位 UP 主上限"
                                else -> "没有新的屏蔽项"
                            }
                        }.onFailure { importMessage = it.message ?: "导入失败，请重试" }
                        importing = false
                    }
                })
                importMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
        val cleared = if (include) draft.copy(includeTitle = "", includeUp = "")
            else draft.copy(title = "", up = "", blockedUps = emptyList(), blockedTitles = emptyList())
        if (draft != cleared) item(key = "clear") {
            FilterAction(
                if (include) "清空只看条件" else "清空屏蔽规则",
                enabled = !importing,
                tone = MaterialTheme.colorScheme.error,
                onClick = {
                    draft = cleared
                    importMessage = null
                },
            )
        }
    }
}

@Composable
private fun FilterField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    prefix: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "filter-field-focus",
    )
    val shape = MaterialTheme.shapes.small
    Box(
        modifier.fillMaxWidth()
            .aliMaterial(AliMaterial.Inset, shape)
            .border(1.5.dp, colors.primary.copy(alpha = .6f * focus), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interaction,
            decorationBox = { inner ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(prefix, style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                "输入关键词",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                }
            },
        )
    }
}

@Composable
private fun FilterAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    tone: Color = MaterialTheme.colorScheme.onSurface,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink = if (emphasized) colors.onPrimaryContainer else tone
    Box(
        Modifier.heightIn(min = 42.dp)
            .clip(MaterialTheme.shapes.small)
            .then(if (emphasized) Modifier.background(colors.primaryContainer) else Modifier)
            .aliControlFeedback(interaction)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = ink.copy(alpha = if (enabled) 1f else .38f),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

@Composable
private fun RuleSection(title: String, count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "rule-section-chevron",
    )
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction, leadingMark = true)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("$title · $count", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        Icon(
            Icons.Filled.ExpandMore,
            if (expanded) "收起" else "展开",
            Modifier.size(20.dp).graphicsLayer { rotationZ = rotation },
            tint = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun RuleRow(label: String, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        AliStageIconButton(Icons.Filled.Close, "移除屏蔽：$label", onRemove)
    }
}
