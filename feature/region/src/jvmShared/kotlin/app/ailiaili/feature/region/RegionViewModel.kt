package app.ailiaili.feature.region

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.model.PartitionCatalog
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.afterRegionPage
import app.ailiaili.core.network.RegionFeedDecode
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal val regions = PartitionCatalog.all.associateBy { it.tid }

internal data class RegionPage(
    val items: List<VideoItem> = emptyList(),
    val next: Int? = 1,
    val loading: Boolean = false,
    val error: String? = null,
    val retryPage: Int? = null,
    val revision: Int = 0,
) {
    val fresh get() = next == 1 && !loading && error == null

    fun accept(number: Int, page: RegionFeedDecode): RegionPage {
        val base = if (number == 1) emptyList() else items
        val seen = base.mapTo(hashSetOf()) { it.bvid }
        val outcome = afterRegionPage(number, page.items.map { it.bvid }, seen)
        return RegionPage(
            items = base + page.items.filter { it.bvid.isNotBlank() && seen.add(it.bvid) },
            next = outcome.nextDisplayId.takeUnless { page.ended || outcome.noMore },
            revision = if (number == 1) revision + 1 else revision,
        )
    }
}

internal class RegionViewModel(
    private val fetch: suspend (Int, Int) -> Result<RegionFeedDecode>,
) : ViewModel() {
    private val permits = Semaphore(3)
    private val requests = mutableMapOf<Int, Job>()
    var feeds by mutableStateOf<Map<Int, RegionPage>>(emptyMap())
        private set

    fun open(ids: List<Int>) = ids.forEach { if (it !in feeds) request(it, 1) }
    fun refresh(ids: List<Int>) = ids.forEach { request(it, 1) }
    fun retry(ids: List<Int>) = ids.forEach { id ->
        feeds[id]?.retryPage?.let { request(id, it) }
    }

    fun more(ids: List<Int>) {
        if (ids.any { feeds[it]?.loading != false || feeds[it]?.error != null }) return
        ids.forEach { id -> feeds[id]?.next?.let { request(id, it) } }
    }

    private fun request(id: Int, number: Int) {
        requests[id]?.cancel()
        val current = feeds[id] ?: RegionPage()
        feeds = feeds + (id to current.copy(loading = true, error = null, retryPage = null))
        requests[id] = viewModelScope.launch {
            val result = permits.withPermit { fetch(id, number) }
            ensureActive()
            val updated = result.fold(
                onSuccess = { current.accept(number, it) },
                onFailure = {
                    current.copy(loading = false, error = it.message?.takeIf(String::isNotBlank) ?: "加载失败", retryPage = number)
                },
            )
            feeds = feeds + (id to updated)
        }
    }
}

internal fun blendRegions(sources: Map<Int, List<VideoItem>>): List<VideoItem> {
    if (sources.size <= 1) return sources.values.firstOrNull().orEmpty()
    val seen = hashSetOf<String>()
    return buildList {
        for (i in 0 until sources.values.maxOf { it.size }) {
            for ((id, items) in sources) {
                val video = items.getOrNull(i) ?: continue
                if (seen.add(video.bvid)) add(video.copy(reason = regions[id]?.name.orEmpty()))
            }
        }
    }
}

internal enum class RegionSort(val label: String) { Recommended("推荐"), Recent("最新"), Views("最多播放") }

internal typealias Length = app.ailiaili.core.model.VideoLength

internal data class RegionFilter(
    val query: String = "",
    val length: Length = Length.Any,
    val unique: Boolean = false,
    val sort: RegionSort = RegionSort.Recommended,
) {
    val filtered get() = query.isNotBlank() || unique || length != Length.Any
    val manual get() = filtered || sort != RegionSort.Recommended

    fun apply(items: List<VideoItem>): List<VideoItem> {
        if (!manual) return items
        val words = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
        val matches = items.filter { v ->
            length.includes(v.durationSec) && words.all { word ->
                v.title.contains(word, true) || v.author.contains(word, true) || v.bvid.contains(word, true)
            }
        }
        val ranked = when (sort) {
            RegionSort.Recommended -> matches
            RegionSort.Recent -> matches.sortedByDescending { it.pubdate }
            RegionSort.Views -> matches.sortedByDescending { it.viewCount }
        }
        if (!unique) return ranked
        return ranked.distinctBy {
            when {
                it.ownerMid > 0 -> "uid-${it.ownerMid}"
                it.author.isNotBlank() -> "name-${it.author}"
                else -> it.stableKey
            }
        }
    }
}
