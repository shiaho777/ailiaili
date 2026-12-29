package app.ailiaili.core.network

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.QualityChange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlaybackDecodeTest {
    private val host = "https://upos-sz-mirrorcos.bilivideo.com"

    private fun decode(video: String, tracks: String = "") = assertNotNull(
        decodeDash(JSONObject("""{"video":[$video]$tracks}"""), 9000, 80, AppSettings()),
    )

    @Test
    fun unsupportedCodecDoesNotEliminateAnEntireQuality() {
        val dash = JSONObject("""{"video":[
            {"id":80,"codecs":"hev1","base_url":"$host/hevc"},
            {"id":80,"codecs":"avc1","base_url":"$host/avc"},
            {"id":64,"codecs":"avc1","base_url":"$host/720"}
        ]}""")
        val info = assertNotNull(decodeDash(dash, 1000, 80, AppSettings()) { setOf(it.first()) })
        assertEquals(80, info.actualQn)
        assertEquals("$host/avc", info.videoUrl)
        assertEquals(listOf(80, 64), info.qualities.map { it.qn })
        assertEquals("hev1", info.selection?.filteredCodec)
        assertNull(info.selection?.change)
        val restored = assertNotNull(decodeDash(dash, 1000, 80, AppSettings()) { it.toSet() })
        assertEquals("$host/hevc", restored.videoUrl)
        assertEquals(true, restored.selection?.restoredCandidates)
        assertNull(restored.selection?.filteredCodec)
        val reduced = assertNotNull(decodeDash(dash, 1000, 80, AppSettings()) { it.take(2).toSet() })
        assertEquals(64, reduced.actualQn)
        assertEquals(QualityChange.Filtered, reduced.selection?.change)
    }

    @Test
    fun missingQualityAndUnknownReasonStayDistinct() {
        val lower = """{"id":64,"codecs":"avc1","base_url":"$host/720"}"""
        assertEquals(QualityChange.Missing, decode(lower).selection?.change)
        assertEquals(QualityChange.Unknown, decode("""{"id":80},$lower""").selection?.change)
        val single = decodeDurl(JSONObject("""{"quality":64,"durl":[{"url":"$host/file"}]}"""), qn = 80)
        assertEquals(QualityChange.Unknown, single?.selection?.change)
    }

    @Test
    fun unusableVideoDoesNotHidePlayableSiblings() {
        val info = decode(
            """
            {"id":80,"codecs":"hev1","baseUrl":"https://example.org/a"},
            {"id":80,"codecs":"avc1","backup_url":["$host/b"]},
            {"id":64,"codecs":"avc1","base_url":"$host/c"},
            {"id":32,"codecs":"avc1"}
            """,
        )
        assertEquals("$host/b", info.videoUrl)
        assertEquals(listOf(80, 64), info.qualities.map { it.qn })
    }

    @Test
    fun defaultAacTrackAndCodecReferToTheSamePlayableSource() {
        val info = decode(
            """{"id":80,"base_url":"$host/v"}""",
            ""","audio":[{"id":30280,"codecs":"missing"},{"id":30280,"codecs":"mp4a","bandwidth":192000,"base_url":"$host/a"}],
            "dolby":{"audio":[{"id":30250,"bandwidth":500000,"codecs":"ec-3","baseUrl":"$host/d"}]},
            "flac":{"audio":{"id":30251,"bandwidth":900000,"codecs":"flac","baseUrl":"$host/f"}}""",
        )
        val lossless = info.withAudio(info.audioQualities.single { it.id == 30251 })
        assertEquals(30251, lossless.audioQn)
        assertEquals("$host/f", lossless.audioUrl)
        assertEquals("flac", lossless.audioCodecs)
        assertEquals(30280, info.audioQn)
        assertEquals("$host/a", info.audioUrl)
        assertEquals("mp4a", info.audioCodecs)
        assertEquals(listOf(30250, 30251, 30280), info.audioQualities.map { it.id })
    }

    @Test
    fun sameQualityUsesHighestBandwidthAndFallsBackToLossless() {
        val info = decode(
            """{"id":80,"baseUrl":"$host/v"}""",
            ""","flac":{"id":30251,"bandwidth":400,"codecs":"flac","baseUrl":"$host/high",
            "audio":{"id":30251,"bandwidth":100,"codecs":"low","baseUrl":"$host/low"}}""",
        )
        assertEquals("$host/high", info.audioUrl)
        assertEquals("flac", info.audioCodecs)
    }

    @Test
    fun directRouteWinsWithinTheRequestedQualityWithoutRewritingHostBoundUrls() {
        val pinned = "https://a.mcdn.bilivideo.cn/h?os=mcdn"
        val dash = JSONObject("""{"video":[
            {"id":80,"codecs":"hev1","base_url":"$pinned"},
            {"id":80,"codecs":"avc1","base_url":"$host/avc","backup_url":["$pinned"]},
            {"id":64,"codecs":"hev1","base_url":"$host/720"}
        ]}""")
        val settings = AppSettings(blockPcdn = true)
        val info = assertNotNull(decodeDash(dash, 20000, 80, settings))
        assertEquals("$host/avc", info.videoUrl)
        assertEquals(80, info.actualQn)
        assertEquals(emptyList(), info.backupUrls)
        assertNull(info.videoStandby)
        assertEquals(true, info.selection?.avoidedPcdn)
        val unrestricted = decodeDash(dash, 20000, 80, settings.copy(blockPcdn = false))
        assertEquals(pinned, unrestricted?.videoUrl)
        assertEquals(false, unrestricted?.selection?.avoidedPcdn)
        val onlyHevc = decodeDash(dash, 20000, 80, settings) { setOf(it[1]) }
        assertEquals(pinned, onlyHevc?.videoUrl)
    }

    @Test
    fun selectingAnotherCodecCannotInflateTheStreamAtTheSameQuality() {
        val pinned = "https://a.mcdn.bilivideo.cn/h?os=mcdn"
        fun stream(rate: Int) = decodeDash(JSONObject("""{"video":[
            {"id":80,"codecs":"hev1","bandwidth":820000,"base_url":"$pinned"},
            {"id":80,"codecs":"avc1","bandwidth":$rate,"base_url":"$host/avc"}
        ]}"""), 20000, 80, AppSettings(blockPcdn = true))
        assertEquals(pinned, stream(1700000)?.videoUrl)
        assertEquals(pinned, stream(0)?.videoUrl)
        assertEquals("$host/avc", stream(820000)?.videoUrl)
        assertEquals("$host/avc", stream(720000)?.videoUrl)
    }

    @Test
    fun standbyRespectsModeTrackSignaturesAndDesktopRangePolicy() {
        val primary = "$host/main?token=primary"
        val pinned = "https://a.mcdn.bilivideo.cn/one?os=mcdn"
        val conditional = "https://upos-sz-mirrorhw.bilivideo.com/two"
        val direct = "https://upos-sz-mirrorali.bilivideo.com/another?token=second"
        val auto = AppSettings(cdnMode = CdnMode.Auto, blockPcdn = true)
        val backups = listOf(pinned, conditional, direct)
        assertEquals(direct, CdnPicker.startupAlternative(primary, backups, auto))
        assertNull(CdnPicker.startupAlternative(pinned, emptyList(), auto))
        assertNull(CdnPicker.startupAlternative(primary, backups, auto.copy(cdnMode = CdnMode.Manual)))
        assertNull(CdnPicker.startupAlternative(primary, backups, auto.copy(cdnMode = CdnMode.Server)))
        assertEquals("https://upos-sz-mirrorali.bilivideo.com/main?token=primary",
            CdnPicker.startupAlternative(primary, emptyList(), auto))
        val info = decodeDurl(JSONObject("""{"durl":[{"url":"$primary","backup_url":["$pinned","$direct"]}]}"""), auto)
        assertEquals(direct, info?.videoStandby)
        assertEquals(listOf(direct), info?.backupUrls)
    }

    private fun live(codecs: String) = decodeLivePlay(
        JSONObject("""{"live_status":1,"playurl_info":{"playurl":{"stream":[{"format":[{"codec":[$codecs]}]}]}}}"""),
        80,
    )

    @Test
    fun liveStreamTriesEveryHostAndUsesSelectedCodecQuality() {
        val result = live(
            """
            {"base_url":"/a","current_qn":80,"url_info":[{"host":"https://example.org"}]},
            {"base_url":"/b","current_qn":64,"accept_qn":[64,32,64],
             "url_info":[{},{"host":"$host","extra":"?key=1"}]}
            """,
        )
        assertEquals("$host/b?key=1", result.url)
        assertEquals(64, result.currentQn)
        assertEquals(listOf(64, 32), result.qualities.map { it.qn })
    }

    @Test
    fun liveStreamRejectsEveryUnapprovedHost() {
        assertFailsWith<IllegalStateException> {
            live("""{"base_url":"/v","url_info":[{"host":"https://example.org"}]}""")
        }
    }
}
