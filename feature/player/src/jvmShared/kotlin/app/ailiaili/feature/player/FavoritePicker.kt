package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.designsystem.mochi.M3Checkbox
import app.ailiaili.core.model.FavFolder
import kotlinx.coroutines.launch

internal fun List<FavFolder>.selectedFolders() = filter { it.favored }.map { it.id }.toSet()

internal data class FolderChanges(val before: Set<Long>, val after: Set<Long>) {
    val add = after - before
    val remove = before - after
    val changed = add.isNotEmpty() || remove.isNotEmpty()
    val summary = listOfNotNull(
        if (add.isNotEmpty()) "新增 ${add.size}" else null,
        if (remove.isNotEmpty()) "移除 ${remove.size}" else null,
    ).joinToString(" · ")
}

@Composable
internal fun VideoFavoriteDialog(
    aid: Long, title: String, pins: List<Long>, onDismiss: () -> Unit, onSaved: (FolderChanges) -> Unit,
    repo: BiliRepository = AppGraph.repo,
) {
    val scope = rememberCoroutineScope()
    val account = remember { repo.session.value.accountKey }
    var draft by remember { mutableStateOf<List<FavFolder>?>(null) }
    var original by remember { mutableStateOf(emptySet<Long>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var privateFolder by remember { mutableStateOf(false) }
    var createdName by remember { mutableStateOf<String?>(null) }
    var refreshNeeded by remember { mutableStateOf(false) }
    val folderName = name.trim()
    val duplicate = draft.orEmpty().any { it.title == folderName }
    val changes = FolderChanges(original, draft.orEmpty().selectedFolders())
    val back = {
        if (creating) {
            creating = false
            error = null
        } else onDismiss()
    }
    LaunchedEffect(retry) {
        error = null
        repo.videoFavFolders(aid).onSuccess { folders ->
            val previous = draft.orEmpty().associateBy { it.id }
            val created = folders.singleOrNull { it.id !in previous && it.title == createdName }
            original = folders.selectedFolders()
            draft = folders.map { folder ->
                folder.copy(favored = previous[folder.id]?.favored ?: (folder.favored || folder.id == created?.id))
            }
            refreshNeeded = false
            if (createdName != null && created == null) error = "已创建收藏夹，请手动选择"
            createdName = null
        }.onFailure { error = it.message ?: "收藏夹加载失败" }
    }
    fun create() {
        if (busy || folderName.length !in 1..20 || duplicate || account != repo.session.value.accountKey) return
        busy = true
        error = null
        scope.launch {
            repo.createFavFolder(folderName, privateFolder).onSuccess { folder ->
                if (folder != null) draft = listOf(folder.copy(favored = true)) + draft.orEmpty().filterNot { it.id == folder.id }
                else {
                    createdName = folderName
                    refreshNeeded = true
                    retry++
                }
                name = ""
                privateFolder = false
                creating = false
            }.onFailure { error = it.message ?: "创建失败" }
            busy = false
        }
    }
    fun save() {
        if (busy || !changes.changed || account != repo.session.value.accountKey) return
        busy = true
        error = null
        scope.launch {
            repo.dealFavorite(aid, changes.add, changes.remove)
                .onSuccess { if (repo.session.value.accountKey == account) onSaved(changes) }
                .onFailure { error = it.message ?: "保存失败，请重试" }
            busy = false
        }
    }
    VideoActionDialog(if (creating) Icons.Filled.CreateNewFolder else Icons.Filled.Star,
        if (creating) "新建收藏夹" else "收藏到", title, back, busy, error, footer = {
            when {
                creating -> {
                    BiliTextButton(back, enabled = !busy) { Text("返回") }
                    ActionConfirm("创建并选中", !duplicate && folderName.length in 1..20, busy, { create() })
                }
                draft == null || refreshNeeded -> if (error != null) ActionConfirm("重新加载") { retry++ }
                changes.changed -> {
                    Text(changes.summary, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    BiliTextButton({
                        draft = draft.orEmpty().map { it.copy(favored = it.id in original) }
                        error = null
                    }, enabled = !busy) { Text("还原") }
                    ActionConfirm(if (changes.after.isEmpty()) "取消收藏" else "保存", busy = busy, onClick = { save() })
                }
                else -> BiliTextButton(back) { Text("完成") }
            }
        }) {
        when {
            creating -> Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BiliFormField(name, { name = it }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                    label = { Text("收藏夹名称") }, isError = duplicate || folderName.length > 20,
                    supportingText = { Text(if (duplicate) "已有同名收藏夹" else "${folderName.length} / 20") })
                BiliSwitchRow("私密收藏夹", privateFolder, { privateFolder = it }, enabled = !busy,
                    supporting = if (privateFolder) "仅自己可见" else "其他人可以查看", icon = if (privateFolder) Icons.Filled.Lock else Icons.Filled.Public)
                Text("创建后会自动选中，保存后才会收藏视频。", style = MaterialTheme.typography.bodySmall)
            }
            draft == null || refreshNeeded -> if (error == null) BiliLoadingState(Modifier.fillMaxWidth(), "读取收藏夹…")
                else Text(if (refreshNeeded) "收藏夹已创建，列表需要刷新" else "无法读取收藏夹")
            else -> FavoritePicker(draft.orEmpty(), pins, !busy, { creating = true; error = null }) { id ->
                error = null
                draft = draft.orEmpty().map { if (it.id == id) it.copy(favored = !it.favored) else it }
            }
        }
    }
}

@Composable
internal fun FavoritePicker(
    folders: List<FavFolder>, pins: List<Long>, enabled: Boolean, onCreate: () -> Unit, onToggle: (Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedOnly by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val matches = remember(folders, pins, query, selectedOnly) {
        folders.pinnedFirst(pins).filter { (!selectedOnly || it.favored) && it.title.contains(query.trim(), ignoreCase = true) }
    }
    val list = rememberLazyListState()
    LaunchedEffect(query, selectedOnly) { list.scrollToItem(0) }
    StageLazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp).smoothWheelScroll(list, LocalWheelSpeed.current),
        state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BiliFilterChip(selectedOnly, { selectedOnly = !selectedOnly }, "已选 ${folders.count { it.favored }} 个",
                    leadingIcon = { Icon(Icons.Filled.Checklist, null, Modifier.size(16.dp)) })
                Spacer(Modifier.weight(1f))
                BiliTextButton(onCreate, enabled = enabled) {
                    Icon(Icons.Filled.CreateNewFolder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建收藏夹")
                }
            }
        }
        if (folders.size > 3) item {
            BiliSearchField(query, { query = it }, null, "查找收藏夹", Modifier.fillMaxWidth(), accessibilityLabel = "查找收藏夹")
        }
        if (matches.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when {
                    folders.isEmpty() -> "还没有收藏夹"
                    selectedOnly && query.isBlank() -> "还未选择收藏夹"
                    else -> "没有匹配的收藏夹"
                })
                if (folders.isNotEmpty()) BiliTextButton({ query = ""; selectedOnly = false }) { Text("查看全部") }
            }
        }
        items(matches, key = { it.id }) { folder ->
            StageOptionRow(
                label = folder.title.ifBlank { "收藏夹" },
                detail = "${folder.count} 个视频 · " + if (folder.privateFolder) "私密" else "公开",
                checked = folder.favored,
                enabled = enabled,
                onClick = { onToggle(folder.id) },
                leading = {
                    StageGlyph(if (folder.privateFolder) Icons.Filled.FolderSpecial else Icons.Filled.Folder, 20.dp, colors.primary)
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (folder.id in pins) Icon(Icons.Filled.PushPin, "已置顶", Modifier.size(16.dp), tint = colors.primary)
                        M3Checkbox(folder.favored, null, enabled = enabled)
                    }
                },
            )
        }
    }
}
