package app.ailiaili.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*

internal fun proxyIssue(text: String): String? = runCatching {
    val host = parseProxyAddress(text)?.host
    require(host == null || host.none { it.isWhitespace() || it in "@?#" }) { "请输入主机名或 IP 和端口" }
}.exceptionOrNull()?.message

@Composable
internal fun SettingsPane.NetworkSettings() {
    val repo = AppGraph.repo
    val report by repo.cdnReport.collectAsState()
    SettingsCard("视频线路", Icons.AutoMirrored.Filled.AltRoute, anchor(SettingTarget.Network)) {
        val modes = listOf(CdnMode.Auto, CdnMode.Server, CdnMode.Manual)
        ChoiceLine("线路选择", listOf("自动测速", "服务端", "手动"), modes.indexOf(prefs.cdnMode)) { index ->
            update { it.copy(cdnMode = modes[index]) }
            repo.invalidateCdn()
        }
        if (prefs.cdnMode == CdnMode.Manual) {
            ChoicePicker("指定线路", prefs.cdnManualId, CdnLine.all.map { it.id },
                { id -> CdnLine.all.find { it.id == id }?.name ?: "选择线路" }) { id ->
                update { it.copy(cdnManualId = id) }
                repo.invalidateCdn()
            }
        }
        if (report.isNotBlank()) BiliSettingsNote(report)
        SettingsDivider()
        BiliSwitchRow("屏蔽 PCDN", prefs.blockPcdn, { on ->
            update { it.copy(blockPcdn = on) }
            repo.invalidateCdn()
        }, anchor(SettingTarget.Pcdn), "避开点对点分发线路")
    }
    SettingsCard("缓冲策略", Icons.Filled.Speed, anchor(SettingTarget.Buffer)) {
        ChoiceLine("网络缓冲", listOf("自动", "手动"), if (prefs.bufferAuto) 0 else 1,
            hint = if (prefs.bufferAuto) "根据最近一次测速调整预读深度" else "缓冲越长，开始播放时可能等得越久") { index ->
            update { it.copy(bufferAuto = index == 0) }
        }
        if (!prefs.bufferAuto) {
            PrecisionSlider("缓冲时长", prefs.networkCachingMs, NETWORK_CACHING_MIN_MS..NETWORK_CACHING_MAX_MS,
                " ms", step = 100) { ms -> update { it.copy(networkCachingMs = ms) } }
        }
        BiliSettingsNote("下次打开视频或直播时生效")
    }
    SettingsCard("高级连接", Icons.Filled.SettingsEthernet) {
        EditSetting("HTTP 代理", prefs.httpProxy, if (prefs.httpProxy.isBlank()) "直连" else "已配置",
            "输入 host:port 或 http://host:port，留空恢复直连。用于接口、图片、下载和直播弹幕，不影响视频流。",
            anchor(SettingTarget.Proxy), validate = ::proxyIssue) { text ->
            update { it.copy(httpProxy = text) }
            repo.invalidateCdn()
        }
        SettingsDivider()
        EditSetting("User-Agent", prefs.customUserAgent, if (prefs.customUserAgent.isBlank()) "浏览器默认" else "自定义",
            "重新播放时使用新的请求头。留空恢复默认。", anchor(SettingTarget.Agent),
            validate = { text -> if (text.any { it.isISOControl() }) "请使用单行文本" else null }) { text ->
            update { it.copy(customUserAgent = text) }
        }
    }
}
