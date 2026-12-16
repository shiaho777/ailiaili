package app.ailiaili

import app.ailiaili.core.model.VideoItem

internal fun VideoItem.playDestination(position: Long?, episodeId: Long = 0) = Dest.Play(
    bvid = bvid, cid = cid, aid = aid, title = title, cover = cover,
    author = author, ownerMid = ownerMid, ownerFace = ownerFace,
    durationSec = durationSec, viewCount = viewCount, likeCount = likeCount,
    danmakuCount = danmakuCount, coinCount = coinCount, favoriteCount = favoriteCount,
    pubdate = pubdate, epId = episodeId, startAtMs = position,
)

internal fun Dest.Play.videoItem() = VideoItem(
    bvid = bvid, cid = cid, aid = aid, title = title, cover = cover,
    author = author, ownerMid = ownerMid, ownerFace = ownerFace,
    durationSec = durationSec, viewCount = viewCount, likeCount = likeCount,
    danmakuCount = danmakuCount, coinCount = coinCount, favoriteCount = favoriteCount,
    pubdate = pubdate,
)
