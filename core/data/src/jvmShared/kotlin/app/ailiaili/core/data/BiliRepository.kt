package app.ailiaili.core.data

import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.BangumiDetail
import app.ailiaili.core.model.BangumiItem
import app.ailiaili.core.model.BlockedUp
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.CommentPage
import app.ailiaili.core.model.ContentKind
import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.model.DynamicPage
import app.ailiaili.core.model.FavFolder
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.HistoryCursor
import app.ailiaili.core.model.HistoryPage
import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.InteractionNotice
import app.ailiaili.core.model.MessageCounts
import app.ailiaili.core.model.MessageCursor
import app.ailiaili.core.model.MessagePage
import app.ailiaili.core.model.NoticeKind
import app.ailiaili.core.model.MsgItem
import app.ailiaili.core.model.NavStat
import app.ailiaili.core.model.MsgSession
import app.ailiaili.core.model.LivePlayInfo
import app.ailiaili.core.network.LiveDanmaku
import app.ailiaili.core.model.LiveRoomInfo
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.QrStatus
import app.ailiaili.core.model.QrTicket
import app.ailiaili.core.model.SearchPage
import app.ailiaili.core.model.SavedAccount
import app.ailiaili.core.model.Session
import app.ailiaili.core.model.SpaceCollection
import app.ailiaili.core.model.SpaceFeed
import app.ailiaili.core.model.SpaceInfo
import app.ailiaili.core.model.SponsorSegment
import app.ailiaili.core.model.UserState
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.WatchLaterMembership
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoPage
import app.ailiaili.core.model.VideoShot
import app.ailiaili.core.model.ViewChapter
import app.ailiaili.core.network.BiliClient
import app.ailiaili.core.network.CdnPicker
import app.ailiaili.core.network.CdnStatus
import app.ailiaili.core.network.RegionFeedDecode
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

data class DeletedComment(val oid: Long, val type: Int, val rpid: Long)

interface BiliRepository {
    val session: StateFlow<Session>
    val settings: StateFlow<AppSettings>
    val cdnReport: StateFlow<String>
    val deletedComments: StateFlow<Set<DeletedComment>>
    fun updateSettings(block: (AppSettings) -> AppSettings)
    fun setPlayerVolume(percent: Int)
    /** 设置备份：导出完整 JSON（不含登录凭据）；导入校验后整体替换。 */
    fun exportSettingsJson(): String
    fun importSettingsJson(text: String): Result<Unit>
    fun invalidateCdn()
    suspend fun userState(): Result<UserState>
    suspend fun navStat(): Result<NavStat>
    suspend fun relationStat(mid: Long): Result<Pair<Long, Long>>
    suspend fun popular(page: Int): Result<List<VideoItem>>
    suspend fun ranking(): Result<List<VideoItem>>
    suspend fun regionRank(rid: Int): Result<List<VideoItem>>
    suspend fun regionFeed(tid: Int, displayId: Int): Result<RegionFeedDecode>
    suspend fun recommend(brush: Int = 1): Result<List<VideoItem>>
    suspend fun feedDislike(goto: String, id: String): Result<Unit>
    suspend fun search(keyword: String, page: Int, kind: ContentKind = ContentKind.Video, order: String = ""): Result<SearchPage>
    suspend fun bangumiDetail(seasonId: Long): Result<BangumiDetail>
    val followRevision: StateFlow<Long>
    suspend fun followedBangumi(page: Int, type: Int, fresh: Boolean = false): Result<ItemPage<BangumiItem>>
    suspend fun bangumiFollowed(seasonId: Long, type: Int): Result<Boolean>
    suspend fun setBangumiFollow(seasonId: Long, followed: Boolean): Result<Unit>
    suspend fun resolveShortLink(link: UrlHit.ShortLink): Result<UrlHit>
    suspend fun hotSearch(fresh: Boolean = false): Result<List<String>>
    suspend fun video(bvid: String, refresh: Boolean = false): Result<VideoDetail>
    suspend fun description(bvid: String): Result<String>
    suspend fun related(bvid: String): Result<List<VideoItem>>
    suspend fun tags(bvid: String): Result<List<String>>
    suspend fun pages(bvid: String): Result<List<VideoPage>>
    suspend fun play(bvid: String, cid: Long, forceDash: Boolean = false): Result<PlayInfo>
    suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean = true): Result<PlayInfo>
    /** 番剧 PGC 取流；失败由播放器回退 UGC bvid 链路。 */
    suspend fun pgcPlay(epId: Long, aid: Long, cid: Long, qn: Int = 0): Result<PlayInfo>
    suspend fun danmakuSegment(cid: Long, segmentIndex: Int): Result<List<Danmaku>>
    suspend fun sendDanmaku(aid: Long, cid: Long, text: String, progressMs: Long, mode: Int = 1, color: Int = 0xFFFFFF): Result<Unit>
    suspend fun chapters(bvid: String, cid: Long): Result<List<ViewChapter>>
    suspend fun subtitles(bvid: String, cid: Long): Result<List<app.ailiaili.core.model.SubtitleTrack>>
    suspend fun subtitleCues(url: String): Result<List<app.ailiaili.core.model.SubtitleCue>>
    suspend fun videoShot(bvid: String, cid: Long): Result<VideoShot?>
    suspend fun heartbeat(bvid: String, cid: Long, progressSec: Long, account: Session): Result<Unit>
    suspend fun comments(aid: Long, cursor: Int, mode: Int = 3, type: Int = 1): Result<CommentPage>
    suspend fun replies(aid: Long, root: Long, page: Int, type: Int = 1): Result<CommentPage>
    suspend fun online(bvid: String, cid: Long): Result<String>
    suspend fun postComment(aid: Long, message: String, root: Long = 0, parent: Long = 0, type: Int = 1): Result<Unit>
    suspend fun commentLike(aid: Long, rpid: Long, like: Boolean, type: Int = 1): Result<Unit>
    suspend fun commentDislike(aid: Long, rpid: Long, dislike: Boolean, type: Int = 1): Result<Unit>
    suspend fun deleteComment(oid: Long, comment: Comment, type: Int = 1): Result<Unit>
    suspend fun dynamics(offset: String?): Result<DynamicPage>
    suspend fun dynamicFeed(offset: String?): Result<app.ailiaili.core.model.DynamicFeed>
    suspend fun creatorFeed(mid: Long, offset: String?): Result<app.ailiaili.core.model.DynamicFeed>
    suspend fun dynamicDetail(id: String): Result<app.ailiaili.core.model.DynamicEntry>
    suspend fun dynamicLike(id: String, like: Boolean): Result<Unit>
    suspend fun space(mid: Long, refresh: Boolean = false): Result<SpaceInfo>
    suspend fun spaceVideos(mid: Long, page: Int, order: String = "pubdate", keyword: String = ""): Result<ItemPage<VideoItem>>
    suspend fun videoStats(bvid: String): Result<Triple<Long, Long, Long>>
    suspend fun spaceDynamics(mid: Long, offset: String?): Result<SpaceFeed>
    suspend fun spaceCollections(mid: Long, page: Int = 1): Result<ItemPage<SpaceCollection>>
    suspend fun spaceCollectionVideos(mid: Long, id: Long, series: Boolean, page: Int): Result<List<VideoItem>>
    suspend fun spaceFolders(mid: Long, page: Int = 1): Result<ItemPage<FavFolder>>
    suspend fun followings(mid: Long, page: Int): Result<ItemPage<FollowUser>>
    suspend fun followers(mid: Long, page: Int): Result<ItemPage<FollowUser>>
    suspend fun blockedUsers(): Result<List<BlockedUp>>
    suspend fun followingLive(): Result<List<VideoItem>>
    suspend fun history(page: Int): Result<HistoryPage>
    suspend fun liveHistory(position: HistoryCursor?): Result<HistoryPage>
    suspend fun deleteHistory(id: Long, live: Boolean = false): Result<Unit>
    suspend fun clearHistory(): Result<Unit>
    suspend fun favFolders(): Result<List<FavFolder>>
    suspend fun favFolderCards(): Result<List<FavFolder>>
    suspend fun videoFavFolders(aid: Long): Result<List<FavFolder>>
    suspend fun favVideos(mediaId: Long, page: Int, keyword: String = ""): Result<ItemPage<VideoItem>>
    suspend fun createFavFolder(title: String, privateFolder: Boolean): Result<FavFolder?>
    suspend fun deleteFavFolder(mediaId: Long): Result<Unit>
    suspend fun dealFavorite(aid: Long, add: Collection<Long>, remove: Collection<Long>): Result<Unit>
    val watchLaterMembership: StateFlow<WatchLaterMembership>
    suspend fun watchLater(): Result<List<VideoItem>>
    suspend fun inWatchLater(aid: Long): Result<Boolean>
    suspend fun addWatchLater(aid: Long): Result<Unit>
    suspend fun removeWatchLater(aid: Long): Result<Unit>
    suspend fun clearWatchLater(): Result<Unit>
    suspend fun batchRemoveFav(mediaId: Long, aids: Collection<Long>): Result<Unit>
    suspend fun messages(cursor: MessageCursor? = null): Result<MessagePage<MsgSession>>
    suspend fun msgHistory(talkerId: Long, cursor: MessageCursor? = null): Result<MessagePage<MsgItem>>
    suspend fun ackMsg(talkerId: Long, ackSeqno: Long): Result<Unit>
    suspend fun sendMsg(receiverId: Long, text: String, sender: Session): Result<Unit>
    suspend fun msgEmotes(): Result<List<Pair<String, String>>>
    suspend fun commentEmotes(): Result<List<Pair<String, String>>>
    suspend fun notices(kind: NoticeKind, cursor: MessageCursor? = null): Result<MessagePage<InteractionNotice>>
    suspend fun unreadMessages(): Result<MessageCounts>
    suspend fun sendMsgImage(receiverId: Long, bytes: ByteArray, fileName: String, sender: Session): Result<Unit>
    suspend fun liveList(page: Int, parentAreaId: Int = -1): Result<List<VideoItem>>
    suspend fun liveAreas(): Result<List<app.ailiaili.core.model.LiveArea>>
    suspend fun livePlay(roomId: Long, qn: Int = 0): Result<LivePlayInfo>
    suspend fun liveRoomInfo(roomId: Long): Result<LiveRoomInfo>
    fun liveDanmaku(roomId: Long): kotlinx.coroutines.flow.Flow<LiveDanmaku>
    suspend fun sendLiveMsg(roomId: Long, text: String): Result<Unit>
    suspend fun like(bvid: String, liked: Boolean): Result<Unit>
    suspend fun contributedCoins(aid: Long): Result<Int>
    suspend fun hasLiked(aid: Long): Result<Boolean>
    suspend fun coin(aid: Long, bvid: String, count: Int = 1): Result<Unit>
    suspend fun relation(mid: Long): Result<Boolean>
    suspend fun follow(mid: Long, follow: Boolean): Result<Unit>
    suspend fun reportHistory(aid: Long, cid: Long, progressSec: Long, account: Session): Result<Unit>
    suspend fun sponsor(bvid: String): Result<List<SponsorSegment>>
    suspend fun qrGenerate(): Result<QrTicket>
    suspend fun qrPoll(key: String): Result<QrStatus>
    suspend fun logout(): Result<Unit>
    /** 已保存的账号槽位（不含当前设备指纹）。 */
    val accounts: StateFlow<List<app.ailiaili.core.model.SavedAccount>>
    /** 切换到已保存账号：替换身份 cookie，保留设备指纹；槽位不存在返回失败。 */
    suspend fun switchAccount(uid: String): Result<Unit>
    /** 删除已保存账号；删的是当前账号时同时退出登录。 */
    suspend fun removeAccount(uid: String): Result<Unit>
    /** 登录成功后归档当前会话（昵称/头像可后补）。 */
    suspend fun rememberCurrentAccount(profile: UserState? = null): Result<Unit>
}

class BiliRepositoryImpl(
    private val client: BiliClient,
    private val settingsStore: SettingsStore,
    private val sessionStore: SessionStore,
    private val accountStore: AccountStore,
) : BiliRepository {
    // 只缓存只读详情，返回上一页再进来时不用整页重新请求。失败不缓存。
    private val videoCache = TtlCache<Pair<String?, String>, VideoDetail>(ttlMs = 60_000)
    private val pagesCache = TtlCache<String, List<VideoPage>>(ttlMs = 5 * 60_000)
    private val descriptionCache = TtlCache<String, String>(ttlMs = 10 * 60_000)
    private val relatedCache = TtlCache<String, List<VideoItem>>(ttlMs = 3 * 60_000)
    private val tagsCache = TtlCache<String, List<String>>(ttlMs = 10 * 60_000)
    private val spaceCache = TtlCache<Pair<String?, Long>, SpaceInfo>(ttlMs = 60_000)

    override val session = sessionStore.session
    override val settings = settingsStore.settings
    override val cdnReport = CdnStatus.report
    private val commentDeletions = MutableStateFlow<Set<DeletedComment>>(emptySet())
    override val deletedComments = commentDeletions.asStateFlow()
    override fun updateSettings(block: (AppSettings) -> AppSettings) = settingsStore.update(block)
    override fun setPlayerVolume(percent: Int) = settingsStore.setPlayerVolume(percent)
    override fun exportSettingsJson(): String = settingsStore.exportJson()
    override fun importSettingsJson(text: String): Result<Unit> = settingsStore.importJson(text)
    override fun invalidateCdn() = CdnPicker.invalidate()
    override suspend fun userState() = client.userState()
    override suspend fun navStat() = client.navStat()
    override suspend fun relationStat(mid: Long) = client.relationStat(mid)
    override suspend fun popular(page: Int) = client.popular(page)
    override suspend fun ranking() = client.ranking()
    override suspend fun regionRank(rid: Int) = client.regionRank(rid)
    override suspend fun regionFeed(tid: Int, displayId: Int) = client.regionFeed(tid, displayId)
    override suspend fun recommend(brush: Int) =
        client.recommend(brush, settingsStore.current.recommendSource)
    override suspend fun feedDislike(goto: String, id: String) = client.feedDislike(goto, id)
    override suspend fun search(keyword: String, page: Int, kind: ContentKind, order: String) =
        client.search(keyword, page, kind, order)
    override suspend fun bangumiDetail(seasonId: Long) = client.bangumiDetail(seasonId)
    override val followRevision get() = client.followRevision
    override suspend fun followedBangumi(page: Int, type: Int, fresh: Boolean) = client.followedBangumi(page, type, fresh)
    override suspend fun bangumiFollowed(seasonId: Long, type: Int) = client.bangumiFollowed(seasonId, type)
    override suspend fun setBangumiFollow(seasonId: Long, followed: Boolean) = client.setBangumiFollow(seasonId, followed)
    override suspend fun resolveShortLink(link: UrlHit.ShortLink) = client.resolveShortLink(link)
    override suspend fun hotSearch(fresh: Boolean) = client.hotSearch(fresh)
    override suspend fun video(bvid: String, refresh: Boolean): Result<VideoDetail> {
        val key = session.value.accountKey to bvid
        if (refresh) videoCache.invalidate(key)
        return videoCache.get(key) { client.video(bvid) }
    }
    override suspend fun description(bvid: String) = descriptionCache.get(bvid) { client.description(bvid) }
    override suspend fun related(bvid: String) = relatedCache.get(bvid) { client.related(bvid) }
    override suspend fun tags(bvid: String) = tagsCache.get(bvid) { client.tags(bvid) }
    override suspend fun pages(bvid: String) = pagesCache.get(bvid) { client.pages(bvid) }
    private inline fun timedPlay(request: () -> Result<PlayInfo>): Result<PlayInfo> {
        val start = System.nanoTime()
        return request().map { it.copy(requestMs = (System.nanoTime() - start) / 1_000_000) }
    }

    override suspend fun play(bvid: String, cid: Long, forceDash: Boolean) =
        timedPlay { client.playUrl(bvid, cid, settingsStore.current, forceDash) }
    override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean) =
        timedPlay { client.playUrl(bvid, cid, settingsStore.current, forceDash, qnOverride = qn) }
    override suspend fun pgcPlay(epId: Long, aid: Long, cid: Long, qn: Int) =
        timedPlay { client.pgcPlayUrl(epId, aid, cid, settingsStore.current, qnOverride = qn.takeIf { it > 0 }) }
    override suspend fun danmakuSegment(cid: Long, segmentIndex: Int) = client.danmakuSegment(cid, segmentIndex)
    override suspend fun sendDanmaku(aid: Long, cid: Long, text: String, progressMs: Long, mode: Int, color: Int) =
        client.sendDanmaku(aid, cid, text, progressMs, mode, color)
    override suspend fun chapters(bvid: String, cid: Long) = client.chapters(bvid, cid)
    override suspend fun subtitles(bvid: String, cid: Long) = client.subtitles(bvid, cid)
    override suspend fun subtitleCues(url: String) = client.subtitleCues(url)
    override suspend fun videoShot(bvid: String, cid: Long) = client.videoShot(bvid, cid)
    override suspend fun heartbeat(bvid: String, cid: Long, progressSec: Long, account: Session) = client.heartbeat(bvid, cid, progressSec, account)
    override suspend fun comments(aid: Long, cursor: Int, mode: Int, type: Int) = client.comments(aid, cursor, mode, type)
    override suspend fun replies(aid: Long, root: Long, page: Int, type: Int) = client.replies(aid, root, page, type)
    override suspend fun online(bvid: String, cid: Long) = client.online(bvid, cid)
    override suspend fun postComment(aid: Long, message: String, root: Long, parent: Long, type: Int) =
        client.postComment(aid, message, root, parent, type)
    override suspend fun commentLike(aid: Long, rpid: Long, like: Boolean, type: Int) =
        client.commentLike(aid, rpid, like, type)
    override suspend fun commentDislike(aid: Long, rpid: Long, dislike: Boolean, type: Int) =
        client.commentDislike(aid, rpid, dislike, type)

    override suspend fun deleteComment(oid: Long, comment: Comment, type: Int) = withContext(NonCancellable) {
        client.deleteComment(oid, comment, type).onSuccess {
            commentDeletions.update { it + DeletedComment(oid, type, comment.rpid) }
        }
    }
    override suspend fun dynamics(offset: String?) = client.dynamics(offset)
    override suspend fun dynamicFeed(offset: String?) = client.dynamicFeed(offset)
    override suspend fun creatorFeed(mid: Long, offset: String?) = client.creatorFeed(mid, offset)
    override suspend fun dynamicDetail(id: String) = client.dynamicDetail(id)
    override suspend fun dynamicLike(id: String, like: Boolean) = client.dynamicLike(id, like)
    override suspend fun space(mid: Long, refresh: Boolean): Result<SpaceInfo> {
        val key = session.value.accountKey to mid
        if (refresh) spaceCache.invalidate(key)
        return spaceCache.get(key) { client.space(mid) }
    }
    override suspend fun spaceVideos(mid: Long, page: Int, order: String, keyword: String) = client.spaceVideos(mid, page, order, keyword)
    override suspend fun videoStats(bvid: String) = client.videoStats(bvid)
    override suspend fun spaceDynamics(mid: Long, offset: String?) = client.spaceDynamics(mid, offset)
    override suspend fun spaceCollections(mid: Long, page: Int) = client.spaceCollections(mid, page)
    override suspend fun spaceCollectionVideos(mid: Long, id: Long, series: Boolean, page: Int) =
        client.spaceCollectionVideos(mid, id, series, page)
    override suspend fun spaceFolders(mid: Long, page: Int) = client.spaceFolders(mid, page)
    override suspend fun followings(mid: Long, page: Int) = client.followings(mid, page)
    override suspend fun followers(mid: Long, page: Int) = client.followers(mid, page)
    override suspend fun blockedUsers() = client.blockedUsers()
    override suspend fun followingLive() = client.followingLive()
    override suspend fun history(page: Int) = client.history(page)
    override suspend fun liveHistory(position: HistoryCursor?) = client.liveHistory(position)
    override suspend fun deleteHistory(id: Long, live: Boolean) = client.deleteHistory(id, live)
    override suspend fun clearHistory() = client.clearHistory()
    override suspend fun favFolders() = client.favFolders()
    override suspend fun favFolderCards() = client.favFolderCards()
    override suspend fun videoFavFolders(aid: Long) = client.videoFavFolders(aid)
    override suspend fun favVideos(mediaId: Long, page: Int, keyword: String) = client.favVideos(mediaId, page, keyword)
    override suspend fun createFavFolder(title: String, privateFolder: Boolean) = client.createFavFolder(title, privateFolder)
    override suspend fun deleteFavFolder(mediaId: Long) = client.deleteFavFolder(mediaId)
    override suspend fun dealFavorite(aid: Long, add: Collection<Long>, remove: Collection<Long>) =
        client.dealFavorite(aid, add, remove)
    override val watchLaterMembership get() = client.watchLaterMembership
    override suspend fun watchLater() = client.watchLater()
    override suspend fun inWatchLater(aid: Long) = client.inWatchLater(aid)
    override suspend fun addWatchLater(aid: Long) = client.addWatchLater(aid)
    override suspend fun removeWatchLater(aid: Long) = client.removeWatchLater(aid)
    override suspend fun clearWatchLater() = client.clearWatchLater()
    override suspend fun batchRemoveFav(mediaId: Long, aids: Collection<Long>) = client.batchRemoveFav(mediaId, aids)
    override suspend fun messages(cursor: MessageCursor?) = client.messages(cursor)
    override suspend fun msgHistory(talkerId: Long, cursor: MessageCursor?) = client.msgHistory(talkerId, cursor)
    override suspend fun notices(kind: NoticeKind, cursor: MessageCursor?) = client.notices(kind, cursor)
    override suspend fun ackMsg(talkerId: Long, ackSeqno: Long) = client.ackMsg(talkerId, ackSeqno)
    override suspend fun sendMsg(receiverId: Long, text: String, sender: Session) = client.sendMsg(receiverId, text, sender)
    override suspend fun msgEmotes() = client.msgEmotes()
    override suspend fun commentEmotes() = client.commentEmotes()
    override suspend fun unreadMessages() = client.unreadMessages()
    override suspend fun sendMsgImage(receiverId: Long, bytes: ByteArray, fileName: String, sender: Session) =
        client.sendMsgImage(receiverId, bytes, fileName, sender)
    override suspend fun liveList(page: Int, parentAreaId: Int) = client.liveList(page, parentAreaId)
    override suspend fun liveAreas() = client.liveAreas()
    override suspend fun livePlay(roomId: Long, qn: Int) = client.livePlay(roomId, qn)
    override suspend fun liveRoomInfo(roomId: Long) = client.liveRoomInfo(roomId)
    override fun liveDanmaku(roomId: Long) = client.liveDanmaku(roomId)
    override suspend fun sendLiveMsg(roomId: Long, text: String) = client.sendLiveMsg(roomId, text)
    override suspend fun like(bvid: String, liked: Boolean): Result<Unit> {
        val key = session.value.accountKey to bvid
        return client.like(bvid, liked).also { if (it.isSuccess) videoCache.invalidate(key) }
    }
    override suspend fun contributedCoins(aid: Long) = client.contributedCoins(aid)
    override suspend fun hasLiked(aid: Long) = client.hasLiked(aid)
    override suspend fun coin(aid: Long, bvid: String, count: Int): Result<Unit> {
        val key = session.value.accountKey to bvid
        return client.coin(aid, bvid, count).also { if (it.isSuccess) videoCache.invalidate(key) }
    }
    override suspend fun relation(mid: Long) = client.relation(mid)
    override suspend fun follow(mid: Long, follow: Boolean) = client.follow(mid, follow)
    override suspend fun reportHistory(aid: Long, cid: Long, progressSec: Long, account: Session) = client.reportHistory(aid, cid, progressSec, account)
    override suspend fun sponsor(bvid: String) = client.sponsor(bvid)
    override suspend fun qrGenerate() = client.qrGenerate()
    override suspend fun qrPoll(key: String) = client.qrPoll(key)
    override val accounts = accountStore.accounts

    override suspend fun logout(): Result<Unit> {
        val expected = session.value
        return changeAccount { current ->
            check(current.accountKey == expected.accountKey && current.sessData == expected.sessData) { "登录状态已变更" }
            clearCurrent(current)
        }
    }

    private suspend fun changeAccount(action: (Session) -> Unit): Result<Unit> =
        client.withSessionLock { current ->
            runCatching { action(current) }
        }

    private fun commitAccount(next: Session, slots: List<SavedAccount>) {
        accountStore.commit(slots) { sessionStore.save(next) }
    }

    private fun clearCurrent(current: Session) {
        val signedOut = current.copy(sessData = null, biliJct = null, dedeUserId = null, dedeUserIdCkMd5 = null)
        commitAccount(signedOut, accounts.value.filterNot { it.uid == current.dedeUserId || it.sessData == current.sessData })
    }

    override suspend fun switchAccount(uid: String): Result<Unit> = changeAccount { current ->
        val target = accounts.value.firstOrNull { it.uid == uid } ?: error("这个账号已不在保存列表里")
        if (current.dedeUserId == uid && current.loggedIn) return@changeAccount
        val next = current.copy(
            sessData = target.sessData,
            biliJct = target.biliJct,
            dedeUserId = target.uid,
            dedeUserIdCkMd5 = target.dedeUserIdCkMd5,
        )
        val slots = (listOfNotNull(target, savedAccount(current)) + accounts.value)
            .distinctBy { it.uid }.take(AccountStore.MAX_ACCOUNTS)
        commitAccount(next, slots)
    }

    override suspend fun removeAccount(uid: String) = changeAccount { current ->
        if (current.dedeUserId == uid) clearCurrent(current) else accountStore.remove(uid)
    }

    override suspend fun rememberCurrentAccount(profile: UserState?) = changeAccount { current ->
        if (profile != null && profile.mid.toString() != current.dedeUserId) return@changeAccount
        savedAccount(current, profile)?.let(accountStore::upsert)
    }

    private fun savedAccount(current: Session, profile: UserState? = null): SavedAccount? {
        val uid = current.dedeUserId?.takeIf { it.isNotBlank() } ?: return null
        val old = accounts.value.firstOrNull { it.uid == uid }
        return SavedAccount(
            uid = uid,
            name = profile?.name ?: old?.name.orEmpty(),
            face = profile?.face ?: old?.face.orEmpty(),
            sessData = current.sessData?.takeIf { it.isNotBlank() } ?: return null,
            biliJct = current.biliJct?.takeIf { it.isNotBlank() } ?: return null,
            dedeUserIdCkMd5 = current.dedeUserIdCkMd5,
        )
    }
}
