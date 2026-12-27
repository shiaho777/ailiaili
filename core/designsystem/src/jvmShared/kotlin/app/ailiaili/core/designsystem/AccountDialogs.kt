package app.ailiaili.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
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
        heading = "新建收藏夹",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BiliFormField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "名称" },
                    singleLine = true,
                    label = { Text("名称") },
                    supportingText = { Text(error ?: "${name.trim().length}/20") },
                    isError = error != null || name.trim().length > 20,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                BiliSwitchRow("设为私密", privateFolder, { privateFolder = it }, enabled = !saving)
            }
        },
        primary = StageAction(if (saving) "创建中…" else "创建", enabled = !saving && name.trim().length in 1..20, onClick = submit),
        secondary = StageAction("取消", enabled = !saving, onClick = dismiss),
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
                if (session.loggedIn) BiliTextButton({ attempt++ }) { Text("重试") }
            }
            emotes == null -> BiliLoadingState(Modifier.fillMaxWidth().height(80.dp), "加载表情中…")
            visible.isEmpty() -> Text(if (query.isBlank()) "没有可用的表情" else "没有匹配的表情",
                Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> StageLazyGrid(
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
