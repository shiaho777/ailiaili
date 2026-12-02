package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ailiaili.core.model.AppSettings

@Composable
fun DanmakuAppearanceControls(
    settings: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
    opacityAnchor: Modifier = Modifier,
) {
    BiliSwitchRow(
        title = "弹幕文字底衬",
        checked = settings.danmakuPillBackground,
        onCheckedChange = { on -> update { it.copy(danmakuPillBackground = on) } },
        supporting = "给文字加半透明背景",
    )
    DanmakuPercent("弹幕显示区域", settings.danmakuAreaPercent, 25f..100f) { value ->
        update { it.copy(danmakuAreaPercent = value) }
    }
    DanmakuPercent("弹幕不透明度", settings.danmakuOpacityPercent, 30f..100f, opacityAnchor) { value ->
        update { it.copy(danmakuOpacityPercent = value) }
    }
}

@Composable
private fun DanmakuPercent(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    anchor: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    BiliSettingsLabel("$label ${draft.toInt()}%", modifier = anchor)
    Slider(
        value = draft,
        onValueChange = { draft = it },
        onValueChangeFinished = { onChange(draft.toInt()) },
        valueRange = range,
        modifier = Modifier.padding(horizontal = 16.dp).semantics {
            contentDescription = label
            stateDescription = "${draft.toInt()}%"
        },
    )
}
