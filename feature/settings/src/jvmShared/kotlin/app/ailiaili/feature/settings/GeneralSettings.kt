package app.ailiaili.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.hideAppWindow
import app.ailiaili.core.data.requestNotifications
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import kotlinx.coroutines.launch

@Composable
internal fun SettingsPane.GeneralSettings(
    tray: Boolean, loggedIn: Boolean, canNotify: Boolean, notifyChanged: (Boolean) -> Unit, logout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    SettingsCard("启动与浏览", Icons.Filled.Home) {
        val pages = StartupPage.entries
        ChoiceLine("启动页面", pages.map { it.label }, prefs.startupPage.ordinal, anchor(SettingTarget.Start), "下次启动时打开") { index ->
            update { it.copy(startupPage = pages[index]) }
        }
        ChoiceLine("推荐来源", listOf("网页版", "App 端"), prefs.recommendSource.ordinal, anchor(SettingTarget.Feed),
            "切换后刷新首页推荐") { index -> update { it.copy(recommendSource = RecommendSource.entries[index]) } }
        if (desktop) {
            ChoiceLine("首页封面", listOf("大图", "紧凑"), if (prefs.compactHomeGrid) 1 else 0,
                anchor(SettingTarget.Grid), "宽屏网格的显示密度") { index -> update { it.copy(compactHomeGrid = index == 1) } }
        }
        ChoiceLine("收藏显示", listOf("封面", "列表"), if (prefs.favoriteGrid) 0 else 1, anchor(SettingTarget.Favorites)) { index ->
            update { it.copy(favoriteGrid = index == 0) }
        }
    }
    if (desktop) {
        val defaults = remember { AppSettings() }
        SettingsCard("鼠标与窗口", Icons.Filled.Mouse, anchor(SettingTarget.Wheel), action = {
            BiliTextButton(
                onClick = { update { it.copy(wheelSpeedPercent = defaults.wheelSpeedPercent) } },
                enabled = prefs.wheelSpeedPercent != defaults.wheelSpeedPercent,
            ) { Text("还原 ${defaults.wheelSpeedPercent}%") }
        }) {
            PrecisionSlider("滚轮速度", prefs.wheelSpeedPercent, 100..500, "%", step = 50) { speed ->
                update { it.copy(wheelSpeedPercent = speed) }
            }
            if (tray) {
                BiliSwitchRow("关闭时最小化到托盘", prefs.closeToTray, { on -> update { it.copy(closeToTray = on) } },
                    anchor(SettingTarget.Tray), if (prefs.closeToTray) "从托盘可重新打开主窗口" else "关闭窗口时退出应用")
                StageReveal(prefs.closeToTray) {
                    BiliSettingsRow("立即隐藏到托盘", onClick = { hideAppWindow() })
                }
            }
        }
    }
    if (loggedIn) {
        var confirming by remember { mutableStateOf(false) }
        SettingsCard("账号与通知", Icons.Filled.Notifications) {
            BiliSwitchRow(
                "开播提醒", prefs.liveStartNotify && canNotify,
                { on ->
                    scope.launch {
                        val allowed = !on || requestNotifications()
                        if (on) notifyChanged(allowed)
                        update { it.copy(liveStartNotify = on && allowed) }
                        if (!allowed) QuickActions.showToast("请在系统设置中允许通知")
                    }
                },
                anchor(SettingTarget.Live), "应用运行时，每分钟检查一次关注的主播",
            )
            BiliSettingsRow("退出登录", anchor(SettingTarget.Logout), supporting = "只影响这台设备", onClick = { confirming = true })
        }
        StageOverlayWhen(confirming) {
            ConfirmSetting("退出当前账号？", "将移除本机保存的当前账号，下次使用需要重新登录。其他账号不受影响。", "退出登录", { confirming = false }, logout)
        }
    }
}

@Composable
internal fun SettingsPane.PlaybackSettings(windows: Boolean) {
    SettingsCard("画面与操作", Icons.Filled.PlayCircle) {
        ChoicePicker("播放画质", prefs.defaultQn, qualities, ::qnLabel, anchor(SettingTarget.Quality), "优先选择，实际画质取决于片源和账号") { qn ->
            update { it.copy(defaultQn = qn) }
        }
        BiliSwitchRow("免登录 1080P", prefs.noLogin1080, { on -> update { it.copy(noLogin1080 = on) } },
            supporting = "未登录时尝试获取 1080P 试看画质")
        val scales = PlayerScale.entries
        ChoiceLine("画面比例", listOf("适应", "裁切", "拉伸"), prefs.playerScale.ordinal, anchor(SettingTarget.Scale),
            when (prefs.playerScale) {
                PlayerScale.Fit -> "保留完整画面，可能有黑边"
                PlayerScale.Crop -> "等比铺满，超出部分会被裁掉"
                PlayerScale.Stretch -> "铺满窗口，画面比例可能改变"
            }) { index -> update { it.copy(playerScale = scales[index]) } }
        ChoicePicker("快进和快退步长", prefs.seekStepSeconds, listOf(0, 3, 5, 10, 15, 30, 60),
            { if (it == 0) "默认（${if (desktop) 5 else 10} 秒）" else "$it 秒" },
            anchor(SettingTarget.Seek), if (desktop) "使用方向键跳转" else "双击画面两侧跳转") { seconds ->
            update { it.copy(seekStepSeconds = seconds) }
        }
        ChoiceLine("长按倍速", listOf("1.5×", "2×", "3×"), prefs.holdPlaybackSpeed.ordinal, anchor(SettingTarget.Speed),
            "松开后恢复原速") { index -> update { it.copy(holdPlaybackSpeed = HoldPlaybackSpeed.entries[index]) } }
    }
    SettingsCard("接下来播放", Icons.Filled.SkipNext) {
        BiliSwitchRow("自动连播", prefs.autoPlayNext, { on -> update { it.copy(autoPlayNext = on) } },
            anchor(SettingTarget.Next), "自动播放下一集或队列中的下一条，倒计时 5 秒内可取消")
        StageReveal(prefs.autoPlayNext) {
            BiliSwitchRow("连播相关视频", prefs.autoPlayRelated, { on -> update { it.copy(autoPlayRelated = on) } },
                modifier = Modifier.padding(start = 14.dp), supporting = "队列或合集播完后继续播放相关推荐")
        }
        BiliSwitchRow("显示相关视频", prefs.showRelated, { on -> update { it.copy(showRelated = on) } },
            anchor(SettingTarget.Related), "在播放页显示推荐列表")
    }
    SettingsCard(modifier = anchor(SettingTarget.Sponsor)) {
        BiliSwitchRow("跳过赞助片段", prefs.sponsorBlock, { on -> update { it.copy(sponsorBlock = on) } },
            supporting = "依据社区标记自动跳过，播放时可撤回", icon = Icons.Filled.FastForward)
        StageReveal(prefs.sponsorBlock) {
            Column(Modifier.fillMaxWidth()) {
                val selected = SponsorCategories.sanitize(prefs.sponsorCategories).split(',').toSet()
                BiliSettingsNote("已选 ${selected.size} 类，至少保留一类")
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SponsorCategories.all.forEach { (id, label) ->
                        BiliFilterChip(id in selected, {
                            if (selected == setOf(id)) QuickActions.showToast("至少保留一类，也可以关闭自动跳过")
                            else {
                                val next = if (id in selected) selected - id else selected + id
                                update { it.copy(sponsorCategories = SponsorCategories.sanitize(next.joinToString(","))) }
                            }
                        }, label = label)
                    }
                }
            }
        }
    }
    if (desktop) SettingsCard("解码与音频", Icons.Filled.Memory) {
        BiliSwitchRow("视频硬件解码", prefs.desktopHardwareDecoding, { on -> update { it.copy(desktopHardwareDecoding = on) } },
            anchor(SettingTarget.Decode), "有声无画面时可关闭，下次打开视频生效")
        if (windows) BiliSwitchRow("高质量音频重采样", prefs.desktopHighQualityAudio,
            { on -> update { it.copy(desktopHighQualityAudio = on) } }, anchor(SettingTarget.Audio), "适合有线音响，下次打开播放器生效")
    }
}
