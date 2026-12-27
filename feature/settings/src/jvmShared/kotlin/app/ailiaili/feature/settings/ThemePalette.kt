package app.ailiaili.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.ailiaili.core.designsystem.AppearanceGroup
import app.ailiaili.core.designsystem.accentHex
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.reduceAppearanceMotion

private data class ColorRole(val label: String, val token: String, val fill: Color, val ink: Color)

@Composable
internal fun ThemeColorPalette(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val roles = with(colors) {
        listOf(
            ColorRole("主色", "primary", primary, onPrimary),
            ColorRole("主色容器", "primaryContainer", primaryContainer, onPrimaryContainer),
            ColorRole("辅助色", "secondary", secondary, onSecondary),
            ColorRole("辅助色容器", "secondaryContainer", secondaryContainer, onSecondaryContainer),
            ColorRole("第三色", "tertiary", tertiary, onTertiary),
            ColorRole("第三色容器", "tertiaryContainer", tertiaryContainer, onTertiaryContainer),
        )
    }
    PreviewSection("主题色板", modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val paired = maxWidth >= 300.dp * LocalDensity.current.fontScale
            val progress = animateFloatAsState(
                if (paired) 1f else 0f,
                if (reduceAppearanceMotion()) snap() else aliSpring(),
                label = "palette-columns",
            )
            Layout(content = {
                roles.forEach { role ->
                    Column(
                        Modifier.background(role.fill).padding(horizontal = 4.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(role.label, color = role.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(role.token, color = role.ink, style = MaterialTheme.typography.labelSmall)
                        Text("#${role.fill.accentHex()}", color = role.ink, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }) { children, constraints ->
                val width = constraints.maxWidth
                val gap = 2.dp.roundToPx().coerceAtMost(width)
                val fraction = progress.value.coerceIn(0f, 1f)
                val cellWidth = lerp(width, (width - gap) / 2, fraction)
                val height = maxOf(112.dp.roundToPx(), children.maxOf { it.minIntrinsicHeight(cellWidth) })
                val stride = height + gap
                val cells = children.map { it.measure(Constraints.fixed(cellWidth, height)) }
                layout(width, lerp(cells.size * stride, cells.size / 2 * stride, fraction) - gap) {
                    cells.forEachIndexed { index, cell ->
                        val x = (index % 2) * (width - cellWidth)
                        val y = lerp(index * stride, index / 2 * stride, fraction)
                        cell.placeRelative(x, y)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThemeSurfaceLevels(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val levels = with(scheme) {
        listOf("最低" to surfaceContainerLowest, "低" to surfaceContainerLow, "容器" to surfaceContainer,
            "高" to surfaceContainerHigh, "最高" to surfaceContainerHighest)
    }
    PreviewSection("表面层级", modifier) {
        levels.forEachIndexed { index, (label, color) ->
            Row(Modifier.fillMaxWidth().background(color).padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text((index + 1).toString(), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                Text("#${color.accentHex()}", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PreviewSection(title: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppearanceGroup(title, modifier) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}
