package app.ailiaili.feature.player

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.SponsorSegment
import app.ailiaili.core.model.SubtitleCue
import app.ailiaili.core.model.SubtitleTrack
import app.ailiaili.core.model.VideoShot
import app.ailiaili.core.model.ViewChapter
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PlaybackExtrasTest {
    @Test
    fun qualityChangesReuseAllMetadataAndLanguageChangesOnlyReloadCues() = runComposeUiTest {
        val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
            _, method, _ -> error(method.name)
        } as BiliRepository
        val requests = mutableListOf<String>()
        val repo = object : BiliRepository by unsupported {
            override suspend fun subtitles(bvid: String, cid: Long): Result<List<SubtitleTrack>> {
                requests += "tracks-$cid"
                return Result.success(listOf("en", "zh").map { SubtitleTrack(cid, it, it, "$it-$cid", false) })
            }
            override suspend fun subtitleCues(url: String): Result<List<SubtitleCue>> {
                requests += url
                return Result.success(listOf(SubtitleCue(0.0, 1.0, url)))
            }
            override suspend fun chapters(bvid: String, cid: Long): Result<List<ViewChapter>> {
                requests += "chapters-$cid"
                return Result.success(emptyList())
            }
            override suspend fun videoShot(bvid: String, cid: Long): Result<VideoShot?> {
                requests += "shot-$cid"
                return Result.success(null)
            }
            override suspend fun sponsor(bvid: String): Result<List<SponsorSegment>> {
                requests += "sponsor"
                return Result.success(emptyList())
            }
        }
        val part = mutableStateOf(1L)
        val language = mutableStateOf("")
        val timeline = mutableStateOf(false)
        val quality = mutableStateOf(80)
        lateinit var current: PlaybackExtras
        setContent {
            check(quality.value > 0)
            current = rememberPlaybackExtras(repo, "BV1", part.value, language.value, timeline.value) { error(it) }
            rememberSponsorSegments(repo, "BV1", true)
        }
        runOnIdle {
            assertEquals("zh-1", current.cues.single().text)
            assertEquals(setOf("tracks-1", "zh-1", "sponsor"), requests.toSet())
            timeline.value = true
        }
        runOnIdle {
            assertEquals(5, requests.size)
            quality.value = 32
        }
        runOnIdle {
            assertEquals(5, requests.size)
            language.value = "en"
        }
        runOnIdle {
            assertEquals(6, requests.size)
            assertEquals("en-1", current.cues.single().text)
            part.value = 2
        }
        runOnIdle {
            assertEquals("en-2", current.cues.single().text)
            assertEquals(10, requests.size)
            assertEquals(1, requests.count { it == "sponsor" })
        }
    }
}
