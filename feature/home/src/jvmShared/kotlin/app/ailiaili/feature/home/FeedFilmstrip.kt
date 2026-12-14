package app.ailiaili.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.designsystem.AliColors
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliPlaybackAccent
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.model.ShotFrame
import app.ailiaili.core.model.VideoShot
import app.ailiaili.core.model.formatClock
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import kotlinx.coroutines.delay

internal fun VideoShot.samples(duration: Long, count: Int): List<Pair<Long, ShotFrame>> {
    if (duration <= 0 || count <= 0) return emptyList()
    return (0 until count).mapNotNull { index ->
        val seconds = (duration * index / count / 1000).toInt()
        frameAt(seconds)?.let { seconds * 1000L to it }
    }.distinctBy { it.second }
}

@Composable
internal fun FeedFilmstrip(
    repo: BiliRepository, bvid: String, playback: FeedPlayback, count: Int,
) {
    val cid = playback.cid
    var shot by remember(playback) { mutableStateOf<VideoShot?>(null) }
    LaunchedEffect(playback, cid) {
        if (cid <= 0) return@LaunchedEffect
        delay(900)
        shot = repo.videoShot(bvid, cid).getOrNull()
    }
    val source = shot ?: return
    val samples = remember(source, count) { source.samples(playback.engine.duration, count) }
    if (samples.size < 3) return
    val context = LocalPlatformContext.current
    val sheets = mutableMapOf<String, Painter>()
    for (url in samples.map { it.second.url }.distinct()) key(url) {
        val model = remember(context, url) { ImageRequest.Builder(context).data(url).size(1024, 1024).build() }
        val result by rememberAsyncImagePainter(model).state.collectAsState()
        (result as? AsyncImagePainter.State.Success)?.let { sheets[url] = it.painter }
    }
    if (samples.any { it.second.url !in sheets }) return
    val accent = aliPlaybackAccent()
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        for ((time, frame) in samples) key(time) {
            val interaction = remember { MutableInteractionSource() }
            val sheet = sheets.getValue(frame.url)
            val label = formatClock(time)
            Box(Modifier.weight(1f, fill = false).widthIn(max = 124.dp).aspectRatio(16f / 9f)
                .biliPressScale(interaction).clip(MaterialTheme.shapes.small)
                .drawBehind {
                    val cell = size
                    translate(-cell.width * frame.column, -cell.height * frame.row) {
                        with(sheet) { draw(Size(cell.width * frame.columns, cell.height * frame.rows)) }
                    }
                }
                .aliControlFeedback(interaction, focusColor = accent)
                .clickable(interaction, null, role = Role.Button, onClickLabel = "跳转至 $label") {
                    playback.seek(time)
                }, contentAlignment = Alignment.BottomEnd) {
                Text(label, Modifier.background(AliColors.StageMedia, MaterialTheme.shapes.extraSmall)
                    .padding(horizontal = 4.dp, vertical = 1.dp), color = AliColors.StageInk,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}
