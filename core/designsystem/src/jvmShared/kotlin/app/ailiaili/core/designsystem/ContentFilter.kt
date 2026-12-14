package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.BlockedUp
import app.ailiaili.core.model.VideoItem

internal data class ContentRules(
    val title: String = "",
    val up: String = "",
    val blockedUps: List<BlockedUp> = emptyList(),
    val blockedTitles: List<String> = emptyList(),
    val includeTitle: String = "",
    val includeUp: String = "",
) {
    private val titleTerms = split(title)
    private val upTerms = split(up)
    private val includeTitleTerms = split(includeTitle)
    private val includeUpTerms = split(includeUp)
    val includedCount get() = includeTitleTerms.size + includeUpTerms.size
    val blockedCount get() = titleTerms.size + upTerms.size + blockedTitles.size + blockedUps.size

    fun allows(item: VideoItem): Boolean =
        allowsTitle(item.title) && allowsCreator(item.ownerMid, item.author)

    fun allowsTitle(title: String): Boolean =
        title !in blockedTitles && matchesKeywords(title, titleTerms, includeTitleTerms)

    fun allowsCreator(mid: Long, name: String): Boolean =
        matchesKeywords(name, upTerms, includeUpTerms) && blockedUps.none { rule ->
            if (rule.mid > 0 && mid > 0) rule.mid == mid else rule.name.isNotBlank() && rule.name == name
        }

    private fun matchesKeywords(value: String, blocked: List<String>, included: List<String>): Boolean =
        blocked.none { value.contains(it, ignoreCase = true) } &&
            (included.isEmpty() || included.any { value.contains(it, ignoreCase = true) })

    private fun split(raw: String): List<String> =
        raw.split(' ', ',', '，', '、', ';', '；', '\t', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun withImportedUps(incoming: List<BlockedUp>): ContentRules {
        val known = blockedUps.mapTo(mutableSetOf()) { it.mid }
        val additions = incoming.asSequence().filter { it.mid > 0 && known.add(it.mid) }
            .take((200 - blockedUps.size).coerceAtLeast(0))
            .map { it.copy(name = it.name.trim().take(80)) }
            .toList()
        return copy(blockedUps = blockedUps + additions)
    }
}

object ContentFilter {
    internal var rules by mutableStateOf(ContentRules())
        private set

    private val includedCount get() = rules.includedCount
    private val blockedCount get() = rules.blockedCount
    val active get() = includedCount + blockedCount > 0

    fun load(settings: AppSettings) {
        rules = ContentRules(
            title = settings.filterTitleKeyword,
            up = settings.filterUpKeyword,
            blockedUps = settings.blockedUps,
            blockedTitles = settings.blockedTitles,
            includeTitle = settings.includeTitleKeyword,
            includeUp = settings.includeUpKeyword,
        )
    }

    fun allows(item: VideoItem): Boolean = rules.allows(item)

    fun allowsTitle(title: String): Boolean = rules.allowsTitle(title)

    fun allowsCreator(mid: Long, name: String): Boolean = rules.allowsCreator(mid, name)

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

    internal fun applyRules(updated: ContentRules, repo: BiliRepository = AppGraph.repo) {
        if (updated == rules) return
        repo.updateSettings {
            it.copy(
                filterTitleKeyword = updated.title,
                filterUpKeyword = updated.up,
                includeTitleKeyword = updated.includeTitle,
                includeUpKeyword = updated.includeUp,
                blockedUps = updated.blockedUps,
                blockedTitles = updated.blockedTitles,
            )
        }
        rules = updated
    }

    fun summary(): String = buildList {
        if (includedCount > 0) add("只看条件 $includedCount 项")
        if (blockedCount > 0) add("屏蔽规则 $blockedCount 项")
    }.joinToString(" · ").ifEmpty { "尚未设置筛选条件" }
}

@Composable
fun rememberVideoFilter(): (VideoItem) -> Boolean = remember(ContentFilter.rules) {
    val active = ContentFilter.active
    val filter: (VideoItem) -> Boolean = { !active || ContentFilter.allows(it) }
    filter
}

/**
 * 列表过滤记忆化：只在源列表或屏蔽规则变化时重算。
 * 滚动、展开评论等无关重组不再对整页视频逐条跑 contains。
 * 无规则时直接返回原列表引用，零拷贝。
 */
@Composable
fun rememberFilteredVideos(items: List<VideoItem>): List<VideoItem> {
    val rules = ContentFilter.rules
    return remember(items, rules) {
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
    return remember(items, rules) {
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
    var requested by remember(shownEmpty, ContentFilter.rules) { mutableStateOf(false) }
    LaunchedEffect(shownEmpty, hasMore, loading, ContentFilter.rules) {
        if (shownEmpty && hasMore && !loading && !requested) {
            requested = true
            onLoadMore()
        }
    }
}
