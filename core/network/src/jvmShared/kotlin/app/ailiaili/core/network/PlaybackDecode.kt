package app.ailiaili.core.network

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.AudioQuality
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.model.LiveQuality
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.QualityChange
import app.ailiaili.core.model.StreamSelection
import app.ailiaili.core.model.audioQnLabel
import app.ailiaili.core.model.Quality
import app.ailiaili.core.model.clampPlayableQn
import app.ailiaili.core.model.filterAllowedMediaUrls
import app.ailiaili.core.model.isAllowedMediaUrl
import app.ailiaili.core.model.qnLabel

private data class VideoStream(val probe: StreamProbe, val urls: List<String>, val bandwidth: Long)

internal fun decodeDash(
    dash: JSONObject,
    durationMs: Long,
    qn: Int,
    settings: AppSettings,
    unsupported: (List<StreamProbe>) -> Set<StreamProbe> = ::unsupportedStreams,
): PlayInfo? {
    var returnedRequested = false
    val streams = dash.arr("video")?.objects().orEmpty().mapNotNull { track ->
        val id = track.int("id")
        if (id == qn) returnedRequested = true
        val urls = urlsOf(track)
        if (id <= 0 || urls.isEmpty()) return@mapNotNull null
        VideoStream(
            StreamProbe(id, track.str("codecs"), track.int("width"), track.int("height")),
            urls, track.lng("bandwidth").coerceAtLeast(0),
        )
    }
    if (streams.isEmpty()) return null
    val excluded = unsupported(streams.map { it.probe })
    val compatible = streams.filterNot { it.probe in excluded }
    val playable = compatible.ifEmpty { streams }
    val available = playable.map { it.probe.qn }.distinct().sortedDescending()
    val target = clampPlayableQn(qn, available)
    val atQuality = playable.filter { it.probe.qn == target }
    val bestCodec = atQuality.maxBy { codecRank(it.probe.codecs) }
    val chosen = if (settings.blockPcdn && bestCodec.urls.all(CdnPicker::isPcdn)) {
        atQuality.filter { other ->
            val comparable = other.bandwidth == bestCodec.bandwidth || other.bandwidth in 1..bestCodec.bandwidth
            comparable && other.urls.any { !CdnPicker.isPcdn(it) }
        }.maxByOrNull { codecRank(it.probe.codecs) } ?: bestCodec
    } else bestCodec
    val videoUrl = CdnPicker.pickVideo(chosen.urls, settings)
    val backups = CdnPicker.poolOf(chosen.urls, settings).filter { it != videoUrl }
    val audio = decodeAudioTracks(dash, videoUrl, settings)
    val preferred = audio.filter { it.id == 30216 || it.id == 30232 || it.id == 30280 }
    val selected = preferred.ifEmpty { audio }.maxByOrNull { it.bandwidth }
    return PlayInfo(
        videoUrl = videoUrl,
        audioUrl = selected?.url,
        backupUrls = backups,
        videoStandby = CdnPicker.startupAlternative(videoUrl, backups, settings),
        retrySlowConnection = usesLibVlc && settings.cdnMode == CdnMode.Auto,
        durationMs = durationMs,
        qualities = available.map { Quality(it, qnLabel(it)) },
        actualQn = target,
        selection = StreamSelection(
            requestedQn = qn,
            change = when {
                qn <= 0 || qn == target -> null
                !returnedRequested -> QualityChange.Missing
                streams.any { it.probe.qn == qn } && qn !in available -> QualityChange.Filtered
                else -> QualityChange.Unknown
            },
            filteredCodec = if (compatible.isEmpty()) null else excluded.firstOrNull {
                it.qn == target && codecRank(it.codecs) > codecRank(bestCodec.probe.codecs)
            }?.codecs,
            restoredCandidates = compatible.isEmpty(),
            avoidedPcdn = chosen !== bestCodec,
        ),
        width = chosen.probe.width,
        height = chosen.probe.height,
        audioQn = selected?.id ?: 0,
        audioQualities = audio,
        videoCodecs = chosen.probe.codecs,
        audioCodecs = selected?.codecs.orEmpty(),
    )
}

private fun decodeAudioTracks(dash: JSONObject, videoUrl: String, settings: AppSettings): List<AudioQuality> {
    val sources = buildList {
        addAll(dash.arr("audio")?.objects().orEmpty())
        addAll(dash.obj("dolby")?.arr("audio")?.objects().orEmpty())
        dash.obj("flac")?.let { flac ->
            flac.obj("audio")?.let { add(it) }
            if (flac.int("id") > 0) add(flac)
        }
    }
    return sources.mapNotNull { track ->
        val id = track.int("id")
        val urls = urlsOf(track)
        if (id <= 0 || urls.isEmpty()) return@mapNotNull null
        val url = CdnPicker.pickAudio(urls, videoUrl, settings)
        AudioQuality(
            id = id,
            label = audioQnLabel(id),
            url = url,
            standby = CdnPicker.startupAlternative(url, urls, settings, audio = true),
            bandwidth = track.lng("bandwidth"),
            codecs = track.str("codecs"),
        )
    }.sortedByDescending { it.bandwidth }.distinctBy { it.id }.sortedBy { it.id }
}

private fun urlsOf(stream: JSONObject): List<String> = buildList {
    stream.str("baseUrl").takeIf { it.isNotBlank() }?.let { add(it) }
    stream.str("base_url").takeIf { it.isNotBlank() }?.let { add(it) }
    stream.arr("backupUrl")?.let { arr ->
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
    }
    stream.arr("backup_url")?.let { arr ->
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
    }
}.distinct().let { filterAllowedMediaUrls(it) }

private fun codecRank(codec: String): Int {
    val c = codec.lowercase()
    return when {
        c.startsWith("hev") || c.startsWith("hvc") -> 3
        c.startsWith("avc") -> 2
        c.startsWith("av01") -> 1
        else -> 0
    }
}

internal fun decodeLivePlay(data: JSONObject, qn: Int): LivePlayInfo {
    if (data.int("live_status") == 0) error("主播还没有开播")
    val play = data.obj("playurl_info")?.obj("playurl") ?: error("没有可用的直播流")
    val labels = play.arr("g_qn_desc")?.objects().orEmpty().associate { it.int("qn") to it.str("desc") }
    val accepted = linkedSetOf<Int>()
    var selectedUrl: String? = null
    var current = qn
    for (stream in play.arr("stream")?.objects().orEmpty()) {
        for (format in stream.arr("format")?.objects().orEmpty()) {
            for (codec in format.arr("codec")?.objects().orEmpty()) {
                val base = codec.str("base_url")
                if (base.isBlank()) continue
                val url = codec.arr("url_info")?.objects()?.firstNotNullOfOrNull { info ->
                    val host = info.str("host").takeIf { it.isNotBlank() } ?: return@firstNotNullOfOrNull null
                    (host + base + info.str("extra")).takeIf(::isAllowedMediaUrl)
                } ?: continue
                if (selectedUrl == null) {
                    selectedUrl = url
                    current = codec.int("current_qn").takeIf { it > 0 } ?: qn
                }
                val available = codec.arr("accept_qn") ?: continue
                for (i in 0 until available.length()) available.optInt(i).takeIf { it > 0 }?.let(accepted::add)
            }
        }
    }
    return LivePlayInfo(
        url = selectedUrl ?: error("没有可用的直播流"),
        currentQn = current,
        qualities = accepted.ifEmpty { labels.keys }.sortedDescending().map { LiveQuality(it, labels[it] ?: "Q$it") },
        liveStartSec = data.lng("live_time"),
        ownerMid = data.lng("uid"),
    )
}
