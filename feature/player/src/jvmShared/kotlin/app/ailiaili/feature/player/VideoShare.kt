package app.ailiaili.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.videoMomentUrl
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

internal fun shareAddress(bvid: String, page: Int, at: Long?) =
    if (at != null) videoMomentUrl(bvid, page, at)
    else "https://www.bilibili.com/video/$bvid" + if (page > 1) "/?p=$page" else ""

internal fun shareQr(url: String) = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1, 1)

@Composable
internal fun VideoShareButton(modifier: Modifier, labeled: Boolean, show: () -> Unit) {
    Box(modifier) {
        if (labeled) BiliActionPill(Icons.Filled.Share, "分享", onClick = show)
        else PlayerControlHint("分享") { AliStageIconButton(Icons.Filled.Share, "分享", show) }
    }
}

@Composable
internal fun rememberVideoShareAction(
    initialBvid: String, currentBvid: String?, page: Int = 1,
    title: String = "", duration: Long = 0L,
    position: () -> Long? = { null }, onCopy: (String, String) -> Unit, share: (String) -> Unit,
): () -> Unit {
    val bvid = currentBvid?.takeIf(String::isNotBlank) ?: initialBvid
    var open by remember(bvid, page) { mutableStateOf(false) }
    var point by remember(bvid, page) { mutableStateOf<Long?>(null) }
    val show = {
        point = position()?.coerceIn(0, if (duration > 0) duration - 1 else Long.MAX_VALUE)
        open = true
    }
    StageOverlayWhen(open) {
        val clock = point?.let(::formatClock)
        var useTime by remember { mutableStateOf(false) }
        var input by remember { mutableStateOf(clock.orEmpty()) }
        val time = if (input == clock) point else jumpTarget(input, point ?: 0L, duration)
        val url = if (useTime && time == null) null else shareAddress(bvid, page, time.takeIf { useTime })
        val colors = MaterialTheme.colorScheme
        fun copy(value: String, label: String) {
            onCopy(value, label)
            open = false
        }
        VideoActionDialog(Icons.Filled.Share, "分享视频", title, { open = false }, footer = {
            BiliTextButton({ if (url != null) { share(url); open = false } }, enabled = url != null) {
                Icon(if (isDesktopHost()) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.Share, null, Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isDesktopHost()) "浏览器打开" else "系统分享")
            }
            Spacer(Modifier.weight(1f))
            ActionConfirm(if (useTime) "复制时间链接" else "复制视频链接", url != null) {
                if (url != null) copy(url, if (useTime) "时间链接" else "视频链接")
            }
        }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth().aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.medium).padding(14.dp)) {
                    @Composable
                    fun Address(modifier: Modifier) {
                        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val label = if (useTime && time != null) formatClock(time) else "从头播放"
                            Text(if (url == null) "请检查起播时间" else "P$page  ·  $label",
                                color = colors.onSurface, fontWeight = FontWeight.Bold)
                            if (url != null) {
                                SelectionContainer { Text(url, style = MaterialTheme.typography.bodyMedium) }
                                Text("手机扫码打开", color = colors.primary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (maxWidth >= 340.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Address(Modifier.weight(1f))
                            ShareCode(url)
                        }
                    } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShareCode(url)
                        Address(Modifier.fillMaxWidth())
                    }
                }
                if (clock != null) {
                    if (duration > 0) {
                        BiliSwitchRow("指定起播时间", useTime, { useTime = it }, icon = Icons.Filled.Schedule)
                        if (useTime) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BiliFormField(input, { input = it.take(12) }, Modifier.weight(1f), singleLine = true,
                                label = { Text("起播时间") }, isError = time == null,
                                supportingText = { Text(if (time == null) "请输入视频时长以内的时间" else "可输入 1:20 或 80") })
                            BiliTextButton({ input = clock }, enabled = input != clock) { Text("还原 $clock") }
                        }
                    }
                    if (!useTime) BiliActionPill(Icons.Filled.Schedule, "复制此刻 · $clock") {
                        copy(shareAddress(bvid, page, point), "时间链接")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiliActionPill(Icons.Filled.ContentCopy, "复制 BV 号", Modifier.weight(1f)) { copy(bvid, "BV 号") }
                    if (title.isNotBlank() && url != null) BiliActionPill(Icons.Filled.Link, "标题和链接", Modifier.weight(1f)) {
                        copy("$title\n$url", "标题和链接")
                    }
                }
            }
        }
    }
    return show
}

@Composable
private fun ShareCode(url: String?) {
    if (url == null) {
        Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.QrCode, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
        }
        return
    }
    val matrix = remember(url) { shareQr(url) }
    Canvas(Modifier.size(144.dp).background(Color.White, MaterialTheme.shapes.small)
        .semantics { contentDescription = "视频链接二维码" }) {
        val step = (size.minDimension / matrix.width).toInt().coerceAtLeast(1).toFloat()
        val start = ((size.minDimension - matrix.width * step) / 2).toInt()
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix[x, y]) drawRect(Color.Black, Offset(start + x * step, start + y * step), Size(step, step))
        }
    }
}
