package app.ailiaili.core.data

import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.model.SubtitleCue
import app.ailiaili.core.model.SubtitleTrack
import app.ailiaili.core.model.ViewChapter
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

data class CachedSubtitle(val track: SubtitleTrack, val cues: List<SubtitleCue>)

data class CachedPlayback(
    val danmaku: List<Danmaku> = emptyList(),
    val subtitles: List<CachedSubtitle> = emptyList(),
    val chapters: List<ViewChapter> = emptyList(),
    val danmakuComplete: Boolean = false,
    val subtitlesComplete: Boolean = false,
)

fun readCachedPlayback(entry: CacheEntry): CachedPlayback = runCatching {
    val file = cachedPlaybackFile(entry) ?: return CachedPlayback()
    val json = JSONObject(file.readText())
    val comments = json.optJSONArray("danmaku").objects().mapNotNull { row ->
        val time = row.optDouble("t").takeIf { it.isFinite() && it >= 0 } ?: return@mapNotNull null
        val text = row.optString("s").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        Danmaku(time, text, row.optInt("m", 1), row.optInt("c", 0xFFFFFF))
    }.sortedBy { it.timeSec }
    val subtitles = json.optJSONArray("subtitles").objects().mapNotNull { row ->
        val lan = row.optString("lan").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val cues = row.optJSONArray("cues").objects().mapNotNull { cue ->
            val start = cue.optDouble("from")
            val end = cue.optDouble("to")
            val text = cue.optString("text")
            if (!start.isFinite() || !end.isFinite() || start < 0 || end <= start || text.isBlank()) null
            else SubtitleCue(start, end, text)
        }.sortedBy { it.from }
        if (cues.isEmpty()) null else CachedSubtitle(
            SubtitleTrack(row.optLong("id"), lan, row.optString("label", lan), "", row.optBoolean("ai")), cues,
        )
    }.distinctBy { it.track.lan }
    val chapters = json.optJSONArray("chapters").objects().mapNotNull { row ->
        val from = row.optInt("from", -1)
        val to = row.optInt("to", 0)
        val title = row.optString("title").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        if (from < 0 || to < 0) null else ViewChapter(from, to, title)
    }.distinct().sortedBy { it.fromSec }
    CachedPlayback(comments, subtitles, chapters, json.optBoolean("danmakuComplete"), json.optBoolean("subtitlesComplete"))
}.getOrDefault(CachedPlayback())

internal fun writeCachedPlayback(entry: CacheEntry, assets: CachedPlayback) {
    if (assets == CachedPlayback()) return
    check(AppFile(entry.videoPath).isFile()) { "找不到已缓存的视频" }
    val file = checkNotNull(cachedPlaybackFile(entry)) { "找不到缓存目录" }
    val comments = JSONArray()
    assets.danmaku.forEach {
        comments.put(JSONObject().put("t", it.timeSec).put("s", it.text).put("m", it.mode).put("c", it.color))
    }
    val subtitles = JSONArray()
    assets.subtitles.forEach { subtitle ->
        val cues = JSONArray()
        subtitle.cues.forEach {
            cues.put(JSONObject().put("from", it.from).put("to", it.to).put("text", it.text))
        }
        val track = subtitle.track
        subtitles.put(JSONObject().put("id", track.id).put("lan", track.lan).put("label", track.label)
            .put("ai", track.ai).put("cues", cues))
    }
    val chapters = JSONArray()
    assets.chapters.forEach {
        chapters.put(JSONObject().put("from", it.fromSec).put("to", it.toSec).put("title", it.title))
    }
    file.writeTextAtomic(JSONObject().put("danmaku", comments).put("subtitles", subtitles).put("chapters", chapters)
        .put("danmakuComplete", assets.danmakuComplete).put("subtitlesComplete", assets.subtitlesComplete).toString())
}

internal suspend fun cachePlaybackExtras(
    repo: BiliRepository,
    request: DownloadRequest,
    entry: CacheEntry,
    networkAvailable: () -> Boolean,
) = coroutineScope {
    val previous = readCachedPlayback(entry)
    val chapters = async {
        if (previous.chapters.isNotEmpty() || !networkAvailable()) return@async previous.chapters
        withTimeoutOrNull(5_000) {
            repo.chapters(request.bvid, request.cid).getOrDefault(emptyList())
        }.orEmpty()
    }
    val danmaku = async {
        runCatching {
            if (!request.includeDanmaku || previous.danmakuComplete) return@runCatching previous.danmaku
            withTimeout(25_000) {
                val segments = ((entry.durationMs.coerceAtLeast(1L) - 1L) / 360_000L + 1L).coerceAtMost(200L)
                buildList {
                    for (segment in 1..segments.toInt()) {
                        check(networkAvailable())
                        addAll(repo.danmakuSegment(request.cid, segment).getOrThrow())
                    }
                }.distinct()
            }
        }
    }
    val subtitles = async {
        runCatching {
            if (!request.includeSubtitles || previous.subtitlesComplete) return@runCatching previous.subtitles
            withTimeout(25_000) {
                check(networkAvailable())
                repo.subtitles(request.bvid, request.cid).getOrThrow().distinctBy { it.lan }.mapNotNull { track ->
                    check(networkAvailable())
                    val cues = repo.subtitleCues(track.url).getOrThrow()
                    if (cues.isEmpty()) null else CachedSubtitle(track.copy(url = ""), cues)
                }
            }
        }
    }
    val comments = danmaku.await()
    val tracks = subtitles.await()
    writeCachedPlayback(entry, CachedPlayback(
        comments.getOrDefault(previous.danmaku), tracks.getOrDefault(previous.subtitles), chapters.await(),
        previous.danmakuComplete || request.includeDanmaku && comments.isSuccess,
        previous.subtitlesComplete || request.includeSubtitles && tracks.isSuccess,
    ))
    val failed = listOfNotNull("弹幕".takeIf { comments.isFailure }, "字幕".takeIf { tracks.isFailure })
    check(failed.isEmpty()) { failed.joinToString("和") + "保存失败" }
}

private fun cachedPlaybackFile(entry: CacheEntry): AppFile? =
    AppFile(entry.videoPath).parentFile?.let { AppFile(it, "playback.json") }

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull(::optJSONObject)
