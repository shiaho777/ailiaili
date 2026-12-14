package app.ailiaili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 设置页的统一行样式：可选的彩色图标块 + 标题 + 说明 + 右侧控件。
 *
 * 传了 [onClick] 时整行可点，并在没有 [trailing] 时显示一个右箭头。
 */
@Composable
fun BiliSettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    tone: MetricTone = MetricTone.Neutral,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    SettingsRowLayout(
        title = title,
        supporting = supporting,
        icon = icon,
        tone = tone,
        modifier = modifier.settingsRowCard().then(
            if (onClick != null) {
                Modifier
                    .aliControlFeedback(interaction, leadingMark = true)
                    .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            } else {
                Modifier
            },
        ),
        trailing = trailing ?: if (onClick != null) {
            {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            null
        },
    )
}

/** 带开关的设置行。整行都能点，读屏把它当成一个开关。 */
@Composable
fun BiliSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    tone: MetricTone = MetricTone.Neutral,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    SettingsRowLayout(
        title = title,
        supporting = supporting,
        icon = icon,
        tone = tone,
        modifier = modifier.settingsRowCard()
            .aliControlFeedback(interaction, leadingMark = true)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        trailing = {
            val colors = MaterialTheme.colorScheme
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = colors.primaryContainer,
                    checkedThumbColor = colors.onPrimaryContainer,
                    checkedBorderColor = colors.onPrimaryContainer.copy(alpha = .45f),
                ),
            )
        },
    )
}

@Composable
private fun Modifier.settingsRowCard(): Modifier =
    fillMaxWidth()
        .padding(vertical = 3.dp)
        .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)

/** 一组选项（chip、滑块等）上方的小标题和说明。 */
@Composable
fun BiliSettingsLabel(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
        )
        if (!supporting.isNullOrBlank()) {
            Text(
                supporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** 卡片底部的补充说明。 */
@Composable
fun BiliSettingsNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun SettingsRowLayout(
    title: String,
    supporting: String?,
    icon: ImageVector?,
    tone: MetricTone,
    modifier: Modifier,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            val tint = metricToneColor(tone)
            Box(
                Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!supporting.isNullOrBlank()) {
                Text(
                    supporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        trailing?.invoke(this)
    }
}
