package app.ailiaili.core.network

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.CdnLine
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.USER_AGENT
import app.ailiaili.core.model.epochMs
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.model.isAllowedMediaUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal expect suspend fun warmMediaConnection(url: String)

object CdnPicker {
    private const val WINDOW = 96 * 1024
    private const val TTL_MS = 10 * 60 * 1000L
    private const val STALL_WINDOW_MS = 60_000L
    private const val STALL_COUNT_TO_BOOST = 2
    private const val STALL_BOOST_MS = 1_000
    private const val STALL_RECORD_CAP = 8

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val gate = Any()
    private var probeJob: Job? = null

    private val warmed = mutableMapOf<String, Long>()
    private val timings = RouteTimings()
    private val mirrors = listOfNotNull(CdnLine.byId("ali"), CdnLine.byId("cos"))

    suspend fun warmConnection(url: String) {
        if (!usesLibVlc || !url.startsWith("https://") || !isAllowedMediaUrl(url) || !swappable(url)) return
        val host = hostOf(url).lowercase()
        synchronized(gate) {
            val now = epochMs()
            warmed.entries.removeAll { now - it.value !in 0L until 30_000L }
            if (host in warmed || warmed.size >= 4) return
            warmed[host] = now
        }
        warmMediaConnection(url)
    }

    fun measurementGeneration(): Long = timings.generation()

    fun recordStartup(
        url: String,
        elapsedMs: Long,
        failed: Boolean,
        generation: Long,
        overtaken: Boolean = false,
        audio: Boolean = false,
        setupMs: Long = 0,
    ) {
        if (isAllowedMediaUrl(url)) {
            timings.record(hostOf(url).lowercase(), elapsedMs, failed, generation, overtaken, audio, setupMs)
        }
    }

    fun standbyDelayMs(url: String, audio: Boolean = false): Long = timings.standbyDelay(hostOf(url).lowercase(), audio)

    fun connectionRetryDelayMs(url: String, audio: Boolean = false): Long = timings.reconnectDelay(hostOf(url).lowercase(), audio)

    private var cachedHost: String? = null
    private var cachedAt = 0L

    /** 最近一轮测速冠军的吞吐（字节/秒），给 BufferPolicy 自动档用。 */
    @Volatile
    var lastMeasuredBytesPerSecond: Long = 0L
        private set

    private val stallLock = Any()
    private val stallTimes = mutableMapOf<String, MutableList<Long>>()

    fun cancelProbe() = synchronized(gate) {
        probeJob?.cancel()
        probeJob = null
    }

    fun invalidate() {
        synchronized(gate) {
            cancelProbe()
            warmed.clear()
            timings.reset()
            cachedHost = null
            cachedAt = 0L
            lastMeasuredBytesPerSecond = 0L
        }
        synchronized(stallLock) { stallTimes.clear() }
    }

    /**
     * 上报一次播放中途卡顿。按 host 归因：同一家 CDN 的抖动才累加。
     * 只影响后续媒体，绝不在当前播放中途换源。
     */
    fun reportStall(url: String) {
        val host = hostOf(url)
        if (host.isBlank()) return
        val now = epochMs()
        synchronized(stallLock) {
            val list = stallTimes.getOrPut(host) { mutableListOf() }
            list += now
            list.removeAll { now - it > STALL_WINDOW_MS }
            if (list.size > STALL_RECORD_CAP) {
                list.subList(0, list.size - STALL_RECORD_CAP).clear()
            }
        }
    }

    /** 这条媒体要不要加深预读（毫秒）。60 秒内同 host 卡两次才触发。 */
    fun stallBoostMs(url: String): Int {
        val host = hostOf(url)
        if (host.isBlank()) return 0
        val now = epochMs()
        synchronized(stallLock) {
            val list = stallTimes[host] ?: return 0
            val recent = list.count { now - it <= STALL_WINDOW_MS }
            return if (recent >= STALL_COUNT_TO_BOOST) STALL_BOOST_MS else 0
        }
    }

    fun pickVideo(candidates: List<String>, settings: AppSettings): String {
        val pool = poolOf(candidates, settings)
        when (settings.cdnMode) {
            CdnMode.Server -> {
                val selected = pool.first()
                val prefix = if (selected == candidates.firstOrNull()) "跟随服务端" else "可用线路"
                CdnStatus.report.value = "$prefix：${hostOf(selected)}"
                return selected
            }
            CdnMode.Manual -> {
                val line = CdnLine.byId(settings.cdnManualId)
                val swapped = line?.let { swap(pool, it.host) }
                CdnStatus.report.value = if (swapped != null) "指定线路：${line.name}" else "指定线路不可用，先用服务端线路"
                return swapped ?: pool.first()
            }
            CdnMode.Auto -> synchronized(gate) {
                val preferred = preferredRoute(pool, freshHost())
                if (!usesLibVlc) scheduleProbe(preferred, pool)
                return preferred
            }
        }
    }

    fun reselectOpening(info: PlayInfo, settings: AppSettings): PlayInfo {
        if (!usesLibVlc || !info.retrySlowConnection || settings.cdnMode != CdnMode.Auto) return info
        val routes = listOf(info.videoUrl) + info.backupUrls
        val video = pickVideo(routes, settings)
        val backups = routes.filter { it != video }
        val selected = info.audioQualities.firstOrNull { it.url == info.audioUrl }
        val track = selected?.let {
            val candidates = listOfNotNull(it.url, it.standby?.takeIf { url -> timings.validated(hostOf(url), audio = true) })
            val audio = pickAudio(candidates, video, settings)
            it.copy(url = audio, standby = startupAlternative(audio, listOfNotNull(it.url, it.standby), settings, audio = true))
        }
        return info.copy(
            videoUrl = video,
            backupUrls = backups,
            videoStandby = startupAlternative(video, backups, settings),
            audioUrl = track?.url ?: info.audioUrl,
            audioQualities = if (track == null) info.audioQualities else info.audioQualities.map { if (it === selected) track else it },
        )
    }

    fun playbackStarted(video: String, backups: List<String>) = synchronized(gate) {
        scheduleProbe(video, listOf(video) + backups)
    }

    private fun scheduleProbe(preferred: String, pool: List<String>) {
        cancelProbe()
        val status = "自动选线：${labelOf(hostOf(preferred))}"
        if (freshHost() != null || pool.none(::swappable)) {
            CdnStatus.report.value = status
            return
        }
        probeJob = scope.launch {
            delay(2_000)
            val ranked = rank(pool)
            synchronized(gate) {
                if (isActive) publish(ranked)
            }
        }
        CdnStatus.report.value = "$status，稍后在后台测速"
    }

    internal fun pickSingle(pool: List<String>, settings: AppSettings): String =
        if (usesLibVlc && settings.cdnMode == CdnMode.Auto) preferredRoute(pool, null) else pool.first()

    private fun preferredRoute(pool: List<String>, measured: String?, audio: Boolean = false): String {
        val options = buildList {
            if (measured != null) swap(pool, measured)?.let(::add)
            addAll(pool)
            if (usesLibVlc) {
                for (mirror in mirrors) {
                    if (timings.validated(mirror.host, audio)) swap(pool, mirror.host)?.let(::add)
                }
            }
        }
        return options.minBy { routeCost(it, audio) }
    }

    private fun routeCost(url: String, audio: Boolean): Long {
        val host = hostOf(url).lowercase()
        val rangePenalty = if (usesLibVlc && isConditionalRangeHost(host)) 300L else 0L
        return timings.cost(host, audio) + rangePenalty
    }

    internal fun startupAlternative(url: String, candidates: List<String>, settings: AppSettings, audio: Boolean = false): String? {
        if (!usesLibVlc || settings.cdnMode != CdnMode.Auto) return null
        val primary = hostOf(url)
        val direct = candidates.filter {
            val host = hostOf(it)
            !host.equals(primary, true) && !isPcdn(it) && !isConditionalRangeHost(host)
        }
        val alternatives = if (!swappable(url)) direct else mirrors.mapNotNull { line ->
            if (line.host.equals(primary, true)) null
            else direct.firstOrNull { hostOf(it).equals(line.host, true) } ?: replaceHost(url, line.host)
        } + direct
        return alternatives.minByOrNull { routeCost(it, audio) }?.takeIf { routeCost(it, audio) < 10_000 }
    }

    fun pickAudio(candidates: List<String>, videoUrl: String, settings: AppSettings): String {
        val pool = poolOf(candidates, settings)
        val videoHost = hostOf(videoUrl)
        if (settings.cdnMode == CdnMode.Auto) {
            val ordered = pool.sortedBy { hostOf(it) != videoHost }
            return preferredRoute(ordered, synchronized(gate) { freshHost() }, audio = true)
        }
        if (settings.cdnMode == CdnMode.Manual && swappable(videoUrl)) {
            swap(pool, videoHost)?.let { return it }
        }
        return pool.firstOrNull { hostOf(it) == videoHost } ?: pool.first()
    }

    private fun freshHost(): String? {
        val host = cachedHost ?: return null
        if (epochMs() - cachedAt > TTL_MS) return null
        return host
    }

    private suspend fun rank(pool: List<String>): List<Pair<String, Long>> = coroutineScope {
        val permits = Semaphore(2)
        buildCandidates(pool).distinctBy(::hostOf).map { url ->
            async { permits.withPermit { probeOf(url)?.let { hostOf(url) to it } } }
        }.mapNotNull { it.await() }.sortedByDescending { it.second }
    }

    private fun publish(ranked: List<Pair<String, Long>>) {
        if (ranked.isEmpty()) {
            CdnStatus.report.value = "测速失败，继续用服务端线路"
            return
        }
        val winner = ranked.first()
        cachedHost = winner.first
        cachedAt = epochMs()
        lastMeasuredBytesPerSecond = winner.second
        val rest = ranked.drop(1).take(3).joinToString("，") {
            "${labelOf(it.first)} ${it.second / 1024}KB/s"
        }
        val head = "最快 ${labelOf(cachedHost)}（${winner.second / 1024}KB/s）"
        CdnStatus.report.value = if (rest.isBlank()) head else "$head；其次 $rest"
    }

    private fun buildCandidates(pool: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        pool.filterTo(seen, ::swappable)
        val template = pool.firstOrNull { swappable(it) }
        if (template != null) {
            CdnLine.all.forEach { line -> seen += replaceHost(template, line.host) }
        }
        val candidates = seen.toList()
        return if (usesLibVlc) candidates.filterNot { isConditionalRangeHost(hostOf(it)) }.ifEmpty { candidates } else candidates
    }

    private suspend fun probeOf(url: String): Long? {
        val started = System.nanoTime()
        val response = try {
            SharedHttp.probe.read(
                url,
                mapOf(
                    "Referer" to "https://www.bilibili.com/",
                    "User-Agent" to USER_AGENT,
                    "Range" to "bytes=0-${WINDOW - 1}",
                    "Accept-Encoding" to "identity",
                ),
                maxBytes = WINDOW,
            )
        } catch (_: java.io.IOException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (!isValidCdnSample(response, WINDOW)) return null
        val elapsed = (System.nanoTime() - started).coerceAtLeast(1_000_000)
        return response.body.size * 1_000_000_000L / elapsed
    }

    internal fun poolOf(candidates: List<String>, settings: AppSettings): List<String> {
        val raw = candidates.filter { it.isNotBlank() }.distinct()
        if (raw.isEmpty()) return raw
        val allowed = if (settings.blockPcdn) raw.filterNot(::isPcdn).ifEmpty { raw } else raw
        return retryOrder(allowed)
    }

    internal fun retryOrder(urls: List<String>): List<String> =
        if (usesLibVlc) urls.sortedBy { isConditionalRangeHost(hostOf(it)) } else urls

    private fun swap(pool: List<String>, host: String): String? {
        pool.firstOrNull { hostOf(it).equals(host, true) }?.let { return it }
        val template = pool.firstOrNull { swappable(it) } ?: return null
        return replaceHost(template, host)
    }

    private fun swappable(url: String): Boolean {
        val host = hostOf(url)
        return host.endsWith(".bilivideo.com", true) && !isPcdn(url)
    }

    private fun replaceHost(url: String, host: String): String {
        val scheme = if ("://" in url) url.substringBefore("://") else "https"
        val after = url.substringAfter("://", url)
        val restStart = after.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) after.length else it }
        val hostPart = after.substring(0, restStart)
        val rest = after.substring(restStart)
        val prefix = if ('@' in hostPart) hostPart.substringBeforeLast('@') + "@" else ""
        return "$scheme://$prefix$host$rest"
    }

    private fun hostOf(url: String?): String {
        if (url.isNullOrBlank()) return ""
        val after = url.substringAfter("://", url)
        val hostPort = after.substringBefore('/').substringBefore('?').substringBefore('#')
        return hostPort.substringAfter('@').substringBefore(':')
    }

    private fun labelOf(host: String?): String {
        if (host.isNullOrBlank()) return "未知线路"
        return CdnLine.all.firstOrNull { it.host.equals(host, ignoreCase = true) }?.name ?: host
    }

    fun canRefreshRoute(before: String, after: String): Boolean {
        if (before == after || !isAllowedMediaUrl(before) || !isAllowedMediaUrl(after)) return false
        return isPcdn(before) || !isPcdn(after)
    }

    internal fun isPcdn(url: String): Boolean {
        val after = url.substringAfter("://", url)
        val host = after.substringBefore('/').substringBefore('?').substringBefore('#').substringAfter('@').substringBefore(':')
        if (host.contains("mcdn.", ignoreCase = true) || host.contains("pcdn.", ignoreCase = true)) return true
        val query = url.substringAfter('?', "").substringBefore('#')
        return query.split('&').any { part ->
            val name = part.substringBefore('=')
            val value = part.substringAfter('=', "")
            name.equals("os", ignoreCase = true) && value.startsWith("mcdn", ignoreCase = true)
        }
    }
}

private val probeRange = Regex("bytes 0-([0-9]+)/([0-9]+)", RegexOption.IGNORE_CASE)

internal fun isValidCdnSample(response: HttpResponse, limit: Int): Boolean {
    if (response.code != 206 && response.code != 200) return false
    val type = response.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
    if (type != null && !type.startsWith("video/") && !type.startsWith("audio/") && type != "application/octet-stream") return false
    if (response.header("Content-Encoding")?.equals("identity", true) == false) return false
    response.header("Content-Length")?.let { if (it.toLongOrNull() != response.body.size.toLong()) return false }
    val range = response.header("Content-Range")?.let(probeRange::matchEntire) ?: return false
    val last = range.groupValues[1].toLongOrNull() ?: return false
    val total = range.groupValues[2].toLongOrNull() ?: return false
    return total > 0 && last == minOf(limit.toLong(), total) - 1 && last == response.body.lastIndex.toLong()
}

private val conditionalRangeHosts = setOf(
    "upos-sz-mirrorhw.bilivideo.com",
    "upos-sz-mirrorhwb.bilivideo.com",
    "upos-sz-mirrorhwo1.bilivideo.com",
    "upos-sz-mirror08c.bilivideo.com",
    "upos-tf-all-hw.bilivideo.com",
)

internal fun isConditionalRangeHost(host: String): Boolean = host.lowercase() in conditionalRangeHosts
