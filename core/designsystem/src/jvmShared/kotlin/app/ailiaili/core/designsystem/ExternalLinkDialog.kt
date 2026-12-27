package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.openUrl
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.designsystem.BiliTonalButton
import java.net.URI

internal fun externalDestination(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.rawUserInfo != null) return null
    val host = uri.host?.lowercase() ?: return null
    if (uri.port !in -1..65535 || uri.port == 0) return null
    return if (uri.port == -1) host else "$host:${uri.port}"
}

@Composable
fun rememberExternalLinkOpener(label: String, source: Any? = null): (String) -> Unit {
    var pending by remember(source) { mutableStateOf<String?>(null) }
    StageOverlay(pending) { url -> ExternalLinkDialog(label, url, { pending = null }) }
    return { pending = it }
}

@Composable
fun ExternalLinkDialog(
    label: String,
    url: String,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit = ::openUrl,
    onCopy: ((String) -> Unit)? = null,
    onOpened: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val host = remember(url) { externalDestination(url) }
    var copied by remember(url) { mutableStateOf(false) }
    var failure by remember(url) { mutableStateOf<String?>(null) }
    AliStageDialog(
        spacious = true,
        material = AliMaterial.Panel,
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(21.dp), tint = colors.primary)
                Text("打开外部链接", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                if (host != null) Text(host, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                SelectionContainer { Text(url, style = MaterialTheme.typography.bodyMedium) }
                val warning = when {
                    host == null -> "无法识别网站地址，只能复制链接。"
                    url.startsWith("http:", ignoreCase = true) -> "此链接使用未加密的 HTTP 连接。"
                    else -> null
                }
                if (warning != null) Text(warning, color = colors.error, style = MaterialTheme.typography.bodySmall)
                failure?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                BiliTextButton({
                    runCatching { onCopy?.invoke(url) ?: clipboard.setText(AnnotatedString(url)) }
                        .onSuccess { copied = true; failure = null }
                        .onFailure { failure = "复制失败，请选中上方地址复制。" }
                }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Icon(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copied) "已复制" else "复制链接")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BiliTextButton(onDismiss) { Text("取消") }
                    BiliTonalButton({
                        if (host != null) runCatching { onOpen(url) }
                            .onSuccess { onDismiss(); onOpened() }
                            .onFailure { failure = "无法打开链接，请检查默认浏览器或复制链接。" }
                    }, enabled = host != null, contentPadding = PaddingValues(horizontal = 16.dp)) {
                        Text("继续打开")
                    }
                }
            }
        },
    )
}
