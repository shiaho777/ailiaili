package app.ailiaili.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.FavFolder
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal enum class SupportMode { Coin, Combo }

internal data class SupportPlan(val coins: Int, val like: Boolean, val folder: FavFolder?) {
    val actions = buildList {
        if (like) add("点赞")
        if (coins > 0) add("投 $coins 枚")
        if (folder != null) add("收藏")
    }
}

internal data class SupportStatus(val balance: Double, val given: Int, val liked: Boolean?, val folders: List<FavFolder>) {
    val limit = minOf(balance.toInt(), 2 - given).coerceAtLeast(0)
    val saved = folders.any { it.favored }
    val target = if (saved) null else folders.firstOrNull { it.isDefault } ?: folders.firstOrNull()
    fun plan(amount: Int, combo: Boolean) = SupportPlan(amount.coerceIn(0, limit), combo && liked == false, if (combo) target else null)
}

private suspend fun loadSupport(aid: Long, combo: Boolean): SupportStatus = coroutineScope {
    val repo = AppGraph.repo
    val balance = async { repo.userState().getOrThrow().takeIf { it.loggedIn }?.coins ?: error("请先登录") }
    val given = async { repo.contributedCoins(aid).getOrThrow() }
    val liked = async {
        val result = repo.hasLiked(aid)
        if (combo) result.getOrThrow() else result.getOrNull()
    }
    val folders = async { if (combo) repo.videoFavFolders(aid).getOrThrow() else emptyList() }
    SupportStatus(balance.await(), given.await(), liked.await(), folders.await())
}

@Composable
internal fun VideoSupportDialog(
    aid: Long, title: String, combo: Boolean, busy: Boolean, submitError: String?,
    onDismiss: () -> Unit, onRecheck: () -> Unit, onLoaded: (SupportStatus) -> Unit, onConfirm: (SupportPlan) -> Unit,
    load: suspend (Long, Boolean) -> SupportStatus = ::loadSupport,
) {
    var status by remember(aid, combo) { mutableStateOf<SupportStatus?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(1) }
    var target by remember { mutableStateOf<FavFolder?>(null) }
    var like by remember { mutableStateOf(false) }
    LaunchedEffect(aid, combo, retry) {
        runCatching { load(aid, combo) }.onSuccess {
            onLoaded(it)
            status = it
            count = if (combo) it.limit else minOf(1, it.limit)
            target = it.target
            like = combo && it.liked == false
        }.onFailure { failure = it.message ?: "读取投币记录失败" }
    }
    val data = status
    val plan = data?.plan(count, combo)?.copy(like = like && data.liked == false, folder = if (combo && !data.saved) target else null)
    val colors = MaterialTheme.colorScheme
    VideoActionDialog(Icons.Filled.MonetizationOn, if (combo) "一键三连" else "投币支持", title,
        onDismiss, busy, submitError ?: failure, footer = {
            if (submitError != null || failure != null) {
                TextButton(onDismiss) { Text("取消") }
                ActionConfirm("重新核对") {
                    onRecheck()
                    failure = null
                    status = null
                    retry++
                }
            } else if (plan != null && plan.actions.isNotEmpty()) {
                Text(if (plan.coins > 0) "投后剩余 ${coinAmount(data.balance - count)} 枚" else "不消耗硬币",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                ActionConfirm(if (combo) "确认操作" else if (plan.like) "投 ${plan.coins} 枚并点赞" else "投 ${plan.coins} 枚", busy = busy) { onConfirm(plan) }
            } else TextButton(onDismiss) { Text("关闭") }
        }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                failure != null -> Text("未能获取投币信息")
                data == null -> BiliLoadingState(Modifier.fillMaxWidth(), "正在核对投币记录…")
                submitError != null -> Text("部分操作可能已经生效。重新核对后再决定是否继续。")
                else -> {
                    ActionSection("余额 ${coinAmount(data.balance)} 枚", "本视频已投 ${data.given} / 2 枚")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (n in 1..2) {
                            val available = n <= data.limit
                            val reason = when {
                                data.given + n > 2 -> "超过上限"
                                !available -> "余额不足"
                                count == n -> "已选择"
                                else -> "可选"
                            }
                            CoinOption(n, reason, count == n, available && !busy, Modifier.weight(1f)) { count = n }
                        }
                    }
                    if (data.limit == 0) Text(if (data.given >= 2) "已投满 2 枚" else "余额不足，暂时无法投币")
                    if (data.liked == false && (combo || data.limit > 0)) {
                        BiliSwitchRow("同时点赞", like, { like = it }, icon = Icons.Filled.ThumbUp, enabled = !busy)
                    } else if (data.liked == true) Text("已点赞", style = MaterialTheme.typography.labelMedium)
                    else if (data.liked == null) Text("暂时无法核对点赞状态，本次仅投币。", style = MaterialTheme.typography.bodySmall)
                    if (combo) {
                        var picking by remember { mutableStateOf(false) }
                        val folder = target
                        if (folder != null) Box {
                            BiliSettingsRow(folder.title, supporting = if (folder.privateFolder) "收藏到私密收藏夹" else "收藏到公开收藏夹",
                                icon = if (folder.privateFolder) Icons.Filled.Lock else Icons.Filled.Folder,
                                onClick = { if (!busy) picking = true })
                            AliStageMenu(picking, { picking = false }) {
                                data.folders.forEach { option ->
                                    AliStageMenuOption(option.title + if (option.privateFolder) " · 私密" else " · 公开",
                                        option.id == folder.id) { target = option; picking = false }
                                }
                            }
                        } else Text(if (data.saved) "已收藏，保留原收藏夹" else "暂无可用收藏夹，将跳过收藏")
                        Text(plan?.actions?.joinToString("  ·  ").orEmpty().ifBlank { "无需重复操作" },
                            style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoinOption(n: Int, reason: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink = when {
        selected -> colors.onPrimaryContainer
        enabled -> colors.onSurface
        else -> colors.onSurfaceVariant.copy(alpha = .55f)
    }
    Column(modifier.clip(MaterialTheme.shapes.medium)
        .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
        .aliControlFeedback(interaction)
        .selectable(selected, interaction, null, enabled, Role.RadioButton, onSelect)
        .padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            repeat(n) { Icon(Icons.Filled.MonetizationOn, null, Modifier.size(32.dp), tint = ink) }
        }
        Text("$n 枚", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ink)
        Text(reason, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun coinAmount(value: Double): String =
    (kotlin.math.round(value * 10) / 10).toString().removeSuffix(".0")
