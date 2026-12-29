package app.ailiaili.feature.region

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.Partition

private fun partitionIconName(tid: Int) = when (tid) {
    1001 -> "film"
    1002 -> "theater"
    1003 -> "eighth-notes"
    1004 -> "person-arms-spread"
    1005 -> "clapperboard"
    1006 -> "palette"
    1007 -> "audio-lines"
    1008 -> "gamepad-2"
    1009 -> "newspaper"
    1010 -> "graduation-cap"
    1011 -> "brain-circuit"
    1012 -> "monitor-smartphone"
    1013 -> "car"
    1014 -> "shirt"
    1015 -> "house"
    1016 -> "mountain-snow"
    1017 -> "dumbbell"
    1018 -> "basketball"
    1019 -> "hammer"
    1020 -> "utensils"
    1021 -> "ticket"
    1022 -> "plane"
    1023 -> "wheat"
    1024 -> "paw-print"
    1025 -> "baby"
    1026 -> "heart"
    1027 -> "messages-square"
    1029 -> "video"
    1030 -> "shapes"
    1031 -> "lightbulb"
    else -> "layout-grid"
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
    inSheet: Boolean = false,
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
    val directory: @Composable ColumnScope.() -> Unit = {
        BiliSearchField(query, { query = it; state.requestScrollToItem(0) },
            null,
            "查找分区", Modifier.fillMaxWidth(), accessibilityLabel = "查找分区")
        Spacer(Modifier.height(6.dp))
        if (matches.isEmpty()) {
            Text("未找到分区", Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
            BiliAssistChip("清除搜索", { query = "" })
        }
        StageLazyColumn(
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
    if (inSheet) {
        Column(modifier.padding(horizontal = 14.dp, vertical = 6.dp), content = directory)
    } else {
        AliStagePanel(modifier, contentPadding = PaddingValues(8.dp), content = directory)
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
    val ink = if (active) colors.onSelectionSurface else colors.onSurface
    StageOptionRow(
        label = part.name,
        modifier = Modifier.fillMaxWidth().testTag("region-${part.tid}"),
        selected = active,
        onClick = select,
        leading = {
            Icon(stageIcon(if (part.tid == 0) "shuffle" else partitionIconName(part.tid)),
                null, Modifier.size(20.dp), tint = if (active || part.tid == 0) ink else colors.onSurfaceVariant)
        },
        trailing = pinned?.let { pinned ->
            {
                AliStageIconButton(
                    stageIcon("pin", filled = pinned),
                    if (pinned) "取消置顶${part.name}" else "置顶${part.name}",
                    toggle, modifier = Modifier.size(42.dp), selected = pinned, iconSize = 18.dp,
                )
            }
        },
    )
}
