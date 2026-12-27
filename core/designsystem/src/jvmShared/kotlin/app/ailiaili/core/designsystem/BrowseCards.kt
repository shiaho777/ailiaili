package app.ailiaili.core.designsystem

import ui.feice.mochi.basic.MochiChipDefaults
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiCarousel
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiBadgedBox
import ui.feice.mochi.effect.elastic.mochiPressDeform

@Composable
private fun Modifier.cardTarget(label: String?, clickable: Boolean): Modifier {
    if (!clickable) return this
    val target = if (label != null) semantics { onClick(label, null) } else this
    return if (mochiReduceMotion()) target else target.mochiPressDeform(scale = .985f, follow = 0.dp)
}

@Composable
fun BrowseCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    label: String? = null,
    color: Color = MaterialTheme.colorScheme.fillFor(AliMaterial.Panel),
    shape: Shape = MaterialTheme.shapes.large,
    padding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    StageSurface(modifier.cardTarget(label, onClick != null), shape, color, onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement, content = content)
    }
}

@Composable
fun BrowseRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    label: String? = null,
    color: Color = MaterialTheme.colorScheme.fillFor(AliMaterial.Panel),
    shape: Shape = MaterialTheme.shapes.medium,
    padding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit,
) {
    StageSurface(modifier.cardTarget(label, onClick != null), shape, color, onClick = onClick) {
        Row(Modifier.padding(padding), horizontalArrangement, Alignment.CenterVertically, content)
    }
}

@Composable
fun BrowseBadge(value: String?, content: @Composable BoxScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    MochiBadgedBox(value, color = colors.error, contentColor = colors.onError, content = content)
}

@Composable
fun BrowseCarousel(
    state: PagerState,
    height: Dp,
    content: @Composable (Int) -> Unit,
) {
    MochiCarousel(
        pageCount = state.pageCount, state = state, height = height, peek = 0.dp, spacing = 0.dp,
        cornerRadius = 0.dp, showPageControl = false, content = content,
    )
}

@Composable
fun BrowseChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    MochiChip(
        label, selected, onClick, modifier.semantics(mergeDescendants = true) {}, enabled = enabled,
        showCheck = icon == null,
        leadingIcon = icon?.let { { StageGlyph(it, 17.dp, ui.feice.mochi.theme.LocalContentColor.current) } },
        colors = MochiChipDefaults.colors().copy(
            container = colors.surfaceContainerHigh,
            content = if (danger) colors.error else colors.onSurfaceVariant,
            selectedContainer = colors.secondaryContainer,
            selectedContent = colors.onSecondaryContainer,
        ),
    )
}
