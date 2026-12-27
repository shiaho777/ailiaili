package app.ailiaili.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.RecommendSource
import app.ailiaili.core.model.qnLabel
import app.ailiaili.feature.settings.SettingsSection.*

internal enum class SettingsSection(val title: String, val icon: ImageVector) {
    Look("外观", Icons.Outlined.Palette),
    General("通用", Icons.Outlined.Tune),
    Video("播放", Icons.Outlined.PlayCircleOutline),
    Captions("字幕与弹幕", Icons.Outlined.ClosedCaption),
    Connection("网络", Icons.Outlined.Wifi),
    Storage("下载与存储", Icons.Outlined.Download),
    Shortcuts("快捷键", Icons.Outlined.Keyboard),
    Info("关于", Icons.Outlined.Info),
}

internal enum class SettingTarget(val section: SettingsSection, val label: String, val terms: String = "") {
    Theme(Look, "应用主题", "浅色 深色 跟随系统 明暗 夜间 配色 取色算法 系统取色 壁纸 纯黑背景 OLED Tonal Expressive Vibrant Neutral"),
    Style(Look, "外观", "Nothing 配色 衬线体标题 顶栏样式 渐隐 预测性返回 手势"),
    Navigation(Look, "显示模式", "自动 导航 底栏 窄侧栏 宽侧栏 布局 手机 平板 最小宽度 缩放 dpi dp"),
    AppearanceGuide(Look, "外观引导", "重新打开 下次启动时显示"),
    Palette(Look, "主题色板", "主色 辅助色 第三色 容器"),
    Surfaces(Look, "表面层级", "容器 背景"),
    Accent(Look, "主题色", "浅蓝 浅绿 浅粉 烟紫 米白 图标 颜色 自定义 色号 选色 HEX 调色 跟随系统 背景 底色浓度 柔和 标准 浓郁"),
    Font(Look, "界面字体", "导入 MiSans 系统字体"),
    Start(General, "启动页面", "默认首页 启动页 分区 动态 我的"),
    Grid(General, "首页封面", "大图 紧凑 密度"),
    Favorites(General, "收藏显示", "列表 封面"),
    Feed(General, "推荐来源", "首页 网页版 App"),
    Wheel(General, "滚轮速度", "鼠标 滚动"),
    Tray(General, "关闭时最小化到托盘", "隐藏窗口"),
    Live(General, "开播提醒", "关注 主播 通知"),
    Logout(General, "退出登录", "账号 注销"),
    Quality(Video, "播放画质", "清晰度 1080P 4K 免登录"),
    Scale(Video, "画面比例", "适应 裁切 拉伸"),
    Seek(Video, "快进和快退步长", "快进步长 跳转 双击"),
    Speed(Video, "长按倍速", "速度 加速"),
    Related(Video, "显示相关视频", "推荐"),
    Next(Video, "自动连播", "播放下一集 连播相关视频"),
    Sponsor(Video, "跳过赞助片段", "广告 SponsorBlock 开场 片尾 分类"),
    Decode(Video, "视频硬件解码", "硬解"),
    Audio(Video, "高质量音频重采样", "音响"),
    Subtitle(Captions, "字幕样式", "字幕字号 大小 CC 字幕位置 距底部高度"),
    Appearance(Captions, "弹幕外观", "显示弹幕 颜色 彩色 透明度 底衬 黑底 描边 区域 上限"),
    Delay(Captions, "弹幕时间偏移", "提前 延迟"),
    Filter(Captions, "弹幕过滤", "智能屏蔽 滚动 固定 彩色 高级"),
    Keywords(Captions, "弹幕关键词", "屏蔽 过滤 正则"),
    Network(Connection, "网络线路", "CDN 自动测速 服务器"),
    Pcdn(Connection, "屏蔽 PCDN", "点对点"),
    Buffer(Connection, "缓冲策略", "网络预读 卡顿"),
    Proxy(Connection, "HTTP 代理", "proxy 直连"),
    Agent(Connection, "User-Agent", "UA 请求头"),
    Cache(Storage, "存储用量", "清除图片 封面缓存 已下载的视频 空间"),
    Location(Storage, "下载保存位置", "存储目录 下载位置 下载目录 路径"),
    Download(Storage, "默认下载画质", "离线缓存 清晰度"),
    Background(Storage, "在后台继续下载", "下载通知"),
    Metered(Storage, "仅在非计费网络下载", "流量 WiFi"),
    Extras(Storage, "同时缓存字幕和弹幕", "离线 下载"),
    Backup(Storage, "导入和导出设置", "备份 恢复 JSON"),
    Keys(Shortcuts, "电脑快捷键", "键盘 改键 小窗 刷新 F5"),
    Guide(Info, "首次启动说明", "新手 入门 欢迎 使用声明 免责声明 非官方声明 隐私 使用须知"),
    About(Info, "关于 ailiaili", "版本 更新 诊断 反馈 开源 许可 作者 $APP_AUTHOR_NAME $APP_AUTHOR_MID");

    fun matches(query: String, desktop: Boolean, loggedIn: Boolean, tray: Boolean, windows: Boolean): Boolean {
        val available = when (this) {
            Wheel, Decode, Keys, Grid -> desktop
            Audio -> desktop && windows
            Tray -> desktop && tray
            Live, Logout -> loggedIn
            Background, Metered -> !desktop
            else -> true
        }
        val index = "${section.title} $label $terms"
        return available && query.trim().split(' ').all { index.contains(it, ignoreCase = true) }
    }
}

internal fun SettingTarget.summary(prefs: AppSettings): String? = with(prefs) {
    when (this@summary) {
        SettingTarget.Start -> startupPage.label
        SettingTarget.Quality -> qnLabel(defaultQn)
        SettingTarget.Scale -> playerScale.label
        SettingTarget.Download -> if (downloadQuality == 0) "跟随播放" else qnLabel(downloadQuality)
        SettingTarget.Subtitle -> "${subtitleFontSp} sp"
        SettingTarget.Wheel -> "${wheelSpeedPercent}%"
        SettingTarget.Speed -> "${holdPlaybackSpeed.factor}×"
        SettingTarget.Proxy -> if (httpProxy.isBlank()) "直连" else "已配置"
        SettingTarget.Buffer -> if (bufferAuto) "自动" else "${networkCachingMs} ms"
        SettingTarget.Favorites -> if (favoriteGrid) "封面" else "列表"
        SettingTarget.Feed -> if (recommendSource == RecommendSource.Web) "网页版" else "App 端"
        SettingTarget.Next -> if (autoPlayNext) "开" else "关"
        SettingTarget.Sponsor -> if (sponsorBlock) "开" else "关"
        else -> null
    }
}

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun SettingsSearchLayout(
    prefs: AppSettings,
    loggedIn: Boolean,
    desktop: Boolean,
    tray: Boolean,
    windows: Boolean,
    choose: (SettingTarget) -> Unit,
    body: @Composable () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val state = rememberSaveableStateHolder()
    val results = remember(query, loggedIn, desktop, tray, windows) {
        if (query.isBlank()) emptyList() else SettingTarget.entries
            .filter { it.matches(query, desktop, loggedIn, tray, windows) }
            .sortedByDescending { it.label.contains(query.trim(), ignoreCase = true) }
    }
    fun close() {
        query = ""
        manager.clearFocus()
    }
    fun open(item: SettingTarget) {
        close()
        choose(item)
    }
    BackHandler(enabled = query.isNotEmpty() || focused) { close() }
    Column(Modifier.fillMaxSize().onPreviewKeyEvent { event ->
        when {
            event.type != KeyEventType.KeyDown -> false
            event.key == Key.Escape && (query.isNotEmpty() || focused) -> { close(); true }
            event.key == Key.F && (event.isCtrlPressed || event.isMetaPressed) -> { focus.requestFocus(); true }
            else -> false
        }
    }) {
        val fieldWidth = (LocalWindowSize.current.width * .62f).coerceAtMost(326.dp)
        AliStagePageHeader("设置", globalSearch = false) {
            BiliSearchField(
                query, { query = it }, onSearch = { results.firstOrNull()?.let(::open) },
                placeholder = "查找设置", accessibilityLabel = "查找设置", submitLabel = "前往",
                modifier = Modifier.width(fieldWidth).focusRequester(focus).onFocusChanged { focused = it.hasFocus }
                    .onPreviewKeyEvent { key ->
                        if (key.type == KeyEventType.KeyDown && key.key == Key.Enter && results.isNotEmpty()) {
                            open(results.first())
                            true
                        } else false
                    },
            )
        }
        AliStageBody(Modifier.weight(1f), maxWidth = 1080.dp) {
            AliTabContent(query.isBlank(), Modifier.fillMaxSize()) { showPages ->
                if (showPages) {
                    state.SaveableStateProvider("pages") { body() }
                } else if (results.isEmpty()) {
                    BiliEmptyState(
                        "没有匹配的设置", Modifier.fillMaxSize(),
                        message = "试试更短的关键词",
                        action = { BiliTextButton(onClick = ::close) { Text("清空搜索") } },
                    )
                } else {
                    val scroll = rememberLazyListState()
                    LaunchedEffect(query) { scroll.scrollToItem(0) }
                    val bottom = shellBottomClearance()
                    StageLazyColumn(
                        Modifier.fillMaxSize().padding(horizontal = 14.dp).smoothWheelScroll(scroll, LocalWheelSpeed.current),
                        state = scroll, contentPadding = PaddingValues(bottom = bottom + 18.dp),
                    ) {
                        item {
                            BiliSettingsNote("找到 ${results.size} 项设置")
                        }
                        items(results, key = { it.name }) { item ->
                            BiliSettingsRow(
                                item.label, icon = item.section.icon,
                                supporting = listOfNotNull(item.section.title, item.summary(prefs)).joinToString("  ·  "),
                                onClick = { open(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}
