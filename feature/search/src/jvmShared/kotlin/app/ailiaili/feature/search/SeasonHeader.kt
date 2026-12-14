package app.ailiaili.feature.search

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.LocalWindowSize
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.model.BangumiDetail
import app.ailiaili.core.model.cdnThumb
import coil3.compose.AsyncImage

@Composable
internal fun SeasonHeader(detail: BangumiDetail, playLabel: String, onPlay: (() -> Unit)?) {
    var expanded by rememberSaveable(detail.seasonId) { mutableStateOf(false) }
    var overflow by remember(detail.seasonId) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val compact = LocalWindowSize.current.width < 480.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val playAction: @Composable () -> Unit = {
        if (onPlay != null) {
            BiliPrimaryButton(onClick = onPlay, modifier = Modifier.padding(top = if (compact) 12.dp else 0.dp)) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(playLabel, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp)
                .animateContentSize(aliSpring(AliSpring.Spatial)),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (detail.cover.isNotBlank()) {
                    AsyncImage(
                        model = cdnThumb(detail.cover, 310, 410),
                        contentDescription = null,
                        modifier = Modifier
                            .width(if (compact) 76.dp else 104.dp)
                            .aspectRatio(3f / 4f)
                            .clip(MaterialTheme.shapes.medium),
                        contentScale = ContentScale.Crop,
                    )
                }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        detail.title,
                        color = colors.onSurface,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val kind = if (detail.followType == 2) "影视" else "番剧"
                    val episodeLabel = if (detail.episodes.isEmpty()) "暂无选集" else "${detail.episodes.size} 集"
                    Text(
                        "$kind · $episodeLabel",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (!compact) playAction()
                }
            }
            if (compact) playAction()
            if (detail.evaluate.isNotBlank()) {
                Text(
                    detail.evaluate,
                    Modifier.padding(top = 14.dp),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!expanded) overflow = it.hasVisualOverflow },
                )
                if (overflow || expanded) {
                    SeasonTextAction(
                        label = if (expanded) "收起简介" else "展开简介",
                        onClick = { expanded = !expanded },
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonTextAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = 40.dp)
            .biliPressScale(interaction)
            .clip(MaterialTheme.shapes.small)
            .aliControlFeedback(interaction, leadingMark = true)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}
