package app.ailiaili.core.designsystem

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

suspend fun SnackbarHostState.offerUndo(message: String): Boolean =
    showSnackbar(message, actionLabel = "撤销", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed

val LocalWatchLaterAids = compositionLocalOf<Set<Long>> { emptySet() }

/**
 * 列表页共用的轻动作：稍后再看 + 结果提示。
 * 卡片/列表行不用各自接仓库，加入成功后角标立即变选中态（会话内记忆）。
 */
object QuickActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val adding = mutableSetOf<Pair<String, Long>>()

    var toast by mutableStateOf<String?>(null)
        private set

    fun dismissToast(message: String) {
        if (toast == message) toast = null
    }

    /** 供页面级操作（设置备份等）显示结果提示。 */
    fun showToast(message: String) {
        toast = message
    }

    fun addWatchLater(item: VideoItem) {
        val aid = item.aid
        if (aid <= 0) {
            toast = "这条内容暂时不能加入稍后再看"
            return
        }
        val repo = AppGraph.repo
        val account = repo.session.value
        val uid = account.accountKey
        if (uid == null) {
            toast = "稍后再看需要先登录"
            return
        }
        val membership = repo.watchLaterMembership.value
        if (membership.accountKey == uid && aid in membership.aids) {
            toast = "已在稍后再看里"
            return
        }
        val key = uid to aid
        if (!adding.add(key)) return
        scope.launch {
            try {
                val result = repo.addWatchLater(aid)
                if (repo.session.value.accountKey == uid) {
                    toast = result.fold({ "已加入稍后再看" }, { it.message ?: "加入稍后再看失败" })
                }
            } finally {
                adding.remove(key)
            }
        }
    }
}

/**
 * F5 / 刷新按钮的统一信号。页面视图模型创建时注册自己的刷新动作，
 * 外壳按键只发一次 tick，由「当前在组合里」的页面执行——播放器盖在上面时列表不抢刷新。
 */
object PageRefresh {
    var tick by mutableIntStateOf(0)
        private set

    private val handlers = linkedMapOf<Any, () -> Unit>()

    fun request() {
        tick++
    }

    fun register(token: Any, action: () -> Unit) {
        handlers[token] = action
    }

    fun unregister(token: Any) {
        handlers.remove(token)
    }

    /** 只刷新最后注册（最上层）的页面。 */
    fun refreshCurrent() {
        handlers.values.lastOrNull()?.invoke()
    }
}

/**
 * 页面在组合里时注册刷新动作，离开组合自动注销。
 * 用组合位置而不是 ViewModel 生命周期做判据：tab 页的 ViewModel 会存活到离开外壳，
 * 但页面内容早已不在组合里，不该响应 F5。
 */
@Composable
fun RegisterPageRefresh(onRefresh: () -> Unit) {
    val token = remember { Any() }
    val latest = rememberUpdatedState(onRefresh)
    DisposableEffect(token) {
        PageRefresh.register(token) { latest.value.invoke() }
        onDispose { PageRefresh.unregister(token) }
    }
}
