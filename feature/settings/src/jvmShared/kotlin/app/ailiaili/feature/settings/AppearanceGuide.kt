package app.ailiaili.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.canFollowSystemAccent
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*

@Composable
internal fun WallpaperSwitch(prefs: AppSettings, update: UpdateSettings) {
    AppearanceSwitch("跟随壁纸取色", prefs.accentFollowSystem, { enabled ->
        update { it.copy(accentFollowSystem = enabled) }
    }, supporting = "使用系统配色，保留当前明暗模式")
}

@Composable
internal fun HeaderChoice(prefs: AppSettings, update: UpdateSettings) {
    val transition = rememberAppearanceTransition()
    AppearancePicker("顶栏样式", listOf("无渐隐", "实色渐隐", "半透明渐隐"), prefs.appearance.headerStyle.ordinal) { index ->
        transition(null) { update { it.copy(appearance = it.appearance.copy(headerStyle = HeaderStyle.entries[index])) } }
    }
}

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun AppearanceGuide(prefs: AppSettings, update: ((AppSettings) -> AppSettings) -> Unit, onFinish: () -> Unit) {
    var done by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val transition = rememberAppearanceTransition()
    val colors = MaterialTheme.colorScheme
    val wallpaper = canFollowSystemAccent() && !prefs.appearance.nothingPalette
    val monet = wallpaper && prefs.accentFollowSystem
    BackHandler { if (done) done = false else onFinish() }
    Box(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
            StageSwap(done, Modifier.weight(1f).fillMaxWidth()) { ready ->
                if (ready) {
                    val shade = when (prefs.theme) {
                        ThemeMode.System -> "跟随系统"
                        ThemeMode.Light -> "浅色"
                        ThemeMode.Dark -> "深色"
                    }
                    val palette = when {
                        prefs.appearance.nothingPalette -> "Nothing"
                        monet -> "壁纸取色"
                        else -> "#${(parseAccentHex(prefs.accentHex) ?: DefaultThemeSeed).accentHex()}"
                    }
                    ThemeCompletion("$shade · $palette")
                } else {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll, flingBehavior = appearanceFlingBehavior()).padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Text("选择外观", style = MaterialTheme.typography.headlineLarge, color = colors.onSurface, modifier = Modifier.aliAppear())
                        ThemePreviews(prefs) { mode -> transition(mode) { update { it.copy(theme = mode) } } }
                        if (!prefs.appearance.nothingPalette) {
                            AppearanceGroup("主题色", Modifier.aliAppear()) {
                                if (wallpaper) WallpaperSwitch(prefs, update)
                                ThemeSeedPicker(
                                    if (monet) null else parseAccentHex(prefs.accentHex) ?: DefaultThemeSeed,
                                    prefs.appearance.palette,
                                ) { color -> update { it.withAccent(color.accentHex(), false) } }
                            }
                        }
                        AppearanceGroup("界面", Modifier.aliAppear()) {
                            AppearanceSwitch("衬线体标题", prefs.appearance.serifTitles, { enabled ->
                                transition(null) { update { it.copy(appearance = it.appearance.copy(serifTitles = enabled)) } }
                            }, supporting = "仅标题使用衬线体")
                            HeaderChoice(prefs, update)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BiliTextButton({ if (done) done = false else onFinish() }) { Text(if (done) "上一步" else "跳过") }
                BiliPrimaryButton({ if (done) onFinish() else done = true }) { Text(if (done) "开始使用" else "下一步") }
            }
        }
    }
}
