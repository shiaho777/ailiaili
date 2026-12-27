package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.PersonalLibrary
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.model.formatClock
import kotlinx.coroutines.launch

@Composable
fun TimeNoteEditor(library: PersonalLibrary, note: TimeNote, onClose: () -> Unit) {
    val notes by library.notes.collectAsState()
    val existing = notes.firstOrNull { it.id == note.id }
    var text by rememberSaveable(note.id) { mutableStateOf(existing?.text ?: note.text) }
    var deleting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val playback = note.playback
    val time = formatClock(playback.positionMs)
    fun dismiss() {
        if (!saving) {
            if (deleting) deleting = false else onClose()
        }
    }
    AliStageDialog(
        spacious = true,
        onDismissRequest = ::dismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (deleting) "删除这条笔记？" else "时间笔记", Modifier.weight(1f))
                if (existing != null && !deleting) {
                    AliStageIconButton(Icons.Filled.DeleteOutline, "删除笔记", { deleting = true }, enabled = !saving)
                }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 290.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(time, Modifier.aliMaterial(AliMaterial.Accent, MaterialTheme.shapes.small).padding(8.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleSmall)
                    Text(listOf(playback.video.title, playback.partLabel).filter { it.isNotBlank() }.joinToString(" · "),
                        maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                }
                if (deleting) {
                    Text(existing?.text.orEmpty().ifBlank { "仅删除本机保存的时间点" }, maxLines = 3, overflow = TextOverflow.Ellipsis)
                } else {
                    BiliFormField(
                        text, { if (it.length <= 500) text = it }, Modifier.fillMaxWidth(),
                        placeholder = { Text("留一句话，或直接保存这个时间点") },
                        minLines = 2, maxLines = 4, enabled = !saving,
                        supportingText = { Text("本机保存 · 在「历史 → 笔记」回看") },
                    )
                }
                if (failed) Text("无法保存更改，请检查存储空间后重试", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { BiliTextButton(onClick = ::dismiss, enabled = !saving) { Text("取消") } },
        confirmButton = {
            BiliPrimaryButton({
                saving = true
                scope.launch {
                    val ok = if (deleting) library.remove(note) else library.save(note.copy(text = text))
                    saving = false
                    failed = !ok
                    if (ok) {
                        onClose()
                        QuickActions.showToast(if (deleting) "已删除笔记" else "已保存 $time 的笔记")
                    }
                }
            }, enabled = !saving) { Text(if (deleting) "确认删除" else "保存") }
        },
    )
}
