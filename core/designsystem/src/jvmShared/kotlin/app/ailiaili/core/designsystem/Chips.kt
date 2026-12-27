package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipDefaults
import ui.feice.mochi.basic.MochiRemovableChip
import ui.feice.mochi.theme.LocalContentColor as MochiContentColor

/**
 * 统一筛选胶囊：视频/直播/番剧、热门/时间、清晰度、线路、分P、关注用户筛选。
 */
@Composable
fun BiliFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    MochiChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {},
        leadingIcon = leadingIcon?.let { icon ->
            { CompositionLocalProvider(LocalContentColor provides MochiContentColor.current) { icon() } }
        },
        showCheck = leadingIcon == null,
        colors = MochiChipDefaults.colors().copy(
            container = colors.surfaceContainerHigh,
            content = colors.onSurfaceVariant,
            selectedContainer = colors.secondaryContainer,
            selectedContent = colors.onSecondaryContainer,
        ),
    )
}

/** 历史记录等轻量可点击标签。 */
@Composable
fun BiliAssistChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    MochiChip(
        label = label,
        selected = false,
        onClick = onClick,
        modifier = modifier,
        leadingIcon = leadingIcon,
        colors = MochiChipDefaults.colors().copy(container = colors.surfaceContainerHigh, content = colors.onSurface),
    )
}

/** 小圆角图标占位，保证 chip 前缀图标尺寸一致。 */
@Composable
fun BiliChipIcon(content: @Composable () -> Unit) {
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { content() }
}

/** 屏蔽规则胶囊：点一下（或点右侧 ×）即可撤销。 */
@Composable
fun BiliRuleChip(
    label: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    MochiRemovableChip(
        label = label,
        onRemove = onRemove,
        modifier = modifier.semantics(mergeDescendants = true) {},
        removeDescription = "移除屏蔽 $label",
        colors = MochiChipDefaults.colors().copy(container = colors.surfaceContainer, content = colors.onSurface),
    )
}
