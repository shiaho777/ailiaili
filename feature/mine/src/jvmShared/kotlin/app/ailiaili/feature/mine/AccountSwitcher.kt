package app.ailiaili.feature.mine

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.SavedAccount
import app.ailiaili.core.model.Session
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
internal fun AccountSwitcher(session: Session, savedAccounts: List<SavedAccount>, onLogin: () -> Unit) {
    if (!session.loggedIn && savedAccounts.isEmpty()) return
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var accountMenuOpen by remember { mutableStateOf(false) }
    var removingUid by remember(session.dedeUserId) { mutableStateOf<String?>(null) }
    var switchingAccount by remember { mutableStateOf(false) }
    StageOverlay(savedAccounts.firstOrNull { it.uid == removingUid }) { account ->
        val name = account.name.ifBlank { account.uid }
        AliStageDialog(
            onDismissRequest = { removingUid = null },
            heading = "移除账号？",
            text = { Text(if (account.uid == session.dedeUserId) "移除「$name」会退出当前登录。" else "下次使用「$name」时需要重新登录。") },
            primary = StageAction("移除", destructive = true) {
                removingUid = null
                scope.launch {
                    AppGraph.repo.removeAccount(account.uid).onFailure {
                        QuickActions.showToast("账号未移除，请检查存储空间后重试")
                    }
                }
            },
            secondary = StageAction("取消") { removingUid = null },
        )
    }

    Box {
        if (switchingAccount) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                BiliBusyIndicator(Modifier.size(18.dp))
            }
        } else {
            BiliHeaderAction(Icons.Filled.SwapHoriz, "切换账号", { accountMenuOpen = true }, showLabel = LocalWindowForm.current.useRail)
        }
        AliStageMenu(expanded = accountMenuOpen, width = 292.dp, onDismissRequest = { accountMenuOpen = false }) {
            savedAccounts.forEach { account ->
                val isCurrent = account.uid == session.dedeUserId
                Row(Modifier.widthIn(min = 240.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BiliMenuItem(
                        modifier = Modifier.weight(1f),
                        selected = isCurrent,
                        text = account.name.ifBlank { "账号 ${account.uid}" },
                        leadingIcon = if (account.face.isBlank()) null else ({
                            AsyncImage(
                                app.ailiaili.core.model.cdnThumb(account.face, 48),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        }),
                        trailingIcon = if (isCurrent) ({ Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) }) else null,
                        onClick = {
                            accountMenuOpen = false
                            if (!isCurrent && !switchingAccount) {
                                switchingAccount = true
                                scope.launch {
                                    AppGraph.repo.switchAccount(account.uid)
                                        .onSuccess {
                                            app.ailiaili.core.designsystem.QuickActions.showToast(
                                                "已切换到 ${account.name.ifBlank { account.uid }}",
                                            )
                                        }
                                        .onFailure {
                                            app.ailiaili.core.designsystem.QuickActions.showToast(
                                                "切换失败，请检查账号和存储空间",
                                            )
                                        }
                                    switchingAccount = false
                                }
                            }
                        },
                    )
                    AliStageIconButton(Icons.Filled.Close, "移除账号：${account.name.ifBlank { account.uid }}", {
                        accountMenuOpen = false
                        removingUid = account.uid
                    })
                }
            }
            BiliMenuItem(
                text = "登录新账号",
                onClick = {
                    accountMenuOpen = false
                    onLogin()
                },
            )
        }
    }
}
