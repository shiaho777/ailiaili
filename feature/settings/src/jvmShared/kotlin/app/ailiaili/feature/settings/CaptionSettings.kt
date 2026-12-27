package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.AppSettings
import app.ailiaili.feature.settings.resources.Res
import app.ailiaili.feature.settings.resources.summer_clouds
import org.jetbrains.compose.resources.painterResource

internal fun keywordTokens(raw: String) = raw.split('\n', '\r', ',', '，', ';', '；')
    .map { it.trim() }.filter { it.isNotEmpty() }.distinct()

internal fun keywordIssue(raw: String): String? {
    for (token in keywordTokens(raw)) {
        if (!token.startsWith("re:", ignoreCase = true)) continue
        val pattern = token.drop(3).trim()
        if (pattern.isEmpty() || runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.isFailure) {
            return "请检查正则表达式「${token.take(40)}」"
        }
    }
    return null
}

@Composable
internal fun SettingsPane.CaptionSettings() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(target) {
        tab = when (target) {
            SettingTarget.Subtitle -> 0
            SettingTarget.Appearance -> 1
            SettingTarget.Filter, SettingTarget.Delay, SettingTarget.Keywords -> 2
            else -> tab
        }
    }
    var opacity by remember(prefs.danmakuOpacityPercent) { mutableIntStateOf(prefs.danmakuOpacityPercent) }
    var area by remember(prefs.danmakuAreaPercent) { mutableIntStateOf(prefs.danmakuAreaPercent) }
    SettingsCard {
        DanmakuPreview(prefs, opacity, area, tab != 0)
        StageSegments(listOf("字幕", "弹幕", "过滤与同步"), tab, { tab = it }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp))
    }
    val defaults = remember { AppSettings() }
    StageSwap(tab, Modifier.fillMaxWidth()) { selected ->
        when (selected) {
            0 -> SettingsCard("字幕样式", Icons.Filled.ClosedCaption, anchor(SettingTarget.Subtitle), action = {
                BiliTextButton(onClick = {
                    update { it.copy(subtitleFontSp = defaults.subtitleFontSp, subtitleBottomPercent = defaults.subtitleBottomPercent) }
                }, enabled = prefs.subtitleFontSp != defaults.subtitleFontSp ||
                    prefs.subtitleBottomPercent != defaults.subtitleBottomPercent) { Text("还原样式") }
            }) {
                PrecisionSlider("字幕字号", prefs.subtitleFontSp, 12..36, " sp") { value ->
                    update { it.copy(subtitleFontSp = value) }
                }
                PrecisionSlider("距底部高度", prefs.subtitleBottomPercent, 0..40, "%") { value ->
                    update { it.copy(subtitleBottomPercent = value) }
                }
                BiliSettingsNote("在播放时选择字幕语言、开关和延迟")
            }
            1 -> SettingsCard("弹幕外观", Icons.Filled.ChatBubbleOutline, anchor(SettingTarget.Appearance)) {
                BiliSwitchRow("显示弹幕", prefs.danmakuEnabled, { on -> update { it.copy(danmakuEnabled = on) } })
                PrecisionSlider("显示区域", prefs.danmakuAreaPercent, 25..100, "%", preview = { area = it }) { value ->
                    update { it.copy(danmakuAreaPercent = value) }
                }
                PrecisionSlider("不透明度", prefs.danmakuOpacityPercent, 30..100, "%", preview = { opacity = it }) { value ->
                    update { it.copy(danmakuOpacityPercent = value) }
                }
                PrecisionSlider("同屏上限", prefs.danmakuMaxOnScreen, 10..80, " 条") { value ->
                    update { it.copy(danmakuMaxOnScreen = value) }
                }
                BiliSwitchRow("彩色弹幕", prefs.danmakuColorful, { on -> update { it.copy(danmakuColorful = on) } })
                BiliSwitchRow("弹幕文字底衬", prefs.danmakuPillBackground, { on -> update { it.copy(danmakuPillBackground = on) } })
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Filters() }
        }
    }
}

@Composable
private fun SettingsPane.Filters() {
    SettingsCard("弹幕过滤", Icons.Filled.FilterAlt, anchor(SettingTarget.Filter)) {
        BiliSwitchRow("智能屏蔽", prefs.danmakuSmartFilter, { on -> update { it.copy(danmakuSmartFilter = on) } },
            supporting = "过滤超长和刷屏弹幕")
        val types = listOf("滚动" to prefs.danmakuFilterScroll, "固定" to prefs.danmakuFilterFixed,
            "彩色" to prefs.danmakuFilterColorful, "高级" to prefs.danmakuFilterAdvanced)
        BiliSettingsLabel("显示的类型", supporting = if (types.none { it.second }) "所有类型都已隐藏" else null)
        FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            types.forEachIndexed { index, (label, enabled) ->
                BiliFilterChip(enabled, {
                    update {
                        when (index) {
                            0 -> it.copy(danmakuFilterScroll = !enabled)
                            1 -> it.copy(danmakuFilterFixed = !enabled)
                            2 -> it.copy(danmakuFilterColorful = !enabled)
                            else -> it.copy(danmakuFilterAdvanced = !enabled)
                        }
                    }
                }, label)
            }
        }
        EditSetting("弹幕关键词", prefs.danmakuBlockKeywords, "${keywordTokens(prefs.danmakuBlockKeywords).size} 条屏蔽规则",
            "每行一条，也可用逗号或分号分隔。正则表达式用 re: 开头。重复规则会合并。", anchor(SettingTarget.Keywords),
            multiline = true, validate = ::keywordIssue) { text ->
            update { it.copy(danmakuBlockKeywords = keywordTokens(text).joinToString("\n")) }
        }
    }
    SettingsCard("弹幕时间偏移", Icons.Filled.Schedule, anchor(SettingTarget.Delay)) {
        DanmakuDelayControl(prefs.danmakuDelayMs, { value -> update { it.copy(danmakuDelayMs = value) } },
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        BiliSettingsNote("只影响点播，直播弹幕保持实时")
    }
}

@Composable
private fun DanmakuPreview(prefs: AppSettings, opacity: Int, area: Int, showArea: Boolean) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
        .height(196.dp).clip(MaterialTheme.shapes.medium)) {
        Image(
            painterResource(Res.drawable.summer_clouds),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        if (showArea && prefs.danmakuEnabled) {
            val dash = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) }
            Canvas(Modifier.matchParentSize()) {
                val y = size.height * area / 100f
                drawLine(Color.White.copy(alpha = .8f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
            }
        }
        if (prefs.danmakuEnabled) {
            Row(Modifier.fillMaxWidth().padding(12.dp).alpha(opacity / 100f), horizontalArrangement = Arrangement.SpaceEvenly) {
                val measurer = rememberDanmakuTextMeasurer(4)
                if (prefs.danmakuFilterScroll) PreviewLabel(measurer, "67", Color.White, prefs.danmakuPillBackground)
                if (prefs.danmakuFilterFixed) PreviewLabel(measurer, "棍木", Color.White, prefs.danmakuPillBackground)
                if (prefs.danmakuFilterColorful) PreviewLabel(measurer, "老吴",
                    if (prefs.danmakuColorful) Color(0xFFFFE28A) else Color.White, prefs.danmakuPillBackground)
            }
        }
    }
}

@Composable
private fun PreviewLabel(measurer: DanmakuTextMeasurer, text: String, color: Color, pill: Boolean) {
    val label = remember(measurer, text, color) { measurer.measure(text, color) }
    val size = with(LocalDensity.current) { label.size.toSize().toDpSize() }
    Canvas(Modifier.padding(horizontal = 6.dp, vertical = 2.dp).size(size).semantics {
        this.text = AnnotatedString(text)
    }) {
        drawDanmaku(label, Offset.Zero, pill)
    }
}
