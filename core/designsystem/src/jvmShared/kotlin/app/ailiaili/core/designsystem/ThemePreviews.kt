package app.ailiaili.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiSelectFrame
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.rememberMochiHaptics

@Composable
fun ThemePreviews(settings: AppSettings, choose: (ThemeMode) -> Unit) {
    val seed = parseAccentHex(settings.accentHex)
    val wallpaper = platformDynamicAccent(false, settings.accentFollowSystem) != null
    @Composable
    fun colors(mode: ThemeMode) = appearanceColors(
        mode, seed, wallpaper, settings.backgroundTint, settings.appearance, animate = true,
    )
    val light = colors(ThemeMode.Light)
    val dark = colors(ThemeMode.Dark)
    val play = rememberVectorPainter(stageIcon("play", filled = true))
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ThemeMode.entries.forEach { mode ->
            val label = when (mode) {
                ThemeMode.System -> "跟随系统"
                ThemeMode.Light -> "浅色"
                ThemeMode.Dark -> "深色"
            }
            val active = settings.theme == mode
            val select = { if (!active) choose(mode) }
            Column(
                Modifier.weight(1f).clearAndSetSemantics {
                    role = Role.RadioButton
                    contentDescription = label
                    selected = active
                    onClick { select(); true }
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                MochiSelectFrame(active, select, Modifier.widthIn(max = 98.dp).fillMaxWidth(.88f).aspectRatio(.62f), 20.dp) {
                    Canvas(Modifier.fillMaxSize()) {
                        when (mode) {
                            ThemeMode.Light -> screen(light, play)
                            ThemeMode.Dark -> screen(dark, play)
                            ThemeMode.System -> {
                                screen(light, play)
                                clipRect(left = size.width * .5f) { screen(dark, play) }
                            }
                        }
                    }
                }
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                MochiSelectionCheck(active)
            }
        }
    }
}

private fun DrawScope.screen(colors: ColorScheme, play: Painter) = with(colors) {
    val w = size.width
    val h = size.height
    fun tile(x: Float, y: Float, width: Float, height: Float, color: Color) {
        drawRoundRect(color, Offset(x * w, y * h), Size(width * w, height * h), CornerRadius(w * .055f))
    }
    drawRect(background)
    tile(.1f, .09f, .8f, .072f, surfaceContainerHighest)
    tile(.1f, .21f, .8f, .29f, primaryContainer)
    val side = w * .22f
    translate((w - side) / 2, .355f * h - side / 2) {
        with(play) { draw(Size(side, side), colorFilter = ColorFilter.tint(onPrimaryContainer)) }
    }
    tile(.1f, .56f, .7f, .036f, onSurface)
    tile(.1f, .64f, .42f, .028f, onSurfaceVariant)
    tile(.1f, .74f, .36f, .17f, secondaryContainer)
    tile(.54f, .74f, .36f, .17f, tertiaryContainer)
}

@Composable
fun ThemeCompletion(summary: String) {
    val colors = MaterialTheme.colorScheme
    val check = rememberVectorPainter(stageIcon("check"))
    val haptics = rememberMochiHaptics(MochiHapticProfile.Rich)
    val reduce = mochiReduceMotion()
    val ring = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    val scale = remember { Animatable(.7f) }
    LaunchedEffect(reduce) {
        if (reduce) {
            scale.snapTo(1f)
            ring.snapTo(1f)
            tick.snapTo(1f)
        } else {
            delay(260)
            launch { scale.animateTo(1f, spring(dampingRatio = .42f, stiffness = 260f)) }
            ring.animateTo(1f, tween(520))
            haptics.confirm()
            tick.animateTo(1f, tween(300))
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.padding(16.dp).size(112.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
            val stroke = 5.dp.toPx()
            val diameter = size.minDimension - stroke
            drawCircle(colors.primary.copy(alpha = tick.value), diameter / 2)
            drawArc(colors.primary, -90f, 360f * ring.value, false, Offset(stroke / 2, stroke / 2),
                Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
            val side = size.minDimension * .62f
            translate(center.x - side / 2, center.y - side / 2) {
                clipRect(right = side * tick.value) {
                    with(check) { draw(Size(side, side), colorFilter = ColorFilter.tint(colors.onPrimary)) }
                }
            }
        }
        Text("准备就绪", style = MaterialTheme.typography.headlineLarge, color = colors.onSurface, modifier = Modifier.aliAppear())
        MochiBlurText(summary, color = colors.primary, style = MaterialTheme.typography.titleLarge, contentAlignment = Alignment.Center)
        Text("随时可以在「设置 → 外观」中修改。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}
