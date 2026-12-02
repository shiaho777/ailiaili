package app.ailiaili.core.data

import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.model.SubtitleCue
import app.ailiaili.core.model.SubtitleTrack
import app.ailiaili.core.model.ViewChapter
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CachedPlaybackTest {
    @Test
    fun loadsSubtitleTracksWithoutRemoteUrlsAndIgnoresMissingSidecars() {
        val tmp = Files.createTempDirectory("ailiaili-offline-overlays").toFile()
        try {
            val file = tmp.resolve("part.mp4").apply { writeBytes(byteArrayOf(1)) }
            val entry = CacheEntry("BV1xx411c7mD", "Part", "", file.absolutePath, null, 80, 101)
            assertEquals(CachedPlayback(), readCachedPlayback(entry))

            val comment = Danmaku(4.0, "cached comment", 1, 0xABCDEF)
            val tracks = listOf(
                CachedSubtitle(
                    SubtitleTrack(1, "zh", "中文", "https://example.invalid/signed", false),
                    listOf(SubtitleCue(2.0, 5.0, "离线字幕")),
                ),
                CachedSubtitle(
                    SubtitleTrack(2, "en", "English", "https://example.invalid/signed", false),
                    listOf(SubtitleCue(2.0, 5.0, "Offline subtitle")),
                ),
            )
            writeCachedPlayback(entry, CachedPlayback(listOf(comment), tracks))
            val saved = readCachedPlayback(entry)
            assertEquals(listOf(comment), saved.danmaku)
            assertEquals(tracks.map { it.copy(track = it.track.copy(url = "")) }, saved.subtitles)
            val sidecar = tmp.resolve("playback.json")
            assertFalse(sidecar.readText().contains("example.invalid"))
            sidecar.writeText("""{"danmaku":[{"t":4,"s":"cached comment","c":11259375}],"subtitles":[]}""")
            assertEquals(CachedPlayback(danmaku = listOf(comment)), readCachedPlayback(entry))
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun successfulDanmakuSurvivesASubtitleFailureAndIsSkippedOnRetry() = kotlinx.coroutines.runBlocking {
        val tmp = Files.createTempDirectory("playback-extra-retry").toFile()
        try {
            val video = tmp.resolve("part.mp4").apply { writeBytes(byteArrayOf(1)) }
            val request = DownloadRequest("BVfixture", 1, "video", "", 80, includeDanmaku = true, includeSubtitles = true)
            val entry = CacheEntry(request.bvid, request.title, "", video.path, null, 80, request.cid)
            val unsupported = java.lang.reflect.Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
                _, method, _ -> error(method.name)
            } as BiliRepository
            var danmakuCalls = 0
            var subtitleCalls = 0
            val repo = object : BiliRepository by unsupported {
                override suspend fun chapters(bvid: String, cid: Long) = Result.success(emptyList<ViewChapter>())
                override suspend fun danmakuSegment(cid: Long, segmentIndex: Int): Result<List<Danmaku>> {
                    danmakuCalls++
                    return Result.success(listOf(Danmaku(3.0, "text", 1, 0xFFFFFF)))
                }
                override suspend fun subtitles(bvid: String, cid: Long): Result<List<SubtitleTrack>> {
                    subtitleCalls++
                    if (subtitleCalls == 1) return Result.failure(IllegalStateException("timeout"))
                    return Result.success(listOf(SubtitleTrack(1, "en", "English", "fixture", false)))
                }
                override suspend fun subtitleCues(url: String) = Result.success(listOf(SubtitleCue(1.0, 2.0, "saved")))
            }
            val failure = runCatching { cachePlaybackExtras(repo, request, entry) { true } }.exceptionOrNull()
            assertEquals("字幕保存失败", failure?.message)
            assertEquals("text", readCachedPlayback(entry).danmaku.single().text)
            cachePlaybackExtras(repo, request, entry) { true }
            assertEquals("saved", readCachedPlayback(entry).subtitles.single().cues.single().text)
            assertEquals(1, danmakuCalls)
            assertEquals(2, subtitleCalls)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun savesChaptersOnTheirOwnAndReadsThemInTimelineOrder() {
        val tmp = Files.createTempDirectory("ailiaili-offline-chapters").toFile()
        try {
            val file = tmp.resolve("part.mp4").apply { writeBytes(byteArrayOf(1)) }
            val entry = CacheEntry("BV1xx411c7mD", "Part", "", file.absolutePath, null, 80, 101)
            val start = ViewChapter(0, 20, "开头")
            val marker = ViewChapter(20, 0, "重点")
            writeCachedPlayback(entry, CachedPlayback(chapters = listOf(marker, start, marker, ViewChapter(-1, 0, "错误"))))
            assertEquals(CachedPlayback(chapters = listOf(start, marker)), readCachedPlayback(entry))
        } finally {
            tmp.deleteRecursively()
        }
    }
}
