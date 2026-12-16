package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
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
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .36f
    val palette = if (dark) AccentPalette(colors.primary, colors.primaryContainer)
        else AccentPalette(colors.primaryContainer, colors.primary)
    SettingsCard("应用主题", Icons.Filled.Contrast, anchor(SettingTarget.Theme)) {
        ModePicker(prefs.theme, palette, prefs.backgroundTint) { mode -> update { it.copy(theme = mode) } }
    }
    SettingsCard(modifier = anchor(SettingTarget.Accent)) {
        ThemeAccentSettings(
            prefs.accentHex, prefs.customAccentHex, prefs.accentFollowSystem, prefs.backgroundTint,
            { hex, system, tint -> update { it.withAccent(hex, system, tint) } },
        )
    }
    FontSettings()
}

@Composable
internal fun ModePicker(mode: ThemeMode, palette: AccentPalette, tint: BackgroundTint, choose: (ThemeMode) -> Unit) {
    val light = remember(palette, tint) { palette.colorScheme(false, tint) }
    val dark = remember(palette, tint) { palette.colorScheme(true, tint) }
    val colors = MaterialTheme.colorScheme
    val modes = ThemeMode.entries
    AliLinkedTabs(
        count = modes.size, selected = mode.ordinal, onSelect = { choose(modes[it]) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
        itemSpacing = 4.dp, itemShape = MaterialTheme.shapes.medium, indicatorCorner = 14.dp,
    ) { index, active ->
        val option = modes[index]
        Column(Modifier.fillMaxWidth().padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val edge = if (active) colors.primary else colors.outlineVariant.copy(alpha = .65f)
            Canvas(Modifier.fillMaxWidth().height(if (LocalWindowForm.current.useRail) 94.dp else 60.dp)
                .clip(MaterialTheme.shapes.small).border(if (active) 2.dp else 1.dp, edge, MaterialTheme.shapes.small)) {
                if (option != ThemeMode.Dark) miniature(light)
                if (option == ThemeMode.Dark) miniature(dark)
                if (option == ThemeMode.System) clipRect(left = size.width * .5f) { miniature(dark) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (active) Icon(Icons.Filled.CheckCircle, null, Modifier.size(15.dp), tint = colors.primary)
                Text(when (option) {
                    ThemeMode.System -> "跟随系统"
                    ThemeMode.Light -> "浅色"
                    ThemeMode.Dark -> "深色"
                }, style = MaterialTheme.typography.labelLarge, color = if (active) colors.primary else colors.onSurfaceVariant)
            }
        }
    }
}

private fun DrawScope.miniature(colors: ColorScheme) {
    val w = size.width
    val h = size.height
    fun block(x: Float, y: Float, width: Float, height: Float, color: Color) {
        drawRoundRect(color, Offset(x * w, y * h), Size(width * w, height * h), CornerRadius(h * .04f))
    }
    drawRect(colors.background)
    drawRect(colors.surface, size = Size(.23f * w, h))
    block(.04f, .12f, .11f, .055f, colors.primary)
    repeat(4) { i ->
        block(.04f, .29f + i * .14f, .15f, .07f, if (i == 0) colors.primary else colors.outlineVariant)
    }
    block(.29f, .105f, .35f, .09f, colors.surface)
    drawCircle(colors.primary, h * .05f, Offset(w * .89f, h * .15f))
    repeat(2) { i ->
        val x = .29f + i * .35f
        block(x, .28f, .31f, .38f, colors.primary.copy(alpha = if (i == 0) .30f else .15f))
        val center = Offset((x + .155f) * w, h * .47f)
        val r = minOf(h * .075f, w * .045f)
        drawPath(Path().apply {
            moveTo(center.x - r * .65f, center.y - r)
            lineTo(center.x + r, center.y)
            lineTo(center.x - r * .65f, center.y + r)
            close()
        }, colors.primary)
        block(x, .73f, .27f, .05f, colors.onSurface.copy(alpha = .78f))
        block(x, .84f, .17f, .035f, colors.onSurfaceVariant.copy(alpha = .45f))
    }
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
        TextButton(onClick = { importFont() }, enabled = !busy) { Text(if (busy) "导入中…" else "导入字体") }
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
        }, Modifier.fillMaxWidth().padding(horizontal = 12.dp))
    }
    if (picking) {
        var query by remember { mutableStateOf("") }
        val fonts by produceState<List<String>?>(null) { value = withContext(ioDispatcher) { systemFontFiles() } }
        val matches = remember(query, fonts) { fonts.orEmpty().filter { File(it).name.contains(query.trim(), true) } }
        val scroll = rememberLazyListState()
        LaunchedEffect(query) { scroll.scrollToItem(0) }
        AliStageDialog(
            onDismissRequest = { picking = false },
            title = { Text("选择系统字体") },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("取消") } },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BiliSearchField(query, { query = it }, null, "搜索字体名称", Modifier.fillMaxWidth(), autoFocus = true)
                    if (fonts == null) Text("正在读取字体…") else if (matches.isEmpty()) Text("没有匹配的字体")
                    LazyColumn(Modifier.heightIn(max = 320.dp), state = scroll) {
                        items(matches) { candidate ->
                            val file = File(candidate)
                            AliStageMenuOption(file.nameWithoutExtension, file.name == File(path).name) { importFont(file) }
                        }
                    }
                }
            },
        )
    }
}
