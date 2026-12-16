package app.ailiaili

import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.QueueItem
import app.ailiaili.feature.player.PlayedVideo

sealed interface Dest {
    data object Home : Dest
    data object Dynamic : Dest
    data object Mine : Dest
    data object Settings : Dest
    data class Search(val keyword: String) : Dest
    data class Bangumi(val seasonId: Long, val title: String) : Dest
    data object Regions : Dest
    data class RegionRank(val tid: Int, val name: String) : Dest
    data class Space(val mid: Long) : Dest
    data object History : Dest
    data object Favorites : Dest
    data object FollowedSeasons : Dest
    data class Relations(val mid: Long, val followers: Boolean) : Dest
    data class FavList(val id: Long, val title: String) : Dest
    data object WatchLater : Dest
    data object Messages : Dest
    data class Chat(val talkerId: Long, val name: String) : Dest
    data object Cache : Dest
    data object Downloads : Dest
    data object Login : Dest
    data class Play(
        val bvid: String,
        val cid: Long = 0,
        val aid: Long = 0,
        val title: String = "",
        val cover: String = "",
        val author: String = "",
        val ownerMid: Long = 0,
        val durationSec: Int = 0,
        val viewCount: Long = 0,
        val likeCount: Long = 0,
        val danmakuCount: Long = 0,
        val coinCount: Long = 0,
        val favoriteCount: Long = 0,
        val ownerFace: String = "",
        val pubdate: Long = 0,
        val epId: Long = 0,
        val queue: List<QueueItem> = emptyList(),
        val queueIndex: Int = 0,
        val startAtMs: Long? = null,
        val startPage: Int? = null,
        val stopAfterQueue: Boolean = false,
    ) : Dest
    data class Live(val roomId: Long, val title: String) : Dest
    data class Local(val bvid: String, val cid: Long? = null, val keys: List<String> = emptyList()) : Dest
    data class DynamicPost(val id: String) : Dest
    data class CommentDetail(val aid: Long, val rpid: Long) : Dest
}

internal fun Dest.Local.resolveLocal(entries: List<CacheEntry>): List<CacheEntry> {
    if (keys.isEmpty()) return listOfNotNull(entries.firstOrNull { it.bvid == bvid && (cid == null || it.cid == cid) })
    val available = entries.associateBy { it.key }
    return keys.distinct().mapNotNull { available[it] }
}

internal fun Dest.Play.played(played: PlayedVideo): Dest.Play {
    val video = played.video
    return Dest.Play(
        bvid = video.bvid,
        cid = video.cid,
        aid = video.aid,
        title = video.title,
        cover = video.pic,
        author = video.owner,
        ownerMid = video.ownerMid,
        durationSec = video.durationSec,
        viewCount = video.viewCount,
        likeCount = video.likeCount,
        danmakuCount = video.danmakuCount,
        coinCount = video.coinCount,
        favoriteCount = video.favoriteCount,
        ownerFace = video.ownerFace,
        pubdate = video.pubdate,
        epId = played.episodeId,
        queue = queue,
        queueIndex = played.queueIndex,
        stopAfterQueue = stopAfterQueue,
    )
}
