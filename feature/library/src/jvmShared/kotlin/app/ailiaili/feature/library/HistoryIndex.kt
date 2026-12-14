package app.ailiaili.feature.library

import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.formatClock
import app.ailiaili.core.model.formatDay
import app.ailiaili.core.model.formatMonthDayHour
import java.time.LocalDate

internal enum class HistoryFilter(val label: String) {
    All("全部记录"), Watching("没看完"), Short("剩余 10 分钟内"), Finished("已看完"), Noted("有笔记"), Live("直播中");

    fun accepts(row: HistoryEntry) = when (this) {
        All -> true
        Watching -> row.stage == WatchStage.Started
        Short -> row.remaining in 1..600 && row.stage == WatchStage.Started
        Finished -> row.stage == WatchStage.Finished
        Noted -> row.notes.isNotEmpty()
        Live -> row.video.isLive && row.video.durationText == "直播中"
    }
}

internal data class HistoryEntry(val video: VideoItem, val notes: List<TimeNote>, val local: ResumePlayback? = null) {
    val key = video.stableKey
    val day = formatDay(video.pubdate)
    val time = if (day.isEmpty()) "" else formatMonthDayHour(video.pubdate).takeLast(5)
    val stage = video.stage()
    val remaining = video.durationSec - (video.historyProgressSec ?: 0)
    val startMs = when {
        video.isLive -> null
        local != null -> local.positionMs
        stage == WatchStage.Finished -> 0L
        video.cid > 0 && stage == WatchStage.Started -> video.historyProgressSec!! * 1000L
        else -> null
    }
    val status = when {
        video.isLive -> video.durationText
        stage == WatchStage.Finished -> "已看完"
        stage == WatchStage.Started && remaining > 0 -> "还剩 ${formatClock(remaining * 1000L)}"
        stage == WatchStage.Started -> "已看 ${formatClock(video.historyProgressSec!! * 1000L)}"
        stage == WatchStage.New -> "从头播放"
        else -> ""
    }
    private val terms = buildList {
        add(video.title)
        add(video.author)
        add(video.bvid)
        if (video.isLive) add(video.roomId.toString())
        if (video.aid > 0) add("av${video.aid}")
        add(day)
        add(time)
        local?.let { add(it.partLabel) }
        notes.forEach { add(it.text); add(it.playback.partLabel) }
    }

    fun matches(words: List<String>) = words.all { word -> terms.any { it.contains(word, ignoreCase = true) } }
}

internal fun historyEntries(
    videos: List<VideoItem>, notes: List<TimeNote>, recent: List<ResumePlayback>, updated: (VideoItem) -> Long,
): List<HistoryEntry> {
    val grouped = notes.groupBy { it.playback.mediaKey }
    val positions = recent.associateBy { it.mediaKey }
    return videos.map { video ->
        if (video.isLive) return@map HistoryEntry(video, emptyList())
        val key = "${video.bvid}:${video.cid}"
        val local = positions[key]?.takeIf { updated(video) > video.pubdate * 1000 }
        val item = if (local == null) video else video.copy(
            historyProgressSec = (local.positionMs / 1000).toInt(),
            durationSec = (local.durationMs / 1000).toInt().takeIf { it > 0 } ?: video.durationSec,
        )
        HistoryEntry(item, grouped[key].orEmpty(), local)
    }
}

internal data class HistoryResults(
    val days: Map<String, Int>,
    val counts: Map<HistoryFilter, Int>,
    val shown: List<HistoryEntry>,
)

internal fun historyResults(
    entries: List<HistoryEntry>, query: String, date: String, filter: HistoryFilter, live: Boolean,
): HistoryResults {
    val words = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
    val matched = if (words.isEmpty()) entries else entries.filter { it.matches(words) }
    val onDate = if (date.isEmpty()) matched else matched.filter { it.day == date }
    val filters = HistoryFilter.entries.filter { it == HistoryFilter.All || (it == HistoryFilter.Live) == live }
    val days = matched.filter(filter::accepts).groupingBy { it.day }.eachCount()
    return HistoryResults(days, filters.associateWith { onDate.count(it::accepts) }, onDate.filter(filter::accepts))
}

internal fun historyLabel(day: String, today: LocalDate): String = when (day) {
    "" -> "更早"
    today.toString() -> "今天"
    today.minusDays(1).toString() -> "昨天"
    else -> day
}

internal fun historyWindow(entries: List<HistoryEntry>, key: String): List<HistoryEntry> {
    val index = entries.indexOfFirst { it.key == key }
    if (index < 0) return emptyList()
    return entries.subList((index - 3).coerceAtLeast(0), (index + 4).coerceAtMost(entries.size))
}
