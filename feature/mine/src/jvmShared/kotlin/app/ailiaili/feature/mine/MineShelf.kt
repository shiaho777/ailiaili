package app.ailiaili.feature.mine

import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.data.pinnedFirst
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.formatClock

internal enum class ShelfType(val label: String) {
    Video("视频"), Notes("笔记"), Folder("收藏夹")
}

internal enum class VideoFilter(val label: String) {
    All("全部视频"), Unfinished("未看完"), Short("还剩 10 分钟内"), Saved("已缓存");

    fun accepts(video: ShelfVideo) = when (this) {
        All -> true
        Unfinished -> video.resume != null
        Short -> video.remaining in 1L..600_000L
        Saved -> video.cache != null
    }
}

internal data class ShelfVideo(
    val key: String,
    val resume: ResumePlayback?,
    val notes: List<TimeNote>,
    val cache: CacheEntry?,
) {
    private val source = resume ?: notes.firstOrNull()?.playback
    val title = source?.video?.title?.ifBlank { null } ?: cache?.title.orEmpty()
    val part = source?.partLabel.orEmpty()
    val cover = source?.video?.cover?.ifBlank { null } ?: cache?.cover.orEmpty()
    val remaining = resume?.let { it.durationMs - it.positionMs } ?: 0L
    val author = source?.video?.author.orEmpty().trim()
    val mid = source?.video?.ownerMid ?: 0L
    val creatorKey = when {
        mid > 0 -> "mid:$mid"
        author.isNotBlank() -> "name:$author"
        else -> null
    }

    fun matches(words: List<String>, note: TimeNote? = null): Boolean {
        if (words.isEmpty()) return true
        val fields = listOf(title, part, author, key.substringBefore(':'), cache?.title.orEmpty(),
            note?.text.orEmpty(), (note?.playback ?: resume)?.let { formatClock(it.positionMs) }.orEmpty())
        return words.all { term -> fields.any { it.contains(term, ignoreCase = true) } }
    }
}

internal data class ShelfCreator(val key: String, val name: String, val mid: Long, val videos: Int, val notes: Int)

internal data class MineShelf(
    val recent: List<ResumePlayback>,
    val notes: List<TimeNote>,
    val offline: List<CacheEntry>,
    val folders: List<FavFolder>,
    val pins: List<Long>,
) {
    val orderedFolders = folders.pinnedFirst(pins)
    val videos = run {
        val progress = recent.associateBy { it.mediaKey }
        val marks = notes.groupBy { it.playback.mediaKey }
        val files = offline.associateBy { "${it.bvid}:${it.cid}" }
        (progress.keys + marks.keys + files.keys).map { key ->
            ShelfVideo(key, progress[key], marks[key].orEmpty().sortedBy { it.playback.positionMs }, files[key])
        }
    }
    val creators = videos.filter { it.creatorKey != null }.groupBy { requireNotNull(it.creatorKey) }.map { (key, rows) ->
        val mid = rows.first().mid
        val name = rows.firstOrNull { it.author.isNotBlank() }?.author ?: "UID $mid"
        ShelfCreator(key, name, mid, rows.size, rows.sumOf { it.notes.size })
    }

    fun results(creator: String?, query: String, filter: VideoFilter): ShelfResults {
        val terms = if (query.isBlank()) emptyList() else query.trim().split(Regex("\\s+"))
        val scoped = if (creator == null) videos else videos.filter { it.creatorKey == creator }
        val shown = scoped.filter { it.matches(terms) && (terms.isNotEmpty() || filter.accepts(it)) }
        val groups = scoped.mapNotNull { row ->
            val matches = if (terms.isEmpty()) row.notes else row.notes.filter { row.matches(terms, it) }
            matches.takeIf { it.isNotEmpty() }
        }
        val folders = if (creator != null) emptyList() else orderedFolders.filter { folder ->
            terms.all { folder.title.contains(it, ignoreCase = true) }
        }
        return ShelfResults(if (filter == VideoFilter.Short && terms.isEmpty()) shown.sortedBy { it.remaining } else shown,
            groups, folders)
    }
}

internal data class ShelfResults(
    val videos: List<ShelfVideo>, val groups: List<List<TimeNote>>, val folders: List<FavFolder>,
) {
    val noteCount = groups.sumOf { it.size }
    fun size(type: ShelfType) = when (type) {
        ShelfType.Video -> videos.size
        ShelfType.Notes -> noteCount
        ShelfType.Folder -> folders.size
    }
}

internal fun List<TimeNote>.outline(): String = buildString {
    val mark = this@outline.first().playback
    appendLine(listOf(mark.video.title, mark.partLabel, mark.video.author).filter(String::isNotBlank).distinct().joinToString(" · "))
    appendLine(mark.video.bvid)
    append(this@outline.joinToString("\n") { "${formatClock(it.playback.positionMs)}  ${it.text.ifBlank { "时间标记" }}" })
}
