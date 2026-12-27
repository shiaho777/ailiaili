package app.ailiaili

import app.ailiaili.core.designsystem.StageOverlayWhen
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import app.ailiaili.core.data.APP_ISSUES_URL
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.DesktopHost
import app.ailiaili.core.designsystem.ExternalLinkDialog
import app.ailiaili.core.designsystem.themeIconPalette
import app.ailiaili.core.designsystem.BiliTheme
import app.ailiaili.core.designsystem.DesktopOverlayLayers
import app.ailiaili.core.designsystem.InstallBiliImages
import app.ailiaili.core.designsystem.appIconPainter
import app.ailiaili.core.designsystem.biliPageColor
import app.ailiaili.core.player.DesktopPlayback
import app.ailiaili.feature.home.StartupRecommendations
import app.ailiaili.feature.settings.prepareDesktopControls
import kotlin.math.roundToInt
import java.awt.Dimension
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.SystemTray
import java.awt.Toolkit
import java.util.prefs.Preferences

fun main() {
    if (!SingleInstance.tryAcquire()) return
    UiWatchdog.start()
    AppGraph.init()
    StartupRecommendations.start(AppGraph.repo)
    val playbackSettings = AppGraph.repo.settings.value
    DesktopPlayback.warmUp(playbackSettings.desktopHighQualityAudio, playbackSettings.desktopHardwareDecoding)
    application {
        DesktopHost.exit = ::exitApplication
        // 创建窗口前先按主屏工作区夹一次，避免小屏 / 竖屏副屏上先出现一个超出屏幕的窗口。
        val workArea = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
        val windowPrefs = remember { Preferences.userRoot().node("app/ailiaili/window") }
        val savedWidth = windowPrefs.getInt("width", 0)
        val savedHeight = windowPrefs.getInt("height", 0)
        val savedX = windowPrefs.getInt("x", Int.MIN_VALUE)
        val savedY = windowPrefs.getInt("y", Int.MIN_VALUE)
        val screens = remember {
            GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
                .map { it.defaultConfiguration.bounds }
        }
        val positionVisible = savedX != Int.MIN_VALUE && savedY != Int.MIN_VALUE &&
            screens.any { it.intersects(Rectangle(savedX, savedY, 160, 120)) }
        val state = rememberWindowState(
            position = if (positionVisible) WindowPosition(savedX.dp, savedY.dp) else WindowPosition.PlatformDefault,
            width = (savedWidth.takeIf { it in 720..4000 } ?: minOf(1280, workArea.width)).dp,
            height = (savedHeight.takeIf { it in 480..3000 } ?: minOf(800, workArea.height)).dp,
        )
        fun saveWindowSize() {
            if (state.placement != WindowPlacement.Floating) return
            runCatching {
                windowPrefs.putInt("width", state.size.width.value.roundToInt())
                windowPrefs.putInt("height", state.size.height.value.roundToInt())
                if (state.position.isSpecified) {
                    windowPrefs.putInt("x", state.position.x.value.roundToInt())
                    windowPrefs.putInt("y", state.position.y.value.roundToInt())
                }
            }
        }
        val settings by AppGraph.repo.settings.collectAsState()
        val icon = appIconPainter(remember(settings.accentHex, settings.appearance.nothingPalette) {
            themeIconPalette(settings.accentHex, settings.appearance.nothingPalette)
        })
        val trayOk = remember { SystemTray.isSupported() }
        val trayState = rememberTrayState()
        var feedback by remember { mutableStateOf(false) }
        var visible by remember { mutableStateOf(true) }
        var miniPlayerActive by remember { mutableStateOf(false) }
        val mainWindowVisible = visible && !miniPlayerActive
        fun showMain() {
            visible = true
            DesktopHost.restoreMiniPlayer?.invoke()
        }
        fun hideMain() {
            // 不弹「仍在后台运行」气泡：收进托盘是用户主动操作，无需系统通知打扰。
            visible = false
        }
        DesktopHost.showWindow = { showMain() }
        DesktopHost.hideWindow = { hideMain() }
        DesktopHost.setMiniPlayerActive = { active ->
            if (miniPlayerActive && !active) visible = true
            miniPlayerActive = active
        }
        // 开播提醒走托盘气泡；无托盘的环境（部分 Linux）静默跳过。
        if (trayOk) {
            app.ailiaili.core.data.DesktopNotify.send = { title, message ->
                trayState.sendNotification(
                    androidx.compose.ui.window.Notification(title, message, androidx.compose.ui.window.Notification.Type.Info),
                )
            }
        }
        if (trayOk) {
            Tray(
                icon = icon,
                state = trayState,
                tooltip = "ailiaili",
                onAction = { showMain() },
            ) {
                Item("显示主界面", onClick = { showMain() })
                Item("最小化到托盘", onClick = { hideMain() })
                Separator()
                Item("反馈问题", onClick = { showMain(); feedback = true })
                Item("退出", onClick = {
                    saveWindowSize()
                    exitApplication()
                })
            }
        }
        Window(
            onCloseRequest = {
                saveWindowSize()
                val closeToTray = AppGraph.repo.settings.value.closeToTray
                if (closeToTray && trayOk) hideMain() else exitApplication()
            },
            state = state,
            visible = mainWindowVisible,
            title = "ailiaili",
            icon = icon,
        ) {
            // 竖屏副屏 / 小屏：初始窗口不能比工作区还大，否则右侧按钮会跑到屏幕外。
            // AWT 的窗口尺寸和 screen bounds 都是逻辑点（HiDPI 下由系统自行缩放），
            // 所以这里直接用点值，不要再乘屏幕缩放。
            LaunchedEffect(Unit) {
                val gc = window.graphicsConfiguration
                val insets = Toolkit.getDefaultToolkit().getScreenInsets(gc)
                val workWidthUnits = gc.bounds.width - insets.left - insets.right
                val workHeightUnits = gc.bounds.height - insets.top - insets.bottom
                val workWidth = workWidthUnits.dp
                val workHeight = workHeightUnits.dp
                window.minimumSize = Dimension(
                    minOf(720, workWidthUnits),
                    minOf(480, workHeightUnits),
                )
                if (state.size.width > workWidth || state.size.height > workHeight) {
                    state.size = DpSize(
                        minOf(state.size.width, workWidth),
                        minOf(state.size.height, workHeight),
                    )
                }
            }
            var backdrop by remember { mutableStateOf(java.awt.Color(0xFA, 0xFA, 0xFC)) }
            fun paintBackdrop(color: java.awt.Color) {
                window.background = color
                window.contentPane.background = color
                window.contentPane.components.forEach { it.background = color }
            }
            DesktopHost.fullscreen = { on ->
                state.placement = if (on) WindowPlacement.Fullscreen else WindowPlacement.Floating
                paintBackdrop(if (on) java.awt.Color.BLACK else backdrop)
            }
            DesktopHost.windowWorkArea = {
                val graphics = window.graphicsConfiguration
                val bounds = graphics.bounds
                val insets = Toolkit.getDefaultToolkit().getScreenInsets(graphics)
                Rectangle(
                    bounds.x + insets.left, bounds.y + insets.top,
                    bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom,
                )
            }
            LaunchedEffect(mainWindowVisible) {
                if (mainWindowVisible) {
                    val state = window.extendedState
                    if (state and Frame.ICONIFIED != 0) window.extendedState = state and Frame.ICONIFIED.inv()
                    window.toFront()
                    window.requestFocus()
                }
            }
            DisposableEffect(Unit) { onDispose { saveWindowSize() } }
            LaunchedEffect(Unit) { prepareDesktopControls() }
            InstallBiliImages()
            BiliTheme(settings) {
                val page = biliPageColor()
                LaunchedEffect(page) {
                    val awt = java.awt.Color(page.red, page.green, page.blue)
                    backdrop = awt
                    paintBackdrop(awt)
                }
                DesktopOverlayLayers {
                    AppRoot()
                    StageOverlayWhen(feedback) { ExternalLinkDialog("反馈问题", APP_ISSUES_URL, { feedback = false }) }
                }
            }
        }
    }
}
