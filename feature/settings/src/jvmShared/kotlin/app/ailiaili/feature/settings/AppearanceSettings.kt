package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsPane.AppearanceSettings() {
    val appearance = prefs.appearance
    val transition = rememberAppearanceTransition()
    val wallpaper = canFollowSystemAccent() && !appearance.nothingPalette
    val monet = wallpaper && prefs.accentFollowSystem
    var reviewing by rememberSaveable { mutableStateOf(false) }
    fun change(transform: (AppearanceOptions) -> AppearanceOptions) {
        update { it.copy(appearance = transform(it.appearance)) }
    }
    AppearanceGroup("配色", anchor(SettingTarget.Theme)) {
        AppearanceChoice("模式", listOf("跟随系统", "浅色", "深色"), prefs.theme.ordinal) { index ->
            val mode = ThemeMode.entries[index]
            transition(mode) { update { it.copy(theme = mode) } }
        }
        StageReveal(wallpaper) {
            WallpaperSwitch(prefs, update)
        }
        StageReveal(!appearance.nothingPalette) {
            AppearanceChoice("取色算法", listOf("Tonal", "Expressive", "Vibrant", "Neutral"), appearance.palette.ordinal) { index ->
                change { it.copy(palette = ThemePalette.entries[index]) }
            }
        }
        AppearanceSwitch("纯黑背景", appearance.pureBlack, { enabled ->
            change { it.copy(pureBlack = enabled) }
        }, supporting = "深色模式下将页面背景设为纯黑")
    }
    AppearanceGroup("外观", anchor(SettingTarget.Style)) {
        AppearanceSwitch("Nothing 配色", appearance.nothingPalette, { enabled ->
            transition(null) { change { it.copy(nothingPalette = enabled) } }
        }, supporting = "使用中性底色和红色强调色")
        AppearanceSwitch("衬线体标题", appearance.serifTitles, { enabled ->
            transition(null) { change { it.copy(serifTitles = enabled) } }
        }, supporting = "仅标题使用衬线体")
        HeaderChoice(prefs, update)
        if (!desktop) {
            AppearanceSwitch("预测性返回", appearance.predictiveBack, { enabled ->
                change { it.copy(predictiveBack = enabled) }
            }, supporting = "从屏幕边缘滑动时预览上一页")
        }
    }
    StageSwap(appearance.nothingPalette, anchor(SettingTarget.Accent).fillMaxWidth()) { nothingPalette ->
        if (!nothingPalette) {
            AppearanceGroup("主题色", Modifier, if (monet) "选择色块后停止系统取色，保留当前明暗模式。" else null) {
                ThemeAccentSettings(
                    prefs.accentHex, prefs.customAccentHex, monet, prefs.backgroundTint,
                    { hex, system, tint -> update { it.withAccent(hex, system, tint) } },
                    paletteStyle = appearance.palette,
                )
            }
        } else {
            BiliSettingsRow("主题色", Modifier, supporting = "关闭 Nothing 配色后可自选主题色",
                onClick = { transition(null) { change { it.copy(nothingPalette = false) } } })
        }
    }
    val size = LocalWindowSize.current
    val compact = size.width < 600.dp || size.height < 600.dp
    AppearanceGroup("显示模式", anchor(SettingTarget.Navigation), when {
        appearance.layout == LayoutMode.Phone -> "手机布局使用底栏和单栏播放页。"
        compact -> "当前窗口使用底栏。侧栏偏好在宽度和高度均达到 600 dp 时生效。"
        size.width < 840.dp -> "宽侧栏在窗口宽度达到 840 dp 时生效。"
        else -> null
    }) {
        AppearanceChoice("布局", listOf("自动", "手机", "平板"), appearance.layout.ordinal) { index ->
            change { it.copy(layout = LayoutMode.entries[index]) }
        }
        StageReveal(appearance.layout != LayoutMode.Phone) {
            Column {
                AppearancePicker("导航", listOf("自动", "底栏", "窄侧栏", "宽侧栏"), appearance.navigation.ordinal) { index ->
                    change { it.copy(navigation = NavigationStyle.entries[index]) }
                }
            }
        }
        SmallestWidthRow(appearance.smallestWidth) { width -> change { it.copy(smallestWidth = width) } }
    }
    AppearanceGroup("引导", anchor(SettingTarget.AppearanceGuide)) {
        AppearanceGuideRow { reviewing = true }
        AppearanceSwitch("下次启动时显示", appearance.replayGuide, { enabled ->
            change { it.copy(replayGuide = enabled) }
        }, supporting = "下次打开应用时再选择一次外观")
    }
    AliStageSheet({ reviewing = false }, expanded = reviewing, large = true) {
        AppearanceRevealHost {
            AppearanceGuide(prefs, update) { reviewing = false }
        }
    }
    FontSettings()
    ThemeColorPalette(anchor(SettingTarget.Palette))
    ThemeSurfaceLevels(anchor(SettingTarget.Surfaces))
}

@Composable
private fun SettingsPane.FontSettings() {
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val path = prefs.fontPath
    val current = when {
        path.isBlank() -> "MiSans"
        path == SystemUiFontPath -> "系统默认"
        loadFontFamily(path) == null -> "MiSans（原字体不可用）"
        else -> File(path).nameWithoutExtension
    }
    fun importFont(file: File? = null) {
        if (busy) return
        scope.launch {
            busy = true
            try {
                val picked = if (file == null) pickFontFile() ?: return@launch else null
                val saved = withContext(ioDispatcher) {
                    val name = (file?.name ?: requireNotNull(picked).name).substringAfterLast('/').substringAfterLast('\\')
                    require(name.substringAfterLast('.').lowercase() in listOf("otf", "ttf", "ttc"))
                    val bytes = file?.let { readImportFile(it, ImportKind.Font) } ?: requireNotNull(picked).bytes
                    val folder = AppFile(appFontDir(), java.util.UUID.nameUUIDFromBytes(bytes).toString())
                    folder.mkdirs()
                    val dest = AppFile(folder, name)
                    if (!dest.exists()) dest.writeBytes(bytes)
                    if (loadFontFamily(dest.absolutePath) == null) {
                        dest.deleteRecursively()
                        error("字体加载失败")
                    }
                    dest.absolutePath
                }
                update { it.copy(fontPath = saved) }
                picking = false
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ImportTooLarge) {
                QuickActions.showToast(e.message.orEmpty())
            } catch (_: Exception) {
                QuickActions.showToast("无法加载此字体，请选择有效的字体文件")
            } finally { busy = false }
        }
    }
    SettingsCard("界面字体", Icons.Filled.TextFields, anchor(SettingTarget.Font), action = {
        BiliTextButton(onClick = { importFont() }, enabled = !busy) { Text(if (busy) "导入中…" else "导入字体") }
    }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Aa", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(current, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                Text("视频标题、弹幕与数字 0123456789", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val labels = if (desktop) listOf("MiSans", "系统默认", "更多字体") else listOf("MiSans", "系统默认")
        AliStageTabs(labels, when (path) {
            "" -> 0
            SystemUiFontPath -> 1
            else -> if (desktop) 2 else -1
        }, { index ->
            if (index == 2) picking = true else update { it.copy(fontPath = if (index == 0) "" else SystemUiFontPath) }
        }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), underline = true)
    }
    StageOverlayWhen(picking) {
        var query by remember { mutableStateOf("") }
        val fonts by produceState<List<String>?>(null) { value = withContext(ioDispatcher) { systemFontFiles() } }
        val matches = remember(query, fonts) { fonts.orEmpty().filter { File(it).name.contains(query.trim(), true) } }
        val scroll = rememberLazyListState()
        LaunchedEffect(query) { scroll.scrollToItem(0) }
        AliStageDialog(
            onDismissRequest = { picking = false },
            heading = "选择系统字体",
            primary = StageAction("取消") { picking = false },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BiliSearchField(query, { query = it }, null, "搜索字体名称", Modifier.fillMaxWidth(), autoFocus = true)
                    AliTabContent((fonts == null) to matches.isEmpty(), Modifier.fillMaxWidth()) {
                        when {
                            fonts == null -> BiliLoadingState(Modifier.fillMaxWidth(), "正在读取字体…")
                            matches.isEmpty() -> BiliEmptyState("没有匹配的字体", Modifier.fillMaxWidth())
                            else -> StageLazyColumn(Modifier.heightIn(max = 320.dp), state = scroll) {
                                items(matches, key = { it }) { candidate ->
                                    val file = File(candidate)
                                    AliStageMenuOption(file.nameWithoutExtension, file.name == File(path).name) { importFont(file) }
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}
