package app.ailiaili

import app.ailiaili.core.model.QueueItem

private const val STACK_PREFIX = "v2:"

internal fun trackRecentSection(recent: MutableList<String>, dest: Dest, evict: (String) -> Unit) {
    if (dest !is Dest.Space && dest !is Dest.Search && dest !is Dest.Bangumi) return
    val key = encodeDestination(dest)
    recent.remove(key)
    recent.add(key)
    while (recent.size > 8) evict(recent.removeAt(0))
}

internal fun encodeStack(stack: List<Dest>): String =
    stack.joinToString("\n", prefix = STACK_PREFIX, transform = ::encodeDestination)

internal fun encodeDestination(dest: Dest): String = when (dest) {
    Dest.Home -> "home"
    Dest.Dynamic -> "dynamic"
    Dest.Mine -> "mine"
    Dest.Settings -> "settings"
    is Dest.Search -> "search\t${dest.keyword.encoded()}"
    is Dest.Bangumi -> "bangumi\t${dest.seasonId}\t${dest.title.encoded()}"
    Dest.Regions -> "regions"
    is Dest.RegionRank -> "region\t${dest.tid}\t${dest.name.encoded()}"
    is Dest.Space -> "space\t${dest.mid}"
    Dest.History -> "history"
    Dest.Favorites -> "favorites"
    Dest.FollowedSeasons -> "followedSeasons"
    is Dest.Relations -> "relations\t${dest.mid}\t${dest.followers}"
    is Dest.FavList -> "fav\t${dest.id}\t${dest.title.encoded()}"
    Dest.WatchLater -> "later"
    Dest.Messages -> "messages"
    is Dest.Chat -> "chat\t${dest.talkerId}\t${dest.name.encoded()}"
    Dest.Cache -> "cache"
    Dest.Downloads -> "downloads"
    Dest.Login -> "login"
    is Dest.Play -> listOf(
        "play4",
        dest.bvid.encoded(),
        dest.cid.toString(),
        dest.aid.toString(),
        dest.durationSec.toString(),
        dest.ownerMid.toString(),
        dest.viewCount.toString(),
        dest.likeCount.toString(),
        dest.danmakuCount.toString(),
        dest.coinCount.toString(),
        dest.favoriteCount.toString(),
        dest.pubdate.toString(),
        dest.title.encoded(),
        dest.author.encoded(),
        dest.cover.encoded(),
        dest.ownerFace.encoded(),
        dest.epId.toString(),
        encodeQueue(dest.queue),
        dest.queueIndex.toString(),
        dest.startAtMs?.toString().orEmpty(),
        dest.startPage?.toString().orEmpty(),
        dest.stopAfterQueue.toString(),
    ).joinToString("\t")
    is Dest.Live -> "live\t${dest.roomId}\t${dest.title.encoded()}"
    is Dest.Local -> "local\t${dest.bvid.encoded()}\t${dest.cid ?: ""}\t${dest.keys.joinToString("|") { it.encoded() }}"
    is Dest.DynamicPost -> "dynpost\t${dest.id.encoded()}"
    is Dest.CommentDetail -> "cdetail\t${dest.aid}\t${dest.rpid}"
}

internal fun decodeStack(raw: String): List<Dest> {
    val escaped = raw.startsWith(STACK_PREFIX)
    val items = raw.removePrefix(STACK_PREFIX).lineSequence().map { decode(it, escaped) }.toList()
    return if (items.firstOrNull()?.isPlayerLayer() == true) listOf(Dest.Home) + items else items.ifEmpty { listOf(Dest.Home) }
}

private fun decode(line: String, escaped: Boolean): Dest {
    val parts = line.split('\t')
    fun text(index: Int, fallback: String = "") = parts.getOrElse(index) { fallback }.decoded(escaped)
    return when (parts.firstOrNull()) {
        "dynamic" -> Dest.Dynamic
        "mine" -> Dest.Mine
        "settings" -> Dest.Settings
        "search" -> Dest.Search(text(1))
        "bangumi" -> Dest.Bangumi(parts.getOrNull(1)?.toLongOrNull() ?: 0L, text(2))
        "regions" -> Dest.Regions
        "region" -> Dest.RegionRank(parts.getOrNull(1)?.toIntOrNull() ?: 0, text(2, "分区"))
        "space" -> Dest.Space(parts.getOrNull(1)?.toLongOrNull() ?: 0L)
        "history" -> Dest.History
        "favorites" -> Dest.Favorites
        "followedSeasons" -> Dest.FollowedSeasons
        "relations" -> Dest.Relations(parts.getOrNull(1)?.toLongOrNull() ?: 0L, parts.getOrNull(2) == "true")
        "fav" -> Dest.FavList(parts.getOrNull(1)?.toLongOrNull() ?: 0L, text(2, "收藏"))
        "later" -> Dest.WatchLater
        "messages" -> Dest.Messages
        "chat" -> Dest.Chat(parts.getOrNull(1)?.toLongOrNull() ?: 0L, text(2))
        "cache" -> Dest.Cache
        "downloads" -> Dest.Downloads
        "login" -> Dest.Login
        "play" -> Dest.Play(
            bvid = text(1),
            cid = parts.getOrNull(2)?.toLongOrNull() ?: 0L,
            aid = parts.getOrNull(3)?.toLongOrNull() ?: 0L,
            durationSec = parts.getOrNull(4)?.toIntOrNull() ?: 0,
            ownerMid = parts.getOrNull(5)?.toLongOrNull() ?: 0L,
            title = text(6),
            author = text(7),
            cover = text(8),
        )
        "play2", "play3", "play4" -> Dest.Play(
            bvid = text(1),
            cid = parts.getOrNull(2)?.toLongOrNull() ?: 0L,
            aid = parts.getOrNull(3)?.toLongOrNull() ?: 0L,
            durationSec = parts.getOrNull(4)?.toIntOrNull() ?: 0,
            ownerMid = parts.getOrNull(5)?.toLongOrNull() ?: 0L,
            viewCount = parts.getOrNull(6)?.toLongOrNull() ?: 0L,
            likeCount = parts.getOrNull(7)?.toLongOrNull() ?: 0L,
            danmakuCount = parts.getOrNull(8)?.toLongOrNull() ?: 0L,
            coinCount = parts.getOrNull(9)?.toLongOrNull() ?: 0L,
            favoriteCount = parts.getOrNull(10)?.toLongOrNull() ?: 0L,
            pubdate = parts.getOrNull(11)?.toLongOrNull() ?: 0L,
            title = text(12),
            author = text(13),
            cover = text(14),
            ownerFace = text(15),
            epId = parts.getOrNull(16)?.toLongOrNull() ?: 0L,
            queue = decodeQueue(parts.getOrNull(17).orEmpty(), escaped),
            queueIndex = parts.getOrNull(18)?.toIntOrNull() ?: 0,
            startAtMs = parts.getOrNull(19)?.toLongOrNull()?.takeIf { it > 0 || (it == 0L && parts[0] == "play4") },
            startPage = parts.getOrNull(20)?.toIntOrNull()?.takeIf { it > 0 },
            stopAfterQueue = parts.getOrNull(21).toBoolean(),
        )
        "live" -> Dest.Live(parts.getOrNull(1)?.toLongOrNull() ?: 0L, text(2, "直播"))
        "local" -> Dest.Local(text(1), parts.getOrNull(2)?.toLongOrNull(),
            parts.getOrNull(3).orEmpty().split('|').map { it.decoded(escaped) }.filter { it.isNotBlank() }.distinct())
        "dynpost" -> Dest.DynamicPost(text(1))
        "cdetail" -> Dest.CommentDetail(
            parts.getOrNull(1)?.toLongOrNull() ?: 0L,
            parts.getOrNull(2)?.toLongOrNull() ?: 0L,
        )
        else -> Dest.Home
    }
}

private fun String.encoded(): String = replace("%", "%25")
    .replace("\r", "%0D").replace("\n", "%0A").replace("\t", "%09")
    .replace("|", "%7C").replace("~", "%7E")

private fun String.decoded(escaped: Boolean): String = if (!escaped) this else
    replace("%7E", "~").replace("%7C", "|")
        .replace("%09", "\t").replace("%0A", "\n").replace("%0D", "\r")
        .replace("%25", "%")

private fun encodeQueue(queue: List<QueueItem>): String =
    queue.joinToString("|") { item ->
        listOf(
            item.bvid.encoded(),
            item.cid.toString(),
            item.epId.toString(),
            item.title.encoded(),
            item.plannedStartMs?.toString().orEmpty(),
        ).joinToString("~")
    }

private fun decodeQueue(raw: String, escaped: Boolean): List<QueueItem> {
    if (raw.isBlank()) return emptyList()
    return raw.split('|').mapNotNull { entry ->
        val f = entry.split('~')
        val bv = f.getOrNull(0).orEmpty().decoded(escaped)
        if (bv.isBlank()) return@mapNotNull null
        QueueItem(
            bvid = bv,
            cid = f.getOrNull(1)?.toLongOrNull() ?: 0L,
            epId = f.getOrNull(2)?.toLongOrNull() ?: 0L,
            title = f.getOrNull(3).orEmpty().decoded(escaped),
            plannedStartMs = f.getOrNull(4)?.toLongOrNull()?.takeIf { it >= 0 },
        )
    }
}
