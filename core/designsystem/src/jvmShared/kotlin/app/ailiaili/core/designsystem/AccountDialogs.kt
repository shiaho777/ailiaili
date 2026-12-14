package app.ailiaili.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.FavFolder
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun CreateFavoriteFolderDialog(onDismiss: () -> Unit, onCreated: (FavFolder?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var privateFolder by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val dismiss: () -> Unit = { if (!saving) onDismiss() }
    val submit: () -> Unit = {
        if (!saving && name.trim().length in 1..20) {
            saving = true
            error = null
            scope.launch {
                AppGraph.repo.createFavFolder(name, privateFolder)
                    .onSuccess(onCreated)
                    .onFailure { error = it.message ?: "新建收藏夹失败" }
                saving = false
            }
        }
    }

    AliStageDialog(
        onDismissRequest = dismiss,
        title = { Text("新建收藏夹") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AliDialogField(
                    value = name,
                    onValueChange = { name = it },
                    label = "名称",
                    supporting = error ?: "${name.trim().length}/20",
                    isError = error != null || name.trim().length > 20,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                AliPrivateToggle(privateFolder, !saving) { privateFolder = !privateFolder }
            }
        },
        confirmButton = {
            AliDialogAction(if (saving) "创建中…" else "创建", submit, enabled = !saving && name.trim().length in 1..20, emphasized = true)
        },
        dismissButton = { AliDialogAction("取消", dismiss, enabled = !saving) },
    )
}

fun TextFieldValue.insertAtSelection(text: String): TextFieldValue {
    val start = selection.min
    val end = selection.max
    return TextFieldValue(this.text.replaceRange(start, end, text), TextRange(start + text.length))
}

@Composable
internal fun CommentEmotePicker(onInsert: (String) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val session by AppGraph.repo.session.collectAsState()
    val uid = session.dedeUserId
    var emotes by remember(uid) { mutableStateOf<List<Pair<String, String>>?>(null) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(uid, attempt) {
        error = null
        if (!session.loggedIn) {
            error = "登录后可以发表评论表情"
        } else {
            AppGraph.repo.commentEmotes().onSuccess { emotes = it }
                .onFailure { error = it.message ?: "表情加载失败" }
        }
    }
    var query by remember(uid) { mutableStateOf("") }
    val visible = remember(emotes, query) {
        emotes.orEmpty().filter { it.first.contains(query.trim(), ignoreCase = true) }
    }
    Column(modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BiliSearchField(query, { query = it }, null, "查找表情", Modifier.weight(1f), accessibilityLabel = "查找表情")
            AliStageIconButton(Icons.Filled.Close, "关闭表情面板", onDismiss, iconSize = 18.dp)
        }
        when {
            error != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(error.orEmpty(), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (session.loggedIn) AliDialogAction("重试", { attempt++ })
            }
            emotes == null -> BiliLoadingState(Modifier.fillMaxWidth().height(80.dp), "加载表情中…")
            visible.isEmpty() -> Text(if (query.isBlank()) "没有可用的表情" else "没有匹配的表情",
                Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(44.dp),
                modifier = Modifier.heightIn(max = 176.dp).fillMaxWidth(),
            ) {
                items(visible, key = { it.first }) { (shortCode, url) ->
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        Modifier.size(44.dp).clip(MaterialTheme.shapes.small)
                            .aliControlFeedback(interaction)
                            .clickable(interaction, indication = null, role = Role.Button) { onInsert(shortCode) },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(url, shortCode, Modifier.size(32.dp).biliPressScale(interaction, .9f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AliDialogField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "dialog-field-focus",
    )
    val shape = MaterialTheme.shapes.small
    val ring = if (isError) colors.error else colors.primary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .aliMaterial(AliMaterial.Inset, shape)
                .border(1.5.dp, ring.copy(alpha = .6f * focus), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                enabled = enabled,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                interactionSource = interaction,
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                label,
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
        }
        if (!supporting.isNullOrBlank()) {
            Text(
                supporting,
                color = if (isError) colors.error else colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun AliDialogAction(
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
private fun AliPrivateToggle(checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val knob by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = aliSpring(AliSpring.Snappy),
        label = "private-toggle",
    )
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction, leadingMark = true)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(width = 38.dp, height = 22.dp)
                .clip(CircleShape)
                .background(lerp(colors.surfaceContainerHighest, colors.onSurface, knob))
                .padding(2.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.size(18.dp)
                    .offset(x = 16.dp * knob)
                    .clip(CircleShape)
                    .background(colors.surface),
            )
        }
        Text("设为私密", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
    }
}
