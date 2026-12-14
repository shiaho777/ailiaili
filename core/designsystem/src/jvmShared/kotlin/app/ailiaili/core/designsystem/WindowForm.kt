package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

enum class WidthClass { Compact, Medium, Expanded }

@Immutable
data class WindowForm(
    val widthClass: WidthClass,
    /** 手机竖屏、很窄的窗口：底栏。平板和电脑：侧栏。横屏手机高度不够，仍用底栏。 */
    val useRail: Boolean,
    /** 电脑和横屏大平板：左边视频，右边简介评论。 */
    val splitPlayer: Boolean,
) {
    val gridMin: Dp get() = when (widthClass) {
        WidthClass.Compact -> 140.dp
        WidthClass.Medium -> 188.dp
        WidthClass.Expanded -> 248.dp
    }

    companion object {
        fun from(width: Dp, height: Dp): WindowForm {
            val widthClass = when {
                width < 600.dp -> WidthClass.Compact
                width < 840.dp -> WidthClass.Medium
                else -> WidthClass.Expanded
            }
            return WindowForm(
                widthClass = widthClass,
                useRail = widthClass != WidthClass.Compact && height >= 600.dp,
                splitPlayer = widthClass == WidthClass.Expanded && height >= 560.dp,
            )
        }
    }
}

val LocalWindowForm = compositionLocalOf { WindowForm.from(411.dp, 891.dp) }

val LocalWindowSize = compositionLocalOf { DpSize(411.dp, 891.dp) }

@Composable
fun ProvideWindowForm(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val form = remember(maxWidth, maxHeight) { WindowForm.from(maxWidth, maxHeight) }
        val size = remember(maxWidth, maxHeight) { DpSize(maxWidth, maxHeight) }
        CompositionLocalProvider(
            LocalWindowForm provides form,
            LocalWindowSize provides size,
            content = content,
        )
    }
}
