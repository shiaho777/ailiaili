package app.ailiaili.feature.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.*
import coil3.compose.AsyncImage
import kotlin.math.abs

@Composable
internal fun Modifier.mineButton(label: String, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return biliPressScale(source, .985f).aliControlFeedback(source, leadingMark = true)
        .clickable(source, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
}

@Composable
internal fun ProfileCover(
    profile: MineProfile, action: (MineAction) -> Unit, refresh: () -> Unit,
    onSpace: () -> Unit, onRelations: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val user = profile.user
    val status = profile.status
    val guest = status == ProfileState.Guest || status == ProfileState.Expired
    val clipboard = LocalClipboardManager.current
    AliStagePanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 740.dp
            val edge = if (wide) 24.dp else 16.dp
            val art = (maxWidth * if (wide) .32f else .36f).coerceAtMost(380.dp)
            val stats: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    fun count(n: Long?) = if (n == null || n < 0) "–" else formatCount(n).ifBlank { "0" }
                    MetricStat(count(profile.stats?.dynamicCount), "动态", Modifier.weight(1f)) { action(MineAction.Dynamic) }
                    MetricStat(count(profile.stats?.following), "关注", Modifier.weight(1f)) { onRelations(false) }
                    MetricStat(count(profile.stats?.follower), "粉丝", Modifier.weight(1f)) { onRelations(true) }
                }
            }
            Column {
                Row(
                    Modifier.fillMaxWidth().skyline(colors, art.value).heightIn(min = if (wide) 168.dp else 132.dp)
                        .padding(start = edge, end = if (wide && !guest) art * .8f else art * .63f, top = edge, bottom = edge),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (guest) {
                            Text(if (status == ProfileState.Guest) "访客模式" else "登录已过期",
                                style = MaterialTheme.typography.headlineSmall)
                            Text("登录后同步收藏、历史和追番", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            BiliPrimaryButton({ action(MineAction.Login) }) {
                                Text(if (status == ProfileState.Guest) "登录哔哩哔哩" else "重新登录")
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val avatar = Modifier.size(if (wide) 72.dp else 50.dp).clip(CircleShape)
                                    .background(colors.surface).padding(3.dp).clip(CircleShape)
                                    .then(if (user.mid > 0) Modifier.mineButton("查看个人空间", onSpace) else Modifier)
                                if (user.face.isNotBlank()) {
                                    AsyncImage(cdnThumb(user.face, 160), "个人空间", avatar, contentScale = ContentScale.Crop)
                                } else Box(avatar.background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Person, "个人空间", tint = colors.onPrimaryContainer)
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(Modifier.clip(MaterialTheme.shapes.small)
                                        .then(if (user.mid > 0) Modifier.mineButton("打开个人空间", onSpace) else Modifier),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(user.name.ifBlank { if (status == ProfileState.Loading) "正在加载…" else "我的账号" },
                                            Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (user.mid > 0) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp))
                                    }
                                    if (user.mid > 0) Row(Modifier.clip(MaterialTheme.shapes.small).mineButton("复制 UID") {
                                        clipboard.setText(AnnotatedString(user.mid.toString()))
                                        QuickActions.showToast("已复制 UID")
                                    }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("UID  ${user.mid}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                        Icon(Icons.Filled.ContentCopy, null, Modifier.padding(start = 6.dp).size(13.dp), tint = colors.onSurfaceVariant)
                                    }
                                }
                            }
                            if (status == ProfileState.Unavailable) {
                                TextButton(onClick = refresh) { Text("资料加载失败，点此重试") }
                            } else if (status == ProfileState.Ready) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    BiliBadge("LV${user.level}")
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Filled.MonetizationOn, "硬币", Modifier.size(16.dp), tint = colors.primary)
                                        Text(formatCoins(user.coins), style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (user.expNext > 0 || user.expCurrent > 0) {
                                        val exp = if (user.expNext > 0) "${user.expCurrent}/${user.expNext}" else user.expCurrent.toString()
                                        Text("经验 $exp", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (user.expNext > 0) LinearProgressIndicator(
                                    progress = { (user.expCurrent.toFloat() / user.expNext).coerceIn(0f, 1f) },
                                    modifier = Modifier.widthIn(max = 252.dp).fillMaxWidth().height(4.dp),
                                    trackColor = colors.primary.copy(alpha = .12f), drawStopIndicator = {},
                                )
                            }
                        }
                    }
                    if (wide && !guest && user.mid > 0) Box(Modifier.fillMaxWidth(.47f)) { stats() }
                }
                if (!wide && !guest && user.mid > 0) Box(Modifier.padding(vertical = 9.dp)) { stats() }
            }
        }
    }
}

private fun Modifier.skyline(colors: ColorScheme, artDp: Float) = drawWithCache {
    val h = size.height
    val w = size.width
    val art = artDp.dp.toPx()
    val base = colors.primaryContainer
    val ink = colors.onPrimaryContainer
    val glow = if (base.luminance() > .4f) Color.White else ink
    fun at(x: Float, y: Float) = Offset(w - art * (1f - x), h * y)
    fun shape(vararg points: Pair<Float, Float>) = Path().apply {
        points.forEachIndexed { i, p ->
            val v = at(p.first, p.second)
            if (i == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y)
        }
        close()
    }
    val far = shape(-.3f to 1f, .3f to .75f, .43f to .8f, .75f to .57f, .84f to .62f, 1f to .48f, 1f to 1f)
    val near = shape(.06f to 1f, .46f to .84f, .67f to .87f, 1f to .67f, 1f to 1f)
    val foot = shape(.43f to 1f, .8f to .88f, 1f to .8f, 1f to 1f)
    val p = at(.64f, .37f)
    val unit = minOf(art * .39f, h * .56f)
    fun plane(vararg points: Pair<Float, Float>) = Path().apply {
        points.forEachIndexed { i, pair ->
            val x = p.x + unit * pair.first
            val y = p.y + unit * pair.second
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    val wing = plane(-.49f to -.04f, .47f to -.29f, -.14f to .1f)
    val fold = plane(-.14f to .1f, .47f to -.29f, -.12f to .34f)
    val tip = plane(-.12f to .34f, -.04f to .15f, .47f to -.29f)
    val body = plane(-.04f to .15f, .47f to -.29f, .19f to .33f)
    val trail = Path().apply {
        moveTo(p.x - unit * .23f, p.y + unit * .17f)
        relativeCubicTo(-unit * .44f, unit * .26f, -unit * .63f, -unit * .31f, -unit * .35f, -unit * .19f)
        relativeCubicTo(unit * .23f, unit * .15f, -unit * .19f, unit * .56f, -unit * .76f, unit * .6f)
    }
    val dash = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())))
    onDrawBehind {
        drawRect(base)
        drawCircle(glow.copy(.35f), unit * .46f, at(.94f, .53f))
        drawPath(far, ink.copy(.09f))
        drawPath(near, ink.copy(.14f))
        drawPath(foot, ink.copy(.24f))
        drawPath(trail, ink.copy(.39f), style = dash)
        drawPath(wing, lerp(ink, base, .53f))
        drawPath(fold, ink.copy(.78f))
        drawPath(tip, ink)
        drawPath(body, glow)
        for ((x, y) in listOf(.25f to .24f, .9f to .15f, .44f to .65f)) {
            val c = at(x, y)
            val r = unit * .052f
            drawLine(glow, c - Offset(r, 0f), c + Offset(r, 0f), 1.5.dp.toPx())
            drawLine(glow, c - Offset(0f, r), c + Offset(0f, r), 1.5.dp.toPx())
        }
    }
}

private fun formatCoins(value: Double): String {
    val whole = value.toLong()
    if (abs(value - whole) < 0.05) return whole.toString()
    val scaled = kotlin.math.round(value * 10.0).toLong()
    return "${scaled / 10}.${abs(scaled % 10)}"
}
