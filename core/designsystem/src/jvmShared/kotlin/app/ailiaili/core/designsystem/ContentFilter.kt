package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.BlockedUp
import app.ailiaili.core.model.VideoItem

internal data class ContentRules(
    val title: String = "",
    val up: String = "",
    val blockedUps: List<BlockedUp> = emptyList(),
    val blockedTitles: List<String> = emptyList(),
) {
    fun withImportedUps(incoming: List<BlockedUp>): ContentRules {
        val known = blockedUps.mapTo(mutableSetOf()) { it.mid }
        val additions = incoming.asSequence().filter { it.mid > 0 && known.add(it.mid) }
            .take((200 - blockedUps.size).coerceAtLeast(0))
            .map { it.copy(name = it.name.trim().take(80)) }
            .toList()
        return copy(blockedUps = blockedUps + additions)
    }
}

/**
 * 全站视频列表共用的屏蔽。
 *
 * 两类规则叠加生效：
 * · 关键词：标题 / UP 名包含任意一个词（首页面板手输）；
 * · 精确规则：屏蔽某个 UP（优先按 mid，没有 mid 时按完全同名）或某个标题（完全相同）。
 *
 * 精确规则会写回设置，重启不丢。列表页只负责用 [allows] 过滤。
 */
object ContentFilter {
    internal var rules by mutableStateOf(ContentRules())
        private set

    val active: Boolean
        get() = titleTerms.isNotEmpty() || upTerms.isNotEmpty() ||
            rules.blockedUps.isNotEmpty() || rules.blockedTitles.isNotEmpty()

    // 分词结果做派生缓存：allows() 在长列表里逐项调用，
    // 不能每条视频都重新 split 一遍关键词字符串。
    private val titleTerms: List<String> by androidx.compose.runtime.derivedStateOf { split(rules.title) }
    private val upTerms: List<String> by androidx.compose.runtime.derivedStateOf { split(rules.up) }

    /** 启动时从设置恢复一次。不要在设置变化时反复调用，否则会打断正在输入的关键词。 */
    fun load(settings: AppSettings) {
        rules = ContentRules(settings.filterTitleKeyword, settings.filterUpKeyword, settings.blockedUps, settings.blockedTitles)
    }

    fun allows(item: VideoItem): Boolean {
        if (!active) return true
        if (titleTerms.any { item.title.contains(it, ignoreCase = true) }) return false
        if (upTerms.any { item.author.contains(it, ignoreCase = true) }) return false
        if (rules.blockedUps.any { rule -> matchesUp(rule, item) }) return false
        if (rules.blockedTitles.any { it == item.title }) return false
        return true
    }

    fun blockUp(mid: Long, name: String) {
        val safeMid = mid.coerceAtLeast(0)
        val safeName = name.trim().take(80)
        if (safeMid <= 0 && safeName.isBlank()) return
        if (rules.blockedUps.any { rule -> if (safeMid > 0) rule.mid == safeMid else rule.name == safeName }) return
        if (rules.blockedUps.size >= 200) {
            QuickActions.showToast("已屏蔽 200 位 UP 主，请先移除部分规则")
            return
        }
        applyRules(rules.copy(blockedUps = rules.blockedUps + BlockedUp(safeMid, safeName)))
    }

    fun blockTitle(title: String) {
        val safe = title.trim().take(200)
        if (safe.isBlank() || safe in rules.blockedTitles) return
        if (rules.blockedTitles.size >= 200) {
            QuickActions.showToast("已屏蔽 200 个标题，请先移除部分规则")
            return
        }
        applyRules(rules.copy(blockedTitles = rules.blockedTitles + safe))
    }

    internal fun applyRules(updated: ContentRules) {
        if (updated == rules) return
        AppGraph.repo.updateSettings {
            it.copy(
                filterTitleKeyword = updated.title,
                filterUpKeyword = updated.up,
                blockedUps = updated.blockedUps,
                blockedTitles = updated.blockedTitles,
            )
        }
        rules = updated
    }

    fun summary(): String {
        if (!active) return "未屏蔽任何内容"
        val parts = buildList {
            val keywords = titleTerms.size + upTerms.size
            if (keywords > 0) add("${keywords} 个关键词")
            if (rules.blockedUps.isNotEmpty()) add("${rules.blockedUps.size} 位 UP 主")
            if (rules.blockedTitles.isNotEmpty()) add("${rules.blockedTitles.size} 个标题")
        }
        return "当前规则：" + parts.joinToString(" · ")
    }

    private fun matchesUp(rule: BlockedUp, item: VideoItem): Boolean {
        if (rule.mid > 0 && item.ownerMid > 0) return rule.mid == item.ownerMid
        return rule.name.isNotBlank() && rule.name == item.author
    }

    private fun split(raw: String): List<String> =
        raw.split(' ', ',', '，', '、', ';', '；', '\t', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

/**
 * 列表过滤记忆化：只在源列表或屏蔽规则变化时重算。
 * 滚动、展开评论等无关重组不再对整页视频逐条跑 contains。
 * 无规则时直接返回原列表引用，零拷贝。
 */
@Composable
fun rememberFilteredVideos(items: List<VideoItem>): List<VideoItem> {
    val rules = ContentFilter.rules
    return androidx.compose.runtime.remember(items, rules) {
        if (!ContentFilter.active) items else items.filter { ContentFilter.allows(it) }
    }
}

/** 综合动态条目版（图文按作者/正文匹配同一套规则）。 */
@Composable
fun <T> rememberFilteredEntries(
    items: List<T>,
    allows: (T) -> Boolean,
): List<T> {
    val rules = ContentFilter.rules
    return androidx.compose.runtime.remember(items, rules) {
        if (!ContentFilter.active) items else items.filter(allows)
    }
}

/**
 * 当前页被屏蔽规则筛空、但还有下一页时，自动补一页。
 * 调用方传当前列表的 [shownEmpty]、分页状态和加载函数即可。
 */
@Composable
fun FilterAutoLoad(
    shownEmpty: Boolean,
    hasMore: Boolean,
    loading: Boolean,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(shownEmpty, hasMore, loading) {
        if (shownEmpty && hasMore && !loading) onLoadMore()
    }
}
