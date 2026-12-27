package app.ailiaili.core.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.utils.MochiHapticProfile

private const val DelayLimit = 30_000
private const val DelayStep = 500

@Composable
fun DanmakuDelayControl(delayMs: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    var draft by remember(delayMs) { mutableIntStateOf(delayMs) }
    val label = when {
        draft > 0 -> "延后 ${draft / 1000.0} 秒"
        draft < 0 -> "提前 ${-draft / 1000.0} 秒"
        else -> "与视频同步"
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StageValue(label, MaterialTheme.typography.bodyMedium)
        MochiSlider(
            value = draft.toFloat(),
            onValueChange = { draft = (it / DelayStep).roundToInt() * DelayStep },
            onValueChangeFinished = { if (draft != delayMs) onChange(draft) },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "弹幕时间偏移"
                stateDescription = label
            },
            valueRange = -DelayLimit.toFloat()..DelayLimit.toFloat(),
            origin = 0f,
            steps = 2 * DelayLimit / DelayStep - 1,
            hapticProfile = MochiHapticProfile.Rich,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val padding = PaddingValues(horizontal = 10.dp)
            BiliTonalButton({ onChange((delayMs - DelayStep).coerceAtLeast(-DelayLimit)) },
                enabled = delayMs > -DelayLimit, contentPadding = padding) { Text("提前 0.5 秒") }
            BiliTonalButton({ onChange(0) }, enabled = delayMs != 0, contentPadding = padding) { Text("重置") }
            BiliTonalButton({ onChange((delayMs + DelayStep).coerceAtMost(DelayLimit)) },
                enabled = delayMs < DelayLimit, contentPadding = padding) { Text("延后 0.5 秒") }
        }
    }
}
