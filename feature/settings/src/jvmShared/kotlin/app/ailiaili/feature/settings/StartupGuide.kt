package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.APP_VERSION

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun StartupGuide(statement: String, onDismiss: () -> Unit, onAccept: (() -> Unit)? = null) {
    var reading by rememberSaveable { mutableStateOf(false) }
    val back = { if (reading) reading = false else onDismiss() }
    val content: @Composable () -> Unit = {
        GuideArticle(statement, reading, { reading = it }, onDismiss, onAccept)
    }
    if (onAccept == null) {
        AliStageSheet(onDismiss, large = true) {
            BackHandler(enabled = reading) { back() }
            content()
        }
    } else {
        BackHandler { back() }
        content()
    }
}

@Composable
private fun GuideArticle(
    statement: String,
    reading: Boolean,
    read: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onAccept: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .5f
    val ink = if (dark) Color.White else colors.onSurface
    val review = onAccept == null
    val articleScroll = rememberScrollState()
    val statementScroll = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        Modifier.fillMaxSize().background(if (review) colors.surfaceContainer else colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .onPreviewKeyEvent {
                if (reading && it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                    read(false)
                    true
                } else false
            },
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth >= 600.dp && maxHeight >= 500.dp
        val short = maxHeight < 440.dp
        val margin = if (wide) 20.dp else 0.dp
        val textWidth = (maxWidth - margin * 2) / LocalDensity.current.fontScale
        val compact = textWidth < 340.dp
        val narrow = textWidth < 240.dp
        val inset = when {
            narrow -> 10.dp
            wide -> 36.dp
            else -> 20.dp
        }
        StageSurface(
            modifier = Modifier.padding(margin).widthIn(max = 688.dp).fillMaxWidth().aliAppear(.98f)
                .then(if (wide) Modifier.heightIn(max = 700.dp) else Modifier),
            color = if (review) colors.surfaceContainer else colors.surface,
            shape = if (short && !review) RectangleShape else MaterialTheme.shapes.extraLarge,
        ) {
            Column(Modifier.stageHeight().padding(horizontal = inset)) {
                StageSwap(reading, Modifier.weight(1f, fill = false).fillMaxWidth()) { showStatement ->
                    if (showStatement) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                AliStageIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回首次启动说明", { read(false) })
                                Text("完整使用声明", Modifier.semantics { heading() }, color = ink,
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            BiliHorizontalDivider(color = colors.outlineVariant)
                            StatementText(statement, statementScroll, Modifier.weight(1f).fillMaxWidth())
                        }
                    } else {
                        Column(
                            Modifier.fillMaxWidth()
                                .smoothWheelScroll(articleScroll, LocalWheelSpeed.current).verticalScroll(articleScroll, flingBehavior = appearanceFlingBehavior())
                                .padding(top = if (wide) 30.dp else 16.dp, bottom = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!narrow) {
                                    Image(appIconPainter(), null, Modifier.size(34.dp))
                                    Spacer(Modifier.width(12.dp))
                                }
                                Text("首次启动说明", Modifier.weight(1f), color = ink, style = MaterialTheme.typography.titleSmall)
                                Text("v$APP_VERSION", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (!short) {
                                Spacer(Modifier.height(20.dp))
                                WelcomeCover(dark, Modifier.fillMaxWidth().aspectRatio(if (wide) 3.75f else 2.6f))
                            }
                            Spacer(Modifier.height(if (wide) 26.dp else 20.dp))
                            Text("欢迎使用 ailiaili", Modifier.semantics { heading() }, color = ink, fontWeight = FontWeight.Bold,
                                style = when {
                                    narrow -> MaterialTheme.typography.titleLarge
                                    wide -> MaterialTheme.typography.headlineLarge
                                    else -> MaterialTheme.typography.headlineMedium
                                })
                            Spacer(Modifier.height(14.dp))
                            Text("不登录也能搜索和观看公开视频。扫码登录后，登录凭据只保存在本机。",
                                color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, lineHeight = 27.sp)
                            Spacer(Modifier.height(10.dp))
                            Text("这是哔哩哔哩的非官方客户端，仅供个人学习与研究。请遵守平台规则，尊重版权。",
                                color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, lineHeight = 27.sp)
                            BiliTextButton(onClick = { read(true) }, contentPadding = PaddingValues(0.dp)) {
                                Text("查看完整声明", color = ink)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp), tint = ink)
                            }
                        }
                    }
                }
                BiliHorizontalDivider(color = colors.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = if (short) 4.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (reading || !review) {
                        BiliTextButton(onClick = { if (reading) read(false) else onDismiss() }, contentPadding = PaddingValues(0.dp)) {
                            Text(when {
                                reading -> "返回说明"
                                compact -> "退出"
                                else -> "不同意并退出"
                            }, color = colors.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    BiliPrimaryButton(onClick = {
                        if (onAccept == null) onDismiss() else {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onAccept()
                        }
                    },
                        contentPadding = PaddingValues(horizontal = if (narrow) 10.dp else 20.dp),
                    ) {
                        Text(when {
                            review -> "关闭"
                            compact -> "同意并开始"
                            else -> "同意声明并开始"
                        }, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementText(statement: String, scroll: ScrollState, modifier: Modifier) {
    val paragraphs = remember(statement) { statement.trim().split("\n\n") }
    SelectionContainer(modifier.smoothWheelScroll(scroll, LocalWheelSpeed.current).verticalScroll(scroll, flingBehavior = appearanceFlingBehavior())) {
        Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            paragraphs.forEach { paragraph ->
                val title = paragraph.firstOrNull()?.isDigit() == true
                Text(paragraph, if (title) Modifier.padding(top = 6.dp).semantics { heading() } else Modifier,
                    style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    color = if (title) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (title) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
