package app.ailiaili.feature.messages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.model.MsgSession
import app.ailiaili.core.model.UrlHit
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal fun recipientId(text: String): Long? {
    val raw = text.trim()
    val uid = raw.uppercase().removePrefix("UID").trimStart(' ', ':', '：').toLongOrNull()
    return (uid ?: (raw.messageLink() as? UrlHit.Space)?.mid)?.takeIf { it > 0 }
}

@Composable
internal fun NewConversation(vm: InboxViewModel, onOpen: (MsgSession) -> Unit) {
    val scope = rememberCoroutineScope()
    var lookup by remember { mutableStateOf<Job?>(null) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<MsgSession?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BiliSearchField(
            value = query,
            onValueChange = {
                lookup?.cancel()
                loading = false
                query = it
                error = null
                found = null
            },
            onSearch = {
                if (!loading) {
                    loading = true
                    error = null
                    found = null
                    lookup = scope.launch {
                        val result = vm.lookup(query)
                        if (isActive) {
                            found = result.getOrNull()
                            error = result.exceptionOrNull()?.message
                            loading = false
                        }
                    }
                }
            },
            placeholder = "输入 UID 或粘贴个人空间链接",
            accessibilityLabel = "查找私信对象",
            submitLabel = "查找用户",
        )
        if (loading || error != null) Text(
            error ?: "正在查找用户…", Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodySmall,
            color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        found?.let { contact ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Avatar(contact.face, contact.name, 38.dp)
                Column(Modifier.weight(1f)) {
                    Text(contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    Text("UID ${contact.talkerId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BiliTextButton({ vm.rememberContact(contact); onOpen(contact) }) { Text("进入会话") }
            }
        }
    }
}
