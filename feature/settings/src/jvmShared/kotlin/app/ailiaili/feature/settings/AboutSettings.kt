package app.ailiaili.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.APP_ISSUES_URL
import app.ailiaili.core.data.APP_PROJECT_URL
import app.ailiaili.core.data.APP_RELEASES_URL
import app.ailiaili.core.data.AppRelease
import app.ailiaili.core.data.Diagnostics
import app.ailiaili.core.data.openUrl
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.BiliSettingsRow
import app.ailiaili.core.designsystem.BiliSwitchRow
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.designsystem.ExternalLinkDialog
import app.ailiaili.core.designsystem.MetricTone
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.StageOverlay
import app.ailiaili.core.designsystem.StageOverlayWhen
import app.ailiaili.core.designsystem.appIconPainter
import app.ailiaili.core.designsystem.appearanceFlingBehavior
import app.ailiaili.core.model.APP_VERSION
import app.ailiaili.core.model.isNewerVersion

internal const val APP_AUTHOR_NAME = "shiaho"
internal const val APP_AUTHOR_MID = 2127032909L

@Composable
internal fun AboutSettings(
    autoCheckUpdate: Boolean,
    onAutoCheckUpdateChange: (Boolean) -> Unit,
    checkingUpdate: Boolean,
    updateResult: Result<AppRelease?>?,
    onCheckUpdate: () -> Unit,
    onOpenAuthor: (Long) -> Unit,
    onOpenGuide: () -> Unit,
    onOpenUrl: (String) -> Unit = ::openUrl,
) {
    val clipboard = LocalClipboardManager.current
    val newerRelease = updateResult?.getOrNull()?.takeIf { isNewerVersion(it.tag, APP_VERSION) }
    val updateStatus = if (checkingUpdate) {
        "正在检查…"
    } else {
        updateResult?.fold(
            onSuccess = { release ->
                when {
                    release == null -> "GitHub 暂无正式版本"
                    newerRelease != null -> "发现新版本 v${newerRelease.tag}"
                    else -> "当前版本无需更新（最新正式版 v${release.tag}）"
                }
            },
            onFailure = { "检查失败：${it.message ?: "网络不可用"}" },
        ) ?: "查询 GitHub 上发布的正式版本"
    }

    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(appIconPainter(), contentDescription = null, modifier = Modifier.size(64.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ailiaili", style = MaterialTheme.typography.titleLarge)
                Text(
                    "版本 $APP_VERSION",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "非官方哔哩哔哩客户端",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AliStageIconButton(Icons.Filled.ContentCopy, "复制版本号", onClick = {
                clipboard.setText(AnnotatedString(APP_VERSION))
                QuickActions.showToast("版本号已复制")
            })
        }
        BiliSettingsRow(
            title = "首次启动说明",
            supporting = "重读欢迎页和完整使用声明",
            icon = Icons.AutoMirrored.Filled.Article,
            onClick = onOpenGuide,
        )
    }

    SettingsCard("应用更新", Icons.Filled.SystemUpdate) {
        BiliSettingsRow(
            title = "检查更新",
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            supporting = updateStatus,
            icon = Icons.Filled.Refresh,
            tone = MetricTone.Danmaku,
            onClick = onCheckUpdate.takeUnless { checkingUpdate },
            loading = checkingUpdate,
        )
        ExternalLinkRow(
            title = if (newerRelease == null) "发布记录" else "下载新版本",
            supporting = if (newerRelease == null) "在 GitHub 查看发布说明和安装包" else "在 GitHub 查看 v${newerRelease.tag}",
            icon = Icons.Filled.Download,
            url = newerRelease?.page ?: APP_RELEASES_URL,
            onOpen = onOpenUrl,
        )
        BiliSwitchRow(
            title = "启动时检查更新",
            checked = autoCheckUpdate,
            onCheckedChange = onAutoCheckUpdateChange,
            supporting = "应用启动后自动查询正式版本",
            icon = Icons.Filled.SystemUpdate,
            tone = MetricTone.Online,
        )
    }

    var report by remember { mutableStateOf<String?>(null) }
    SettingsCard("项目与反馈", Icons.Filled.BugReport) {
        ExternalLinkRow(
            title = "反馈问题",
            supporting = "在 GitHub Issues 搜索或提交反馈",
            icon = Icons.Filled.BugReport,
            url = APP_ISSUES_URL,
            onOpen = onOpenUrl,
        )
        BiliSettingsRow(
            title = "查看诊断信息",
            supporting = "先预览，再选择是否复制",
            icon = Icons.Filled.Info,
            tone = MetricTone.Neutral,
            onClick = { report = Diagnostics.build(APP_VERSION) },
        )
        ExternalLinkRow(
            title = "项目主页",
            supporting = "在 GitHub 查看源码和贡献指南",
            icon = Icons.Filled.Code,
            url = APP_PROJECT_URL,
            onOpen = onOpenUrl,
        )
        ExternalLinkRow(
            title = "开源许可",
            supporting = "GPL-3.0",
            icon = Icons.Filled.Description,
            url = "$APP_PROJECT_URL/blob/main/LICENSE",
            onOpen = onOpenUrl,
        )
        ExternalLinkRow(
            title = "MiSans 字体",
            supporting = "前往小米 MiSans 字体官网",
            icon = Icons.Filled.FontDownload,
            url = "https://hyperos.mi.com/font/zh/",
            onOpen = onOpenUrl,
        )
        BiliSettingsRow(
            title = "作者 $APP_AUTHOR_NAME",
            supporting = "打开哔哩哔哩主页",
            icon = Icons.Filled.Person,
            tone = MetricTone.Like,
            onClick = { onOpenAuthor(APP_AUTHOR_MID) },
        )
    }
    StageOverlay(report) { detail ->
        AliStageDialog(
            spacious = true,
            onDismissRequest = { report = null },
            title = { Text("诊断信息") },
            text = {
                SelectionContainer {
                    Text(detail, Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState(), flingBehavior = appearanceFlingBehavior()),
                        style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { BiliTextButton(onClick = { report = null }) { Text("关闭") } },
            confirmButton = {
                BiliPrimaryButton({
                    clipboard.setText(AnnotatedString(detail))
                    QuickActions.showToast("诊断信息已复制")
                    report = null
                }) { Text("复制全部") }
            },
        )
    }
}

@Composable
private fun ExternalLinkRow(
    title: String,
    supporting: String,
    icon: ImageVector,
    url: String,
    onOpen: (String) -> Unit,
) {
    var confirming by remember(url) { mutableStateOf(false) }
    BiliSettingsRow(title, supporting = supporting, icon = icon, onClick = { confirming = true }) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, "外部链接", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    StageOverlayWhen(confirming) {
        ExternalLinkDialog(title, url, { confirming = false }, onOpen)
    }
}
