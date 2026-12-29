package app.ailiaili.core.data

import app.ailiaili.core.network.BiliClient
import app.ailiaili.core.network.HttpEngine
import app.ailiaili.core.network.SharedHttp
import kotlinx.coroutines.flow.MutableStateFlow

object AppGraph {
    val unmeteredNetwork = MutableStateFlow(isDesktopHost())
    private val libraries = mutableMapOf<String?, PersonalLibrary>()

    @Synchronized
    fun library(accountKey: String?): PersonalLibrary = libraries.getOrPut(accountKey) {
        val profile = accountKey?.let { java.util.UUID.nameUUIDFromBytes(it.toByteArray()) } ?: "guest"
        PersonalLibrary(AppFile(appStorageDir(), "library-$profile.json"))
    }

    lateinit var repo: BiliRepository
        private set
    val history by lazy { HistorySync(repo) }
    lateinit var settings: SettingsStore
        private set
    val searchHistory by lazy {
        SearchHistory(AppFile(appStorageDir(), "search-history.json")).apply { load() }
    }
    lateinit var playbackMemory: PlaybackMemory
        private set
    lateinit var cache: OfflineCache
        private set
    lateinit var downloads: DownloadQueue
        private set
    val dynamicSeen by lazy {
        DynamicSeenStore(AppFile(appStorageDir(), "dynamic-seen.json")).apply { load() }
    }
    val http: HttpEngine get() = SharedHttp.default

    @Synchronized
    fun init() {
        if (::repo.isInitialized) return
        val dir = appStorageDir()
        val sessionStore = SessionStore(AppFile(dir, "session.json")).apply { load() }
        val accounts = AccountStore(AppFile(dir, "accounts.json")).apply { load() }
        settings = SettingsStore(AppFile(dir, "settings.json")).apply { load() }
        playbackMemory = PlaybackMemory(AppFile(dir, "play-memory.json"), sessionStore.current.accountKey)
        cache = OfflineCache(AppFile(dir, "vcache")).apply {
            setExtraRoot(settings.current.downloadDir)
        }
        // 自定义 UA（高级设置）：空串回退默认浏览器 UA。
        app.ailiaili.core.model.userAgentProvider = {
            settings.current.customUserAgent.ifBlank { app.ailiaili.core.model.USER_AGENT }
        }
        // HTTP 代理（高级设置）：空串直连；网络层按当前值热切换客户端。
        app.ailiaili.core.model.proxyProvider = { settings.current.httpProxy }
        val client = BiliClient(
            session = { sessionStore.current },
            updateSession = { sessionStore.save(it) },
        )
        repo = BiliRepositoryImpl(client, settings, sessionStore, accounts)
        downloads = DownloadQueue(
            AppFile(dir, "downloads.json"),
            resolve = { request ->
                val episode = if (request.epId > 0) {
                    repo.pgcPlay(request.epId, request.aid, request.cid, request.qn).getOrNull()
                } else null
                episode ?: repo.playAt(request.bvid, request.cid, request.qn).getOrThrow()
            },
            transfer = { request, info, cancellation, progress ->
                cache.download(request, info, http, cancellation, progress)
            },
            removePartial = cache::discard,
            savedEntry = cache::savedEntry,
            exportDestination = cache::exportDestination,
            saveExtras = { request, entry ->
                cachePlaybackExtras(repo, request, entry) {
                    downloads.network.value == DownloadNetwork.Available
                }
            },
        )
        LiveAlerts.start()
    }
}
