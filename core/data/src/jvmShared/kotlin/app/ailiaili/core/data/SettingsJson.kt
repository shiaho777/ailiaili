package app.ailiaili.core.data

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.AppearanceOptions
import app.ailiaili.core.model.HeaderStyle
import app.ailiaili.core.model.LayoutMode
import app.ailiaili.core.model.NavigationStyle
import app.ailiaili.core.model.ThemePalette
import app.ailiaili.core.model.BackgroundTint
import app.ailiaili.core.model.BlockedUp
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.DesktopShortcut
import app.ailiaili.core.model.HoldPlaybackSpeed
import app.ailiaili.core.model.NETWORK_CACHING_DEFAULT_MS
import app.ailiaili.core.model.NETWORK_CACHING_MAX_MS
import app.ailiaili.core.model.NETWORK_CACHING_MIN_MS
import app.ailiaili.core.model.PlayerScale
import app.ailiaili.core.model.RecommendSource
import app.ailiaili.core.model.SponsorCategories
import app.ailiaili.core.model.StartupPage
import app.ailiaili.core.model.ThemeMode
import app.ailiaili.core.model.normalizeDesktopShortcuts
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject

fun previewSettingsBackup(text: String): AppSettings {
    val root = JSONObject(text)
    require(root.optInt("ailiailiSettingsBackup", 0) == 1) { "不是 ailiaili 的设置备份文件" }
    val settings = root.optJSONObject("settings") ?: error("备份里没有设置内容")
    return decodeAppSettings(settings)
}

internal fun decodeAppSettings(o: JSONObject): AppSettings = AppSettings(
    desktopShortcuts = o.optJSONObject("desktopShortcuts")?.let { shortcuts ->
        normalizeDesktopShortcuts(buildMap {
            DesktopShortcut.entries.forEach { action ->
                (shortcuts.opt(action.name) as? String)?.let { put(action, it) }
            }
        })
    }.orEmpty(),
    theme = runCatching { ThemeMode.valueOf(o.optString("theme", ThemeMode.System.name)) }.getOrDefault(ThemeMode.System),
    startupPage = StartupPage.entries.firstOrNull { it.name == o.optString("startupPage") } ?: StartupPage.Home,
    favoriteGrid = o.optBoolean("favoriteGrid", true),
    compactHomeGrid = o.optBoolean("compactHomeGrid", false),
    recommendSource = runCatching { RecommendSource.valueOf(o.optString("recommendSource", "Web")) }
        .getOrDefault(RecommendSource.Web),
    danmakuEnabled = o.optBoolean("danmakuEnabled", true),
    danmakuAreaPercent = o.optInt("danmakuAreaPercent", 25).coerceIn(25, 100),
    danmakuSmartFilter = o.optBoolean("danmakuSmartFilter", true),
    danmakuColorful = o.optBoolean("danmakuColorful", true),
    danmakuPillBackground = o.optBoolean("danmakuPillBackground", false),
    danmakuBlockKeywords = o.optString("danmakuBlockKeywords"),
    danmakuFilterScroll = o.optBoolean("danmakuFilterScroll", true),
    danmakuFilterFixed = o.optBoolean("danmakuFilterFixed", true),
    danmakuFilterColorful = o.optBoolean("danmakuFilterColorful", true),
    danmakuFilterAdvanced = o.optBoolean("danmakuFilterAdvanced", true),
    danmakuOpacityPercent = o.optInt("danmakuOpacityPercent", 100).coerceIn(30, 100),
    danmakuMaxOnScreen = o.optInt("danmakuMaxOnScreen", 80).coerceIn(10, 80),
    defaultQn = o.optInt("defaultQn", 80),
    noLogin1080 = o.optBoolean("noLogin1080", true),
    showRelated = o.optBoolean("showRelated", true),
    subtitleEnabled = o.optBoolean("subtitleEnabled", false),
    subtitleLan = o.optString("subtitleLan"),
    subtitleDelaySec = o.optDouble("subtitleDelaySec", 0.0),
    subtitleFontSp = o.optInt("subtitleFontSp", 17).coerceIn(12, 36),
    subtitleBottomPercent = o.optInt("subtitleBottomPercent", 4).coerceIn(0, 40),
    customUserAgent = o.optString("customUserAgent").trim().take(300),
    httpProxy = o.optString("httpProxy").trim().take(200),
    playbackSpeed = o.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.25f, 4f),
    holdPlaybackSpeed = HoldPlaybackSpeed.fromFactor(
        o.optDouble("holdPlaybackRate", o.optDouble("holdPlaybackSpeed").takeUnless { it == 3.0 } ?: 2.0),
    ),
    autoPlayNext = o.optBoolean("autoPlayNext", true),
    autoPlayRelated = o.optBoolean("autoPlayRelated", false),
    desktopHardwareDecoding = o.optBoolean("desktopHardwareDecoding", true),
    desktopHighQualityAudio = o.optBoolean("desktopHighQualityAudio", false),
    sponsorBlock = o.optBoolean("sponsorBlock", false),
    sponsorCategories = SponsorCategories.sanitize(o.optString("sponsorCategories")),
    cdnMode = if (!o.optBoolean("cdnModeMigrated", false)) {
        CdnMode.Server
    } else {
        runCatching { CdnMode.valueOf(o.optString("cdnMode", "Server")) }.getOrDefault(CdnMode.Server)
    },
    cdnManualId = o.optString("cdnManualId", "ali").ifBlank { "ali" },
    blockPcdn = o.optBoolean("blockPcdn", true),
    bufferAuto = o.optBoolean("bufferAuto", true),
    networkCachingMs = o.optInt("networkCachingMs", NETWORK_CACHING_DEFAULT_MS)
        .coerceIn(NETWORK_CACHING_MIN_MS, NETWORK_CACHING_MAX_MS),
    appearance = AppearanceOptions(
        palette = ThemePalette.entries.firstOrNull { it.name == o.optString("themePalette") } ?: ThemePalette.TonalSpot,
        pureBlack = o.optBoolean("pureBlackDark", false),
        nothingPalette = o.optBoolean("nothingPalette", false),
        serifTitles = o.optBoolean("serifTitles", false),
        layout = LayoutMode.entries.firstOrNull { it.name == o.optString("layoutMode") } ?: LayoutMode.Automatic,
        smallestWidth = o.optInt("smallestWidthDp", 0).takeIf { it in 320..1920 } ?: 0,
        headerStyle = HeaderStyle.entries.firstOrNull { it.name == o.optString("headerStyle") } ?: HeaderStyle.SolidFade,
        predictiveBack = o.optBoolean("predictiveBack", true),
        replayGuide = o.optBoolean("replayAppearanceGuide", false),
        navigation = NavigationStyle.entries.firstOrNull { it.name == o.optString("navigationStyle") } ?: NavigationStyle.Automatic,
    ),
    accentHex = o.optString("accentHex").takeUnless {
        o.optInt("accentPaletteVersion", 0) == 0 && it.equals("6F85AC", ignoreCase = true)
    }.orEmpty(),
    customAccentHex = o.optString("customAccentHex"),
    backgroundTint = BackgroundTint.entries.firstOrNull { it.name == o.optString("backgroundTint") } ?: BackgroundTint.Standard,
    fontPath = o.optString("fontPath"),
    accentFollowSystem = o.optBoolean("accentFollowSystem", false),
    autoCheckUpdate = o.optBoolean("autoCheckUpdate", true),
    skippedVersion = o.optString("skippedVersion"),
    acceptedDisclaimerVersion = run {
        val stored = o.optInt("acceptedDisclaimerVersion", 0)
        when {
            stored > 0 -> stored
            o.optBoolean("disclaimerAccepted", false) -> 1
            else -> 0
        }
    },
    closeToTray = o.optBoolean("closeToTray", true),
    liveStartNotify = o.optBoolean("liveStartNotify", true),
    previewMuted = o.optBoolean("previewMuted", false),
    playerVolume = o.optDouble("playerVolume", 0.8).toFloat().coerceIn(0f, 1f),
    lastAudiblePlayerVolume = o.optDouble("lastAudiblePlayerVolume", o.optDouble("playerVolume", 0.8))
        .toFloat().takeIf { it.isFinite() && it > 0f }?.coerceAtMost(1f) ?: 0.8f,
    downloadDir = o.optString("downloadDir"),
    downloadQuality = o.optInt("downloadQuality", 0).coerceAtLeast(0),
    backgroundDownloads = o.optBoolean("backgroundDownloads", true),
    unmeteredDownloads = o.optBoolean("unmeteredDownloads"),
    downloadDanmaku = o.optBoolean("downloadDanmaku"),
    downloadSubtitles = o.optBoolean("downloadSubtitles", true),
    seekStepSeconds = o.optInt("seekStepSeconds", 0).coerceIn(0, 60),
    playerScale = PlayerScale.entries.firstOrNull { it.name == o.optString("playerScale") } ?: PlayerScale.Fit,
    danmakuDelayMs = o.optInt("danmakuDelayMs", 0).coerceIn(-30_000, 30_000),
    wheelSpeedPercent = o.optInt("wheelSpeedPercent", 250).coerceIn(100, 500),
    lastSearchKind = runCatching { ContentKind.valueOf(o.optString("lastSearchKind", "Video")) }
        .getOrDefault(ContentKind.Video),
    filterTitleKeyword = o.optString("filterTitleKeyword"),
    filterUpKeyword = o.optString("filterUpKeyword"),
    includeTitleKeyword = o.optString("includeTitleKeyword"),
    includeUpKeyword = o.optString("includeUpKeyword"),
    blockedUps = run {
        val arr = o.optJSONArray("blockedUps") ?: return@run emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val mid = item.optLong("mid").coerceAtLeast(0)
                val name = item.optString("name").trim().take(80)
                if (mid > 0 || name.isNotBlank()) add(BlockedUp(mid, name))
                if (size >= 200) break
            }
        }.distinctBy { if (it.mid > 0) "m${it.mid}" else "n${it.name}" }
    },
    blockedTitles = run {
        val arr = o.optJSONArray("blockedTitles") ?: return@run emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val title = arr.optString(i).trim()
                if (title.isNotBlank()) add(title.take(200))
                if (size >= 200) break
            }
        }.distinct()
    },
)

internal fun encodeAppSettings(next: AppSettings): JSONObject = JSONObject()
    .put("desktopShortcuts", JSONObject().apply {
        normalizeDesktopShortcuts(next.desktopShortcuts).forEach { (action, binding) -> put(action.name, binding) }
    })
    .put("theme", next.theme.name)
    .put("recommendSource", next.recommendSource.name)
    .put("danmakuEnabled", next.danmakuEnabled)
    .put("danmakuAreaPercent", next.danmakuAreaPercent)
    .put("danmakuSmartFilter", next.danmakuSmartFilter)
    .put("danmakuColorful", next.danmakuColorful)
    .put("danmakuPillBackground", next.danmakuPillBackground)
    .put("danmakuBlockKeywords", next.danmakuBlockKeywords)
    .put("danmakuFilterScroll", next.danmakuFilterScroll)
    .put("danmakuFilterFixed", next.danmakuFilterFixed)
    .put("danmakuFilterColorful", next.danmakuFilterColorful)
    .put("danmakuFilterAdvanced", next.danmakuFilterAdvanced)
    .put("danmakuOpacityPercent", next.danmakuOpacityPercent.coerceIn(30, 100))
    .put("danmakuMaxOnScreen", next.danmakuMaxOnScreen.coerceIn(10, 80))
    .put("defaultQn", next.defaultQn)
    .put("noLogin1080", next.noLogin1080)
    .put("showRelated", next.showRelated)
    .put("subtitleEnabled", next.subtitleEnabled)
    .put("subtitleLan", next.subtitleLan)
    .put("subtitleDelaySec", next.subtitleDelaySec)
    .put("subtitleFontSp", next.subtitleFontSp)
    .put("subtitleBottomPercent", next.subtitleBottomPercent)
    .put("customUserAgent", next.customUserAgent)
    .put("httpProxy", next.httpProxy)
    .put("playbackSpeed", next.playbackSpeed.coerceIn(0.25f, 4f).toDouble())
    .put("holdPlaybackRate", next.holdPlaybackSpeed.factor.toDouble())
    .put("autoPlayNext", next.autoPlayNext)
    .put("autoPlayRelated", next.autoPlayRelated)
    .put("desktopHardwareDecoding", next.desktopHardwareDecoding)
    .put("desktopHighQualityAudio", next.desktopHighQualityAudio)
    .put("sponsorBlock", next.sponsorBlock)
    .put("sponsorCategories", SponsorCategories.sanitize(next.sponsorCategories))
    .put("cdnMode", next.cdnMode.name)
    .put("cdnModeMigrated", true)
    .put("cdnManualId", next.cdnManualId)
    .put("blockPcdn", next.blockPcdn)
    .put("bufferAuto", next.bufferAuto)
    .put("networkCachingMs", next.networkCachingMs.coerceIn(NETWORK_CACHING_MIN_MS, NETWORK_CACHING_MAX_MS))
    .put("themePalette", next.appearance.palette.name)
    .put("pureBlackDark", next.appearance.pureBlack)
    .put("nothingPalette", next.appearance.nothingPalette)
    .put("serifTitles", next.appearance.serifTitles)
    .put("navigationStyle", next.appearance.navigation.name)
    .put("layoutMode", next.appearance.layout.name)
    .put("smallestWidthDp", next.appearance.smallestWidth)
    .put("headerStyle", next.appearance.headerStyle.name)
    .put("predictiveBack", next.appearance.predictiveBack)
    .put("replayAppearanceGuide", next.appearance.replayGuide)
    .put("accentHex", next.accentHex)
    .put("customAccentHex", next.customAccentHex)
    .put("backgroundTint", next.backgroundTint.name)
    .put("accentPaletteVersion", 1)
    .put("fontPath", next.fontPath)
    .put("accentFollowSystem", next.accentFollowSystem)
    .put("autoCheckUpdate", next.autoCheckUpdate)
    .put("skippedVersion", next.skippedVersion)
    .put("acceptedDisclaimerVersion", next.acceptedDisclaimerVersion)
    .put("closeToTray", next.closeToTray)
    .put("liveStartNotify", next.liveStartNotify)
    .put("previewMuted", next.previewMuted)
    .put("playerVolume", next.playerVolume.coerceIn(0f, 1f).toDouble())
    .put("lastAudiblePlayerVolume", next.lastAudiblePlayerVolume.toDouble())
    .put("downloadDir", next.downloadDir)
    .put("downloadQuality", next.downloadQuality)
    .put("backgroundDownloads", next.backgroundDownloads)
    .put("unmeteredDownloads", next.unmeteredDownloads)
    .put("downloadDanmaku", next.downloadDanmaku)
    .put("downloadSubtitles", next.downloadSubtitles)
    .put("startupPage", next.startupPage.name)
    .put("favoriteGrid", next.favoriteGrid)
    .put("compactHomeGrid", next.compactHomeGrid)
    .put("seekStepSeconds", next.seekStepSeconds)
    .put("playerScale", next.playerScale.name)
    .put("danmakuDelayMs", next.danmakuDelayMs)
    .put("wheelSpeedPercent", next.wheelSpeedPercent.coerceIn(100, 500))
    .put("lastSearchKind", next.lastSearchKind.name)
    .put("filterTitleKeyword", next.filterTitleKeyword)
    .put("filterUpKeyword", next.filterUpKeyword)
    .put("includeTitleKeyword", next.includeTitleKeyword)
    .put("includeUpKeyword", next.includeUpKeyword)
    .put("blockedUps", JSONArray().apply {
        next.blockedUps.forEach { rule ->
            put(
                JSONObject()
                    .put("mid", rule.mid)
                    .put("name", rule.name),
            )
        }
    })
    .put("blockedTitles", JSONArray().apply {
        next.blockedTitles.forEach { put(it) }
    })
