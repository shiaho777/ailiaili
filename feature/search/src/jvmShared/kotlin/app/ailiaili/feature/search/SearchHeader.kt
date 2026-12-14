package app.ailiaili.feature.search

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.ContentKind

internal class SearchEditor(initial: String = "", private val onEmpty: () -> Unit = {}) {
    var value by mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
        private set

    fun edit(next: TextFieldValue) {
        value = next
        if (next.text.isEmpty()) onEmpty()
    }

    fun fill(text: String) = edit(TextFieldValue(text, TextRange(text.length)))

    fun selectAll() {
        value = value.copy(selection = TextRange(0, value.text.length))
    }
}

@Composable
internal fun SearchHeader(
    editor: SearchEditor, submit: () -> Unit, link: Boolean,
    kind: ContentKind, selectKind: (ContentKind) -> Unit, back: () -> Unit,
    saved: Boolean?, togglePin: () -> Unit, requester: FocusRequester, recording: Boolean,
    onFocus: (Boolean) -> Unit, onKey: (KeyEvent) -> Boolean, autoFocus: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val draft = editor.value.text
    var focused by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.large
    val kinds = ContentKind.entries
    AliStageHeader {
        BoxWithConstraints(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 1100.dp)
            .fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            val wide = maxWidth >= 820.dp
            val withIcons = wide || maxWidth >= 390.dp
            val showSearchIcon = maxWidth > 360.dp
            val tabs: @Composable RowScope.() -> Unit = {
                AliLinkedTabs(kinds.size, kinds.indexOf(kind), { selectKind(kinds[it]) },
                    modifier = (if (wide) Modifier.width(366.dp) else Modifier.weight(1f))
                        .aliMaterial(AliMaterial.Inset, shape).padding(3.dp),
                    indicatorCorner = 14.dp, itemMinHeight = 42.dp, itemShape = MaterialTheme.shapes.medium,
                ) { index, active ->
                    val tab = kinds[index]
                    val tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (withIcons) Icon(when (tab) {
                            ContentKind.Video -> Icons.Filled.SmartDisplay
                            ContentKind.Live -> Icons.Filled.Sensors
                            ContentKind.Bangumi -> Icons.Filled.LiveTv
                            ContentKind.User -> Icons.Filled.Person
                        }, null, Modifier.size(17.dp), tint = tint)
                        Text(tab.searchLabel, color = tint, style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
                if (saved != null) AliStageIconButton(Icons.Filled.PushPin,
                    if (saved) "取消固定搜索" else "固定当前搜索", togglePin, selected = saved)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AliStageIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回", back)
                    BasicTextField(
                        value = editor.value,
                        onValueChange = editor::edit,
                        modifier = Modifier.weight(1f).focusRequester(requester)
                            .onFocusChanged { focused = it.isFocused; onFocus(focused) }
                            .onPreviewKeyEvent { editor.value.composition == null && onKey(it) }
                            .semantics { contentDescription = "搜索关键词或链接" },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                        decorationBox = { inner ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).aliMaterial(AliMaterial.Panel, shape)
                                .then(if (focused) Modifier.border(1.5.dp, colors.primary.copy(alpha = .55f), shape) else Modifier)
                                .padding(start = 14.dp, end = 5.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (showSearchIcon || draft.isEmpty()) Icon(when {
                                    link -> Icons.Filled.Link
                                    !recording -> Icons.Filled.HistoryToggleOff
                                    else -> Icons.Filled.Search
                                }, if (recording || link) null else "本次不记录搜索", Modifier.size(20.dp), tint = if (focused) colors.primary else colors.onSurfaceVariant)
                                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (draft.isEmpty()) Text(when (kind) {
                                        ContentKind.Video -> "搜视频、BV 号或链接"
                                        ContentKind.Bangumi -> "搜番剧、影视或链接"
                                        ContentKind.Live -> "搜直播间、主播或链接"
                                        ContentKind.User -> "搜 UP 主或空间链接"
                                    }, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariant)
                                    inner()
                                }
                                if (draft.isEmpty()) AliStageIconButton(Icons.Filled.ContentPaste, "粘贴", {
                                    val text = clipboard.getText()?.text.orEmpty().trim()
                                    if (text.isBlank()) QuickActions.showToast("剪贴板里没有文本")
                                    else {
                                        editor.fill(text)
                                        requester.requestFocus()
                                        keyboard?.show()
                                    }
                                }) else {
                                    AliStageIconButton(Icons.Filled.Close, "清空", {
                                        editor.fill("")
                                        requester.requestFocus()
                                        keyboard?.show()
                                    })
                                    if (draft.isNotBlank()) Button(submit, contentPadding = PaddingValues(horizontal = 14.dp),
                                        shape = MaterialTheme.shapes.medium, modifier = Modifier.height(38.dp)) {
                                        Text(if (link) "打开" else "搜索")
                                    }
                                }
                            }
                        },
                    )
                    if (autoFocus) LaunchedEffect(requester) { requester.requestFocus() }
                    if (wide) tabs()
                }
                if (!wide) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp), content = tabs)
            }
        }
    }
}
