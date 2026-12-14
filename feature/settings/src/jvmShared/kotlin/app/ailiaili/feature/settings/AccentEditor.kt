package app.ailiaili.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.AccentHsv
import app.ailiaili.core.designsystem.AccentPalette
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageSeekBar
import app.ailiaili.core.designsystem.BiliPrimaryButton
import app.ailiaili.core.designsystem.LocalAccentPreview
import app.ailiaili.core.designsystem.accentHex
import app.ailiaili.core.designsystem.appIconPainter
import app.ailiaili.core.designsystem.parseAccentHex
import app.ailiaili.core.model.BackgroundTint
import kotlin.math.roundToInt

private val hsvSaver = listSaver<AccentHsv, Float>(
    save = { listOf(it.hue, it.saturation, it.brightness) },
    restore = { AccentHsv(it[0], it[1], it[2]) },
)

@Composable
internal fun AccentEditor(
    initial: Color,
    dismiss: () -> Unit,
    apply: (Color) -> Unit,
    backgroundTint: BackgroundTint = BackgroundTint.Standard,
    useSystem: (() -> Unit)? = null,
) {
    var hsv by rememberSaveable(stateSaver = hsvSaver) { mutableStateOf(AccentHsv.from(initial)) }
    var draft by rememberSaveable { mutableStateOf(initial.accentHex()) }
    val parsed = parseAccentHex(draft)
    val preview = LocalAccentPreview.current
    val seed = hsv.color
    val palette = remember(seed) { AccentPalette.from(seed) }
    LaunchedEffect(seed) { preview(seed) }
    DisposableEffect(preview) { onDispose { preview(null) } }
    fun select(value: AccentHsv) {
        hsv = value
        draft = value.color.accentHex()
    }
    AliStageDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.verticalScroll(rememberScrollState()),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(appIconPainter(palette), null, Modifier.size(36.dp))
                Text("自定义主题色")
            }
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                ThemePreview(palette, backgroundTint, Modifier.padding(bottom = 14.dp))
                AccentSlider("色相", hsv.hue / 360f, "${hsv.hue.roundToInt()}°") {
                    select(hsv.copy(hue = it * 360f))
                }
                AccentSlider("饱和度", hsv.saturation, "${(hsv.saturation * 100).roundToInt()}%") {
                    select(hsv.copy(saturation = it))
                }
                AccentSlider("亮度", hsv.brightness, "${(hsv.brightness * 100).roundToInt()}%") {
                    select(hsv.copy(brightness = it))
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(44.dp).background(seed, MaterialTheme.shapes.small)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small),
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { input ->
                            draft = input.trim().removePrefix("#").uppercase()
                            parseAccentHex(draft)?.let { hsv = AccentHsv.from(it, hsv.hue) }
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        label = { Text("基准色号") },
                        prefix = { Text("#") },
                        isError = parsed == null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { parsed?.let(apply) }),
                    )
                    TextButton(onClick = { select(AccentHsv.from(initial)) }) { Text("还原") }
                }
                if (useSystem != null) TextButton(onClick = useSystem) { Text("使用系统配色") }
                if (parsed == null) {
                    Text("请输入 6 位十六进制色号", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
        confirmButton = {
            BiliPrimaryButton({ parsed?.let(apply) }, enabled = parsed != null) { Text("应用") }
        },
    )
}

@Composable
private fun AccentSlider(label: String, value: Float, reading: String, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge)
        AliStageSeekBar(value, onChange, {}, Modifier.weight(1f).height(48.dp)
            .semantics { contentDescription = label; stateDescription = reading }, onMedia = false)
        Text(reading, Modifier.width(52.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
    }
}
