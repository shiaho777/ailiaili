package app.ailiaili.feature.region

import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.SportsBasketball
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.LocalPlay
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.Partition

private fun partitionIcon(tid: Int) = when (tid) {
    1001 -> Icons.Outlined.Movie
    1002 -> Icons.Outlined.Theaters
    1003 -> Icons.Outlined.MusicNote
    1004 -> Icons.AutoMirrored.Outlined.DirectionsRun
    1005 -> Icons.Outlined.Animation
    1006 -> Icons.Outlined.Palette
    1007 -> Icons.Outlined.GraphicEq
    1008 -> Icons.Outlined.SportsEsports
    1009 -> Icons.Outlined.Newspaper
    1010 -> Icons.Outlined.School
    1011 -> Icons.Outlined.Psychology
    1012 -> Icons.Outlined.Devices
    1013 -> Icons.Outlined.DirectionsCar
    1014 -> Icons.Outlined.Checkroom
    1015 -> Icons.Outlined.Home
    1016 -> Icons.Outlined.Landscape
    1017 -> Icons.Outlined.FitnessCenter
    1018 -> Icons.Outlined.SportsBasketball
    1019 -> Icons.Outlined.Construction
    1020 -> Icons.Outlined.Restaurant
    1021 -> Icons.Outlined.LocalPlay
    1022 -> Icons.Outlined.Flight
    1023 -> Icons.Outlined.Agriculture
    1024 -> Icons.Outlined.Pets
    1025 -> Icons.Outlined.FamilyRestroom
    1026 -> Icons.Outlined.FavoriteBorder
    1027 -> Icons.Outlined.Forum
    1029 -> Icons.Outlined.Videocam
    1030 -> Icons.Outlined.Interests
    1031 -> Icons.Outlined.Lightbulb
    else -> Icons.Filled.GridView
}

private val aliases = mapOf(
    1005 to "动漫 番剧 二次元 MAD MMD anime",
    1008 to "电竞 手游 单机 网游 game",
    1003 to "演唱 翻唱 乐器 music",
    1001 to "电影 电视剧 影评",
    1010 to "科普 学习 教育",
    1011 to "AI 大模型 机器学习",
    1012 to "手机 电脑 硬件 科技 数码",
    1014 to "穿搭 化妆",
    1018 to "足球 篮球 运动",
    1020 to "做饭 烹饪 吃播",
    1022 to "旅行 旅游 出行",
    1024 to "宠物 萌宠 猫 狗",
    1029 to "日常 生活记录",
)

internal fun findRegions(query: String): List<Partition> {
    val word = query.trim()
    return regions.values.filter {
        it.name.contains(word, true) || aliases[it.tid]?.contains(word, true) == true || it.tid.toString() == word
    }
}

@Composable
internal fun RegionDirectory(
    active: Int,
    pins: List<Int>,
    select: (Int) -> Unit,
    pin: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(query) { findRegions(query) }
    val pinned = pins.mapNotNull(regions::get).filter { it in matches }
    val other = matches.filter { it.tid !in pins }
    val state = rememberLazyListState()
    val focus = LocalFocusManager.current
    var previousPins by remember { mutableStateOf(pins) }
    LaunchedEffect(pins) {
        if (pins.any { it !in previousPins }) {
            query = ""
            focus.clearFocus()
            state.scrollToItem(0)
        }
        previousPins = pins
    }
    val colors = MaterialTheme.colorScheme
    val wheel = LocalWheelSpeed.current
    AliStagePanel(modifier, contentPadding = PaddingValues(8.dp)) {
        BiliSearchField(query, { query = it; state.requestScrollToItem(0) },
            null,
            "查找分区", Modifier.fillMaxWidth(), accessibilityLabel = "查找分区")
        Spacer(Modifier.height(6.dp))
        if (matches.isEmpty()) {
            Text("未找到分区", Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
            BiliAssistChip("清除搜索", { query = "" })
        }
        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("region-directory").smoothWheelScroll(state, wheel),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (query.isBlank() && pins.size >= 2) {
                item(key = "mix") {
                    DirectoryRow(Partition("混合浏览", 0), active == 0, null, { select(0) }, {})
                }
            }
            if (pinned.isNotEmpty()) {
                item(key = "pinned") { DirectoryHeading("已置顶 · ${pinned.size}") }
                items(pinned, key = { it.tid }) { part ->
                    DirectoryRow(part, active == part.tid, true, { select(part.tid) }, { pin(part.tid, false) })
                }
            }
            if (other.isNotEmpty()) {
                item(key = "all") {
                    DirectoryHeading(when {
                        query.isNotBlank() -> "匹配分区 · ${other.size}"
                        pins.isEmpty() -> "全部分区 · ${other.size}"
                        else -> "其他分区 · ${other.size}"
                    })
                }
                items(other, key = { it.tid }) { part ->
                    DirectoryRow(part, active == part.tid, false, { select(part.tid) }, { pin(part.tid, true) })
                }
            }
        }
        if (pins.size < 2 && query.isBlank()) {
            Text("置顶两个分区即可混合浏览", Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun DirectoryHeading(label: String) {
    Text(label, Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DirectoryRow(part: Partition, active: Boolean, pinned: Boolean?, select: () -> Unit, toggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink = if (active) colors.onPrimaryContainer else colors.onSurface
    Row(
        Modifier.fillMaxWidth().testTag("region-${part.tid}").heightIn(min = 44.dp)
            .background(if (active) colors.primaryContainer else Color.Transparent, MaterialTheme.shapes.small)
            .aliControlFeedback(interaction, leadingMark = true)
            .clickable(interaction, null, role = Role.Button, onClick = select)
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(if (part.tid == 0) Icons.Filled.Shuffle else partitionIcon(part.tid),
            null, Modifier.size(20.dp), tint = if (active || part.tid == 0) ink else colors.onSurfaceVariant)
        Text(part.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (pinned != null) {
            val control = remember { MutableInteractionSource() }
            Box(Modifier.size(40.dp).aliControlFeedback(control)
                .clickable(control, null, role = Role.Button, onClick = toggle), contentAlignment = Alignment.Center) {
                Icon(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    if (pinned) "取消置顶${part.name}" else "置顶${part.name}", Modifier.size(17.dp),
                    tint = if (pinned) colors.primary else colors.onSurfaceVariant.copy(alpha = .62f))
            }
        }
    }
}
