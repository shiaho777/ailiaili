package app.ailiaili.core.data

import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class TimeNote(val playback: ResumePlayback, val text: String) {
    val id get() = "${playback.mediaKey}:${playback.positionMs / 1000}"
}

data class OfflinePlan(val minutes: Int = 45, val items: List<VideoItem> = emptyList())

data class PinnedSearch(val keyword: String, val kind: ContentKind, val order: String)

fun List<FavFolder>.pinnedFirst(pins: List<Long>): List<FavFolder> {
    if (pins.isEmpty()) return this
    val rank = pins.withIndex().associate { it.value to it.index }
    return sortedBy { rank[it.id] ?: Int.MAX_VALUE }
}

class PersonalLibrary(private val file: AppFile) {
    private val entries = MutableStateFlow<List<TimeNote>>(emptyList())
    val notes = entries.asStateFlow()
    private val shortcuts = MutableStateFlow<List<PinnedSearch>>(emptyList())
    val searches = shortcuts.asStateFlow()
    private val folders = MutableStateFlow<List<Long>>(emptyList())
    val pinnedFolders = folders.asStateFlow()
    private val regions = MutableStateFlow<List<Int>>(emptyList())
    val pinnedRegions = regions.asStateFlow()
    private val priorities = MutableStateFlow<List<String>>(emptyList())
    val watchLaterPins = priorities.asStateFlow()
    private val plan = MutableStateFlow(OfflinePlan())
    val offlinePlan = plan.asStateFlow()
    private var readable = true

    init {
        if (file.exists()) runCatching {
            val root = JSONObject(file.readText())
            root.optJSONArray("offlinePlan")?.let { array ->
                val items = (0 until array.length()).mapNotNull { index ->
                    val row = array.optJSONObject(index) ?: return@mapNotNull null
                    VideoItem(
                        bvid = row.optString("bvid"), cid = row.optLong("cid"), aid = row.optLong("aid"),
                        title = row.optString("title"), cover = row.optString("cover"), durationSec = row.optInt("duration"),
                    ).takeIf { it.bvid.isNotBlank() && it.cid >= 0 }
                }.distinctBy { it.bvid to it.cid }
                plan.value = OfflinePlan(root.optInt("offlineMinutes", 45).coerceIn(1, 360), items)
            }
            root.optJSONArray("notes")?.let { array ->
                entries.value = (0 until array.length()).mapNotNull { index ->
                    val row = array.optJSONObject(index) ?: return@mapNotNull null
                    val item = row.toPlayback(requireResume = false) ?: return@mapNotNull null
                    TimeNote(item, row.optString("text"))
                }.distinctBy { it.id }
            }
            root.optJSONArray("searches")?.let { array ->
                shortcuts.value = (0 until array.length()).mapNotNull { index ->
                    val row = array.optJSONObject(index) ?: return@mapNotNull null
                    val kind = ContentKind.entries.find { it.name == row.optString("kind") } ?: return@mapNotNull null
                    val word = row.optString("keyword").trim().ifEmpty { return@mapNotNull null }
                    PinnedSearch(word, kind, row.optString("order"))
                }.distinct()
            }
            root.optJSONArray("watchLaterPins")?.let { array ->
                priorities.value = (0 until array.length()).map { array.optString(it) }.filter(String::isNotBlank).distinct()
            }
            root.optJSONArray("pinnedRegions")?.let { array ->
                regions.value = (0 until array.length()).mapNotNull { array.optString(it).toIntOrNull() }.distinct()
            }
            root.optJSONArray("pinnedFolders")?.let { array ->
                folders.value = (0 until array.length()).mapNotNull { array.optString(it).toLongOrNull() }.distinct()
            }
        }.onFailure { readable = false }
    }

    suspend fun save(note: TimeNote) = change {
        require(note.playback.positionMs >= 0 && note.playback.video.cid > 0 && note.playback.video.bvid.isNotBlank())
        persist(notes = listOf(note.copy(text = note.text.trim())) + entries.value.filterNot { it.id == note.id })
    }

    suspend fun remove(note: TimeNote) = change {
        persist(notes = entries.value.filterNot { it.id == note.id })
    }

    suspend fun pin(search: PinnedSearch, pinned: Boolean) = change {
        val rest = shortcuts.value - search
        persist(searches = if (pinned) listOf(search) + rest else rest)
    }

    suspend fun pinRegion(tid: Int, pin: Boolean) = change {
        val rest = regions.value - tid
        persist(pinnedRegions = if (pin) listOf(tid) + rest else rest)
    }

    suspend fun pinFolder(id: Long, pin: Boolean) = change {
        val rest = folders.value - id
        persist(pinnedFolders = if (pin) listOf(id) + rest else rest)
    }

    suspend fun pinWatchLater(keys: List<String>, pin: Boolean) = change {
        val selected = keys.filter(String::isNotBlank).toSet()
        val rest = priorities.value.filterNot { it in selected }
        persist(watchLaterPins = if (pin) selected.toList() + rest else rest)
    }

    suspend fun appendToPlan(items: List<VideoItem>) = withContext(ioDispatcher) {
        synchronized(this@PersonalLibrary) {
            runCatching {
                val previous = plan.value
                val merged = (previous.items + items.filter { it.bvid.isNotBlank() && it.cid > 0 && !it.isLive })
                    .distinctBy { it.bvid to it.cid }
                val added = merged.size - previous.items.size
                if (added > 0) persist(offlinePlan = previous.copy(items = merged))
                added
            }
        }
    }

    suspend fun savePlan(value: OfflinePlan) = change {
        require(value.minutes in 1..360 && value.items.all { it.bvid.isNotBlank() && it.cid >= 0 && !it.isLive })
        persist(offlinePlan = value.copy(items = value.items.distinctBy { it.bvid to it.cid }))
    }

    private suspend fun change(block: () -> Unit) = withContext(ioDispatcher) {
        synchronized(this@PersonalLibrary) { runCatching { block() }.isSuccess }
    }

    private fun persist(
        notes: List<TimeNote> = entries.value,
        searches: List<PinnedSearch> = shortcuts.value,
        pinnedRegions: List<Int> = regions.value,
        pinnedFolders: List<Long> = folders.value,
        offlinePlan: OfflinePlan = plan.value,
        watchLaterPins: List<String> = priorities.value,
    ) {
        check(readable)
        val marks = JSONArray()
        notes.forEach { marks.put(it.playback.toJson().put("text", it.text)) }
        val pins = JSONArray()
        searches.forEach {
            pins.put(JSONObject().put("keyword", it.keyword).put("kind", it.kind.name).put("order", it.order))
        }
        val root = JSONObject().put("notes", marks).put("searches", pins)
            .put("pinnedFolders", JSONArray().apply { pinnedFolders.forEach { put(it.toString()) } })
        root.put("pinnedRegions", JSONArray().apply { pinnedRegions.forEach { put(it) } })
        root.put("watchLaterPins", JSONArray().apply { watchLaterPins.forEach { put(it) } })
        val videos = JSONArray()
        offlinePlan.items.forEach {
            videos.put(JSONObject().put("bvid", it.bvid).put("cid", it.cid).put("aid", it.aid)
                .put("title", it.title).put("cover", it.cover).put("duration", it.durationSec))
        }
        root.put("offlinePlan", videos).put("offlineMinutes", offlinePlan.minutes)
        file.writeTextAtomic(root.toString())
        priorities.value = watchLaterPins
        plan.value = offlinePlan
        regions.value = pinnedRegions
        folders.value = pinnedFolders
        entries.value = notes
        shortcuts.value = searches
    }
}
