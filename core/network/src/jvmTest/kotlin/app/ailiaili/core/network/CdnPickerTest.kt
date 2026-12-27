package app.ailiaili.core.network

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.AudioQuality
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.CdnMode
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CdnPickerTest {
    private val auto = AppSettings(cdnMode = CdnMode.Auto)
    private val ali = "https://upos-sz-mirrorali.bilivideo.com"
    private val cos = "https://upos-sz-mirrorcos.bilivideo.com"
    private val pinned = "https://node.mcdn.bilivideo.cn/file?os=mcdn"

    @AfterTest
    fun reset() = CdnPicker.invalidate()

    @Test
    fun preparedSelectionUsesNewTrackMeasurementsAndRetainsSignedBackups() {
        val epoch = CdnPicker.measurementGeneration()
        val audio = AudioQuality(30280, "192K", "$cos/a?first", standby = "$ali/a?second")
        val original = PlayInfo(
            "$ali/v?first", audio.url, listOf("$cos/v?second"), 4000, emptyList(), 80,
            audioQn = audio.id, audioQualities = listOf(audio), retrySlowConnection = true,
        )
        CdnPicker.recordStartup("$cos/v", 20, false, epoch)
        CdnPicker.recordStartup("$ali/v", 300, false, epoch)
        CdnPicker.recordStartup("$cos/a", 200, false, epoch, audio = true)
        CdnPicker.recordStartup("$ali/a", 18, false, epoch, audio = true)
        val next = CdnPicker.reselectOpening(original, auto)
        assertEquals("$cos/v?second", next.videoUrl)
        assertEquals(listOf(original.videoUrl), next.backupUrls)
        assertEquals(original.videoUrl, next.videoStandby)
        assertEquals("$ali/a?second", next.audioUrl)
        assertEquals(audio.url, next.audioStandby)
        assertEquals(audio.id, next.audioQn)
        assertEquals(original, CdnPicker.reselectOpening(original, auto.copy(cdnMode = CdnMode.Server)))
    }

    @Test
    fun startupEstimatesExpireAndIgnoreResultsFromPreviousSettings() {
        var now = 0L
        val routes = RouteTimings { now }
        val epoch = routes.generation()
        assertEquals(15L, routes.standbyDelay("a"))
        routes.record("a", 50, false, epoch)
        assertEquals(70L, routes.standbyDelay("a"))
        routes.record("a", 120, false, epoch)
        assertEquals(40L, routes.standbyDelay("a"))
        routes.record("a", 320, false, epoch, overtaken = true)
        assertFalse(routes.validated("a"))
        assertEquals(25L, routes.standbyDelay("a"))
        routes.record("a", 6, true, epoch)
        assertEquals(0L, routes.standbyDelay("a"))
        now += 60_001
        assertEquals(15L, routes.standbyDelay("a"))
        routes.record("a", 78, false, epoch)
        assertTrue(routes.validated("a"))
        now += 180_001
        assertFalse(routes.validated("a"))
        routes.reset()
        routes.record("a", 9, false, epoch)
        assertEquals(150L, routes.cost("a"))
    }

    @Test
    fun connectionSetupDiscountExpiresAndNeverMasksStalls() {
        var now = 0L
        val routes = RouteTimings { now }
        val epoch = routes.generation()
        routes.record("cold", 210, false, epoch, setupMs = 160)
        assertEquals(90L, routes.cost("cold"))
        assertEquals(25L, routes.standbyDelay("cold"))
        now += 30_001
        assertEquals(210L, routes.cost("cold"))
        routes.record("cold", 460, true, epoch, setupMs = 400)
        assertEquals(10_000L, routes.cost("cold"))
        routes.record("clock", 100, false, epoch, setupMs = 200)
        assertEquals(100L, routes.cost("clock"))
    }

    @Test
    fun standbyLearnsOnAnEligibleMirrorAndUsesTheServersOwnUrlWhenPresent() {
        val origin = "https://other.bilivideo.com/file"
        val extra = "https://backup.bilivideo.com/backup"
        val direct = "$ali/official?token=original"
        assertEquals(direct, CdnPicker.startupAlternative(origin, listOf(extra, direct), auto))
        CdnPicker.recordStartup(extra, 17, false, CdnPicker.measurementGeneration())
        assertEquals(extra, CdnPicker.startupAlternative(origin, listOf(extra, direct), auto))
        assertEquals(extra, CdnPicker.startupAlternative(pinned, listOf(extra), auto))
    }

    @Test
    fun fastAudioDoesNotHideSlowVideoOrItsFailure() {
        val epoch = CdnPicker.measurementGeneration()
        CdnPicker.recordStartup("$cos/v", 36, false, epoch)
        CdnPicker.recordStartup("$ali/v", 300, false, epoch)
        CdnPicker.recordStartup("$cos/a", 240, false, epoch, audio = true)
        CdnPicker.recordStartup("$ali/a", 22, false, epoch, audio = true)
        val video = CdnPicker.pickVideo(listOf("$ali/v", "$cos/v"), auto)
        assertEquals("$cos/v", video)
        assertEquals("$ali/a", CdnPicker.pickAudio(listOf("$cos/a", "$ali/a"), video, auto))
        assertEquals(25L, CdnPicker.standbyDelayMs("$ali/v"))
        assertEquals(50L, CdnPicker.standbyDelayMs("$ali/a", audio = true))
        assertEquals(180L, CdnPicker.connectionRetryDelayMs("$ali/v"))
        CdnPicker.recordStartup("$ali/v", 7, true, epoch)
        assertEquals(0L, CdnPicker.standbyDelayMs("$ali/v"))
        assertEquals("$ali/a", CdnPicker.pickAudio(listOf("$cos/a", "$ali/a"), video, auto))
    }

    @Test
    fun nativeAudioDoesNotInheritAnUnmeasuredVideoMirror() {
        val video = "https://upos-sz-mirrorhwo1.bilivideo.com/v"
        assertEquals("$cos/a", CdnPicker.pickAudio(listOf("$cos/a"), video, auto))
        assertEquals("$ali/a", CdnPicker.pickAudio(listOf("$cos/a"), "$ali/v", auto.copy(cdnMode = CdnMode.Manual)))
        assertEquals(pinned, CdnPicker.pickAudio(listOf(pinned), "$ali/v", auto))
    }

    @Test
    fun measuredRoutesRetainTrackSpecificUrlsAndLeaveBoundSignaturesAlone() {
        val epoch = CdnPicker.measurementGeneration()
        CdnPicker.recordStartup("$ali/a", 41, false, epoch)
        CdnPicker.recordStartup("$cos/v", 350, false, epoch)
        val video = "$cos/v?token=video"
        val backup = "$ali/alternate?token=backup"
        assertEquals(backup, CdnPicker.pickVideo(listOf(video, backup), auto))
        assertEquals("$ali/v?token=video", CdnPicker.pickVideo(listOf(video), auto))
        assertEquals(pinned, CdnPicker.pickVideo(listOf(pinned), auto))
        assertNull(CdnPicker.startupAlternative(pinned, emptyList(), auto))
        val durl = JSONObject("""{"durl":[{"url":"$video","backup_url":["$backup"]}]}""")
        assertEquals(backup, decodeDurl(durl, auto)?.videoUrl)
        assertEquals(video, decodeDurl(durl, auto.copy(cdnMode = CdnMode.Server))?.videoUrl)
        CdnPicker.recordStartup("$ali/a", 4, true, epoch)
        assertEquals(video, CdnPicker.pickVideo(listOf(backup, video), auto))
        assertEquals(0L, CdnPicker.standbyDelayMs(backup))
        assertNull(CdnPicker.startupAlternative(video, listOf(backup), auto))
    }

    @Test
    fun onlyAutomaticPlaybackCanReconnectOnAnUnchangedSignedUrl() {
        val dash = JSONObject("""{"video":[{"id":80,"codecs":"hvc1","base_url":"$pinned"}]}""")
        val single = JSONObject("""{"durl":[{"url":"$pinned"}]}""")
        for (mode in CdnMode.entries) {
            val settings = auto.copy(cdnMode = mode)
            val split = checkNotNull(decodeDash(dash, 20000, 80, settings))
            assertEquals(pinned, split.videoUrl)
            assertNull(split.videoStandby)
            assertEquals(mode == CdnMode.Auto, split.retrySlowConnection)
            assertEquals(mode == CdnMode.Auto, decodeDurl(single, settings)?.retrySlowConnection)
        }
        assertEquals(240L, CdnPicker.connectionRetryDelayMs(pinned))
    }

    @Test
    fun probesRequireActualMediaAndAnExactIdentityRange() {
        fun sample(range: String, type: String = "video/mp4", code: Int = 206, encoding: String = "identity") =
            isValidCdnSample(HttpResponse(code, ByteArray(8), mapOf(
                "content-range" to listOf(range),
                "content-type" to listOf(type),
                "content-encoding" to listOf(encoding),
            )), 8)
        assertTrue(sample("bytes 0-7/120"))
        assertTrue(sample("bytes 0-7/8", "audio/mp4", 200))
        assertFalse(sample("bytes 0-7/100", "text/html", 200))
        assertFalse(sample("bytes 0-7/100", encoding = "gzip"))
        assertFalse(sample("bytes 4-11/100"))
        assertFalse(sample("bytes 0-7/5"))
        assertFalse(sample("bytes 0-6/100"))
        assertFalse(sample(""))
    }
}
