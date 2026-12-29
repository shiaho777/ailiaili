package app.ailiaili.core.network

import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.CdnMode
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.CommentEmote
import app.ailiaili.core.model.CommentPage
import app.ailiaili.core.model.CommentPicture
import app.ailiaili.core.model.DynamicPost
import app.ailiaili.core.model.Episode
import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.QualityChange
import app.ailiaili.core.model.StreamSelection
import app.ailiaili.core.model.Quality
import app.ailiaili.core.model.VideoDetail
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.VideoPage
import app.ailiaili.core.model.formatSeconds
import app.ailiaili.core.model.UrlParser
import app.ailiaili.core.model.normalizeUrl
import app.ailiaili.core.model.formatMonthDayHour
import app.ailiaili.core.model.parseMentions
import app.ailiaili.core.model.qnLabel

internal fun parseVideo(e: JSONObject): VideoItem? {
    val bvid = e.str("bvid")
    if (bvid.isBlank()) return null
    val owner = e.obj("owner") ?: e.obj("author")
    val authorName = owner?.str("name").orEmpty().ifBlank {
        if (e.obj("author") == null) e.str("author") else ""
    }
    val stat = e.obj("stat")
    val duration = e.int("duration")
    return VideoItem(
        bvid = bvid,
        aid = e.lng("aid").takeIf { it > 0 } ?: e.lng("id"),
        cid = e.cidOrHistory(),
        title = e.str("title").stripHtml(),
        cover = normalizeUrl(e.str("pic").ifBlank { e.str("cover") }),
        author = authorName,
        ownerMid = owner?.lng("mid") ?: e.lng("mid"),
        ownerFace = normalizeUrl(owner?.str("face").orEmpty()),
        durationText = if (duration > 0) formatSeconds(duration) else e.str("duration").ifBlank { e.str("length") },
        durationSec = duration,
        viewCount = stat?.lng("view") ?: e.lng("play"),
        danmakuCount = stat?.lng("danmaku") ?: 0,
        likeCount = stat?.lng("like") ?: 0,
        replyCount = stat?.optLong("reply", -1)?.takeIf { it >= 0 },
        coinCount = stat?.lng("coin") ?: 0,
        favoriteCount = stat?.lng("favorite") ?: 0,
        pubdate = e.lng("pubdate"),
        reason = e.reasonText(),
    )
}

internal fun parseWatchLater(row: JSONObject): VideoItem? {
    val video = parseVideo(row) ?: return null
    val pages = row.arr("pages")?.objects().orEmpty()
    val part = if (video.cid > 0) pages.firstOrNull { it.lng("cid") == video.cid } else pages.firstOrNull()
    val duration = part?.int("duration")?.takeIf { it > 0 } ?: video.durationSec
    return video.copy(
        cid = part?.lng("cid") ?: video.cid,
        durationSec = duration,
        durationText = if (duration > 0) formatSeconds(duration) else video.durationText,
        historyProgressSec = row.optInt("progress", -2).takeIf { it >= -1 },
        watchLaterAddedAt = row.lng("add_at"),
    )
}

internal fun parseVideoHistory(row: JSONObject): VideoItem? {
    val history = row.obj("history")
    val bvid = row.str("bvid").ifBlank { history?.str("bvid").orEmpty() }
    if (bvid.isBlank()) return null
    val owner = row.obj("owner")
    val duration = row.int("duration")
    return VideoItem(
        bvid = bvid,
        aid = row.lng("aid").takeIf { it > 0 } ?: history?.lng("oid") ?: 0,
        cid = row.cidOrHistory(),
        title = row.str("title").stripHtml(),
        cover = normalizeUrl(row.str("pic").ifBlank { row.str("cover") }),
        author = row.str("author_name").ifBlank { owner?.str("name").orEmpty() },
        ownerMid = row.lng("author_mid").takeIf { it > 0 } ?: owner?.lng("mid") ?: 0,
        durationText = formatSeconds(duration),
        durationSec = duration,
        viewCount = row.lng("view"),
        pubdate = row.lng("view_at"),
        historyProgressSec = row.str("progress").toIntOrNull()?.takeIf { it >= -1 },
    )
}

/** 推荐流条目：过滤非视频卡片，并解析「已关注」标记。保留负反馈所需的 goto/id。 */
internal fun parseRecommend(e: JSONObject): VideoItem? {
    if (e.str("goto").isNotEmpty() && e.str("goto") != "av") return null
    val item = parseVideo(e) ?: return null
    val followed = e.int("is_followed") == 1 ||
        e.obj("rcmd_reason")?.int("reason_type") == 1
    return item.copy(
        authorFollowed = followed,
        feedbackGoto = "av",
        feedbackId = e.str("id").ifBlank { item.bvid },
    )
}

/** App 端推荐流：goto=av 的卡片，字段在 args / player_args 里。 */
internal fun parseAppRecommend(e: JSONObject): VideoItem? {
    if (e.str("goto") != "av" && e.str("card_goto") != "av") return null
    val args = e.obj("args")
    val player = e.obj("player_args")
    val aid = args?.lng("aid") ?: e.str("param").toLongOrNull() ?: 0L
    if (aid <= 0) return null
    val bvid = UrlParser.avToBv(aid)
    if (bvid.isBlank()) return null
    return VideoItem(
        bvid = bvid,
        aid = aid,
        cid = player?.lng("cid") ?: 0,
        title = e.str("title").stripHtml(),
        cover = normalizeUrl(e.str("cover")),
        author = args?.str("up_name").orEmpty(),
        ownerMid = args?.lng("up_id") ?: 0,
        durationText = e.str("cover_right_text"),
        durationSec = player?.int("duration") ?: 0,
        viewCount = parseCountText(e.str("cover_left_text_1")),
        danmakuCount = parseCountText(e.str("cover_left_text_2")),
        replyCount = e.obj("stat")?.optLong("reply", -1)?.takeIf { it >= 0 },
        feedbackGoto = "av",
        feedbackId = e.str("param").ifBlank { aid.toString() },
    )
}

/** "26.8万" / "1.2亿" / "217" → 数字。解析不了就当 0。 */
internal fun parseCountText(raw: String): Long {
    val text = raw.trim()
    if (text.isEmpty()) return 0
    val unit = when {
        text.endsWith("万") -> 10_000L
        text.endsWith("亿") -> 100_000_000L
        else -> 1L
    }
    val number = text.removeSuffix("万").removeSuffix("亿").toDoubleOrNull() ?: return 0
    return (number * unit).toLong()
}

internal fun parseSearch(e: JSONObject): VideoItem? {
    val bvid = e.str("bvid")
    if (bvid.isBlank()) return null
    return VideoItem(
        bvid = bvid,
        aid = e.lng("aid"),
        cid = e.cidOrHistory(),
        title = e.str("title").stripHtml(),
        cover = normalizeUrl(e.str("pic")),
        author = e.str("author"),
        ownerMid = e.lng("mid"),
        durationText = e.str("duration"),
        durationSec = e.int("duration"),
        viewCount = e.lng("play"),
        danmakuCount = e.lng("video_review"),
        pubdate = e.lng("pubdate"),
    )
}

internal fun parseLive(e: JSONObject): VideoItem? = parseLiveRoom(e)

internal fun parseLiveRoom(e: JSONObject): VideoItem? {
    val room = e.lng("roomid").takeIf { it > 0 } ?: e.lng("room_id")
    if (room <= 0) return null
    val cover = listOf("cover", "user_cover", "system_cover", "keyframe")
        .firstNotNullOfOrNull { e.str(it).takeIf(String::isNotBlank) }
        .orEmpty()
    return VideoItem(
        title = e.str("title").stripHtml(),
        cover = normalizeUrl(cover),
        author = e.str("uname").ifBlank { e.str("uname") },
        ownerMid = e.lng("uid"),
        viewCount = e.lng("online"),
        roomId = room,
    )
}

internal fun parseDetail(bvid: String, d: JSONObject): VideoDetail {
    val owner = d.obj("owner")
    val stat = d.obj("stat")
    val pages = d.arr("pages")?.objects().orEmpty().map {
        VideoPage(it.lng("cid"), it.int("page"), it.str("part"), it.int("duration"))
    }
    val season = d.obj("ugc_season")
    val episodes = buildList {
        var index = 0
        val sections = season?.arr("sections")?.objects().orEmpty()
        for (section in sections) {
            val sectionTitle = section.str("title")
            for (ep in section.arr("episodes")?.objects().orEmpty()) {
                val bv = ep.str("bvid")
                if (bv.isBlank()) continue
                val cover = ep.str("arc_cover")
                    .ifBlank { ep.str("cover") }
                    .ifBlank { ep.obj("arc")?.str("pic").orEmpty() }
                index++
                add(
                    Episode(
                        bvid = bv,
                        cid = ep.lng("cid"),
                        title = ep.str("title"),
                        cover = normalizeUrl(cover),
                        section = sectionTitle,
                        index = index,
                    ),
                )
            }
        }
    }
    return VideoDetail(
        bvid = bvid,
        aid = d.lng("aid"),
        cid = d.lng("cid"),
        title = d.str("title"),
        pic = normalizeUrl(d.str("pic")),
        owner = owner?.str("name").orEmpty(),
        ownerMid = owner?.lng("mid") ?: 0,
        ownerFace = normalizeUrl(owner?.str("face").orEmpty()),
        desc = d.str("desc"),
        viewCount = stat?.lng("view") ?: 0,
        likeCount = stat?.lng("like") ?: 0,
        danmakuCount = stat?.lng("danmaku") ?: 0,
        coinCount = stat?.lng("coin") ?: 0,
        favoriteCount = stat?.lng("favorite") ?: 0,
        shareCount = stat?.lng("share") ?: 0,
        durationSec = d.int("duration"),
        pages = pages,
        episodes = episodes,
        seasonTitle = season?.str("title").orEmpty(),
        pubdate = d.lng("pubdate"),
        coined = d.int("coin") == 1,
        replyCount = stat?.lng("reply") ?: 0,
        hasFullStats = stat != null && listOf("view", "like", "coin", "favorite", "share", "reply", "danmaku")
            .all { stat.optLong(it, -1) >= 0 },
    )
}

internal const val COMMENT_PAGE_SIZE = 20

internal fun parseCommentPage(data: JSONObject, requestedCursor: Int): CommentPage {
    val cursor = data.obj("cursor")
    val upperMid = data.obj("upper")?.lng("mid") ?: 0
    val roots = data.arr("replies")?.objects().orEmpty()
    val top = if (requestedCursor == 0) data.obj("top") else null
    val pinned = top?.obj("upper") ?: top?.obj("admin")
    val items = buildList {
        if (pinned != null) add(parseComment(pinned, upperMid).copy(pinned = true))
        roots.mapTo(this) { parseComment(it, upperMid) }
    }
    val next = cursor?.takeUnless { it.optBoolean("is_end") }?.int("next")
        ?.takeIf { it > 0 && it != requestedCursor && roots.isNotEmpty() }
    return CommentPage(items.distinctBy { it.rpid }, cursor?.int("all_count") ?: 0, next)
}

internal fun parseCommentReplyPage(data: JSONObject, requestedPage: Int): CommentPage {
    val metadata = data.obj("page")
    val page = metadata?.optInt("num", requestedPage) ?: requestedPage
    val size = metadata?.int("size")?.takeIf { it > 0 } ?: COMMENT_PAGE_SIZE
    val total = metadata?.optInt("count", -1) ?: -1
    val upperMid = data.obj("upper")?.lng("mid") ?: 0
    val replies = data.arr("replies")?.objects().orEmpty()
    val hasRemaining = if (total >= 0) page.toLong() * size < total else replies.size >= size
    val next = (page + 1).takeIf { page == requestedPage && replies.isNotEmpty() && hasRemaining }
    val items = replies.map { parseComment(it, upperMid, withReplies = false) }.distinctBy { it.rpid }
    return CommentPage(items, total.coerceAtLeast(0), next)
}

internal fun parseComment(e: JSONObject, upperMid: Long = 0, withReplies: Boolean = true): Comment {
    val member = e.obj("member")
    val content = e.obj("content")
    val control = e.obj("reply_control")
    val mid = member?.lng("mid") ?: 0
    val message = content?.str("message").orEmpty()
    val replies = if (withReplies) {
        e.arr("replies")?.objects().orEmpty().map { parseComment(it, upperMid, withReplies = false) }
    } else {
        emptyList()
    }
    val location = control?.str("location").orEmpty()
        .removePrefix("IP属地：")
        .removePrefix("IP属地:")
        .trim()
    val action = e.int("action")
    val emotes = buildMap {
        val emoteObj = content?.obj("emote") ?: return@buildMap
        val keys = emoteObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            // 只收正文里真的用到的表情，避免白存一堆用不上的地址。
            if (key.isBlank() || !message.contains(key)) continue
            val v = emoteObj.obj(key) ?: continue
            val url = normalizeUrl(v.str("url").ifBlank { v.str("webp_url") })
            if (url.isBlank()) continue
            val size = v.obj("meta")?.int("size")?.takeIf { it > 1 } ?: 1
            put(key, CommentEmote(url, size))
        }
    }
    val pictures = content?.arr("pictures")?.objects().orEmpty().mapNotNull { p ->
        val url = normalizeUrl(p.str("img_src"))
        if (url.isBlank()) null else CommentPicture(url, p.int("img_width"), p.int("img_height"))
    }
    return Comment(
        rpid = e.lng("rpid"),
        name = member?.str("uname").orEmpty(),
        face = normalizeUrl(member?.str("avatar").orEmpty()),
        message = message,
        like = e.int("like"),
        timeText = control?.str("time_desc").orEmpty().ifBlank { commentTime(e.lng("ctime")) },
        replyCount = e.int("rcount"),
        mid = mid,
        location = location,
        level = member?.obj("level_info")?.int("current_level") ?: 0,
        up = upperMid > 0 && mid == upperMid,
        liked = action == 1,
        disliked = action == 2,
        replies = replies,
        mentions = parseMentions(message),
        emotes = emotes,
        pictures = pictures,
    )
}

/**
 * 解析 durl（音视频合流单流）响应。
 * 多段切片不能只播第一段，否则播到一半就没了，所以直接判为不可用。
 */
internal fun decodeDurl(data: JSONObject, settings: AppSettings = AppSettings(), qn: Int = 0): PlayInfo? {
    val segment = data.arr("durl")?.objects().orEmpty().singleOrNull() ?: return null
    val urls = buildList {
        add(segment.str("url"))
        segment.arr("backup_url")?.let { backups ->
            repeat(backups.length()) { add(backups.optString(it)) }
        }
    }.let { app.ailiaili.core.model.filterAllowedMediaUrls(it) }
    if (urls.isEmpty()) return null
    val ordered = CdnPicker.poolOf(urls, settings)
    val selected = CdnPicker.pickSingle(ordered, settings)
    val backups = ordered.filterNot { it == selected }
    val actual = data.int("quality")
    val qualities = data.arr("accept_quality")?.let { arr ->
        buildList {
            for (i in 0 until arr.length()) add(arr.optInt(i))
        }
    }.orEmpty().filter { it > 0 }.distinct().sortedDescending()
        .map { Quality(it, qnLabel(it)) }
    return PlayInfo(
        videoUrl = selected,
        audioUrl = null,
        backupUrls = backups,
        videoStandby = CdnPicker.startupAlternative(selected, backups, settings),
        retrySlowConnection = usesLibVlc && settings.cdnMode == CdnMode.Auto,
        durationMs = data.lng("timelength"),
        qualities = qualities,
        actualQn = actual,
        selection = if (qn > 0) StreamSelection(qn, if (actual == qn) null else QualityChange.Unknown) else null,
    )
}

/**
 * 解析 `/xlive/web-ucenter/v1/xfetter/GetWebList` 的 data。
 * 保留全部状态（0 未开播 / 1 直播中 / 2 轮播）：看板分组展示，
 * 开播提醒服务按 liveStatus 0→1 跳变触发通知。
 *
 * `hit_ab=true` 时接口把 online/live_time 置 0，头像用 face 比房间封面更像「人」。
 * rooms 与 list 内容相同，rooms 缺失时退回 list。
 */
internal fun parseFollowingLive(data: JSONObject): List<VideoItem> {
    val rooms = data.arr("rooms") ?: data.arr("list") ?: return emptyList()
    val seenRooms = mutableSetOf<Long>()
    val items = rooms.objects().mapNotNull { e ->
        val status = e.int("live_status")
        var roomId = e.lng("room_id")
        if (roomId <= 0) roomId = e.lng("roomid")
        if (roomId <= 0) roomId = e.lng("short_id")
        if (roomId <= 0 || !seenRooms.add(roomId)) return@mapNotNull null
        val cover = e.str("keyframe")
            .ifBlank { e.str("room_cover") }
            .ifBlank { e.str("cover_from_user") }
            .ifBlank { e.str("face") }
        VideoItem(
            roomId = roomId,
            title = e.str("title").stripHtml(),
            author = e.str("uname").ifBlank { e.str("nickname") },
            ownerMid = e.lng("uid"),
            cover = normalizeUrl(cover),
            durationText = if (status == 1) "直播中" else "未开播",
            viewCount = e.lng("online"),
            liveStatus = status,
        )
    }
    // 直播中的排前面（有人气按人气倒序），未开播/轮播保持接口原顺序垫后。
    val living = items.filter { it.liveStatus == 1 }
    val rest = items.filter { it.liveStatus != 1 }
    val sortedLiving = if (living.any { it.viewCount > 0 }) living.sortedByDescending { it.viewCount } else living
    return sortedLiving + rest
}

internal fun parseDynamic(e: JSONObject): VideoItem? {
    val typeNum = e.int("type")
    if (typeNum == 1) {
        val orig = e.obj("orig") ?: return null
        return parseDynamic(orig)
    }
    val flatVideo = typeNum == 8 || (typeNum == 0 && e.str("title").isNotBlank() && e.str("cover").isNotBlank())
    if (flatVideo) {
        var bvid = bvidFromJump(e.str("jump_url"))
        if (bvid.isBlank()) bvid = e.str("bvid")
        if (bvid.isBlank()) return null
        val author = e.obj("author")
        return VideoItem(
            bvid = bvid,
            aid = e.str("rid").toLongOrNull() ?: 0,
            cid = e.cidOrHistory(),
            title = e.str("title").stripHtml(),
            cover = normalizeUrl(e.str("cover")),
            author = author?.str("name").orEmpty(),
            ownerMid = author?.lng("mid") ?: e.lng("uid"),
            durationText = e.str("duration_text"),
            durationSec = e.int("duration"),
            pubdate = e.lng("pubdate").takeIf { it > 0 } ?: e.lng("ctime"),
        )
    }
    val major = e.obj("modules")?.obj("module_dynamic")?.obj("major") ?: return null
    val archive = when (major.str("type")) {
        "MAJOR_TYPE_ARCHIVE" -> major.obj("archive")
        "MAJOR_TYPE_FORWARD" -> major.obj("orig")?.let { parseDynamic(it); null }
        else -> null
    } ?: return null
    val bvid = archive.str("bvid")
    if (bvid.isBlank()) return null
    val author = e.obj("modules")?.obj("module_author")
    val stat = archive.obj("stat")
    return VideoItem(
        bvid = bvid,
        aid = archive.lng("aid"),
        cid = archive.cidOrHistory(),
        title = archive.str("title").stripHtml(),
        cover = normalizeUrl(archive.str("cover")),
        author = author?.str("name").orEmpty(),
        ownerMid = author?.lng("mid") ?: 0,
        durationText = archive.str("duration_text"),
        durationSec = archive.int("duration"),
        pubdate = author?.lng("pub_ts")?.takeIf { it > 0 } ?: archive.lng("pubdate"),
        viewCount = stat?.lng("view") ?: 0,
        danmakuCount = stat?.lng("danmaku") ?: 0,
    )
}

private val OPUS_ID = Regex("""opus/(\d+)""")

/**
 * 综合动态条目：视频投稿 + 图文（OPUS / 专栏 / 旧绘画 / 纯文字）。
 * 转发动态取原稿内容，作者仍是转发者。认不出的类型返回 null。
 */
internal fun parseDynamicEntry(e: JSONObject): app.ailiaili.core.model.DynamicEntry? {
    val id = e.str("id_str").ifBlank { e.lng("id").takeIf { it > 0 }?.toString() } ?: return null
    val type = e.str("type")
    if (type == "DYNAMIC_TYPE_NONE") return null
    val modules = e.obj("modules") ?: return null
    val author = modules.obj("module_author") ?: return null
    val mid = author.lng("mid")
    val name = author.str("name")
    val face = normalizeUrl(author.str("face"))
    val pubTs = author.lng("pub_ts")
    val dyn = modules.obj("module_dynamic")
    val descText = dyn?.obj("desc")?.str("text").orEmpty()
    val stat = modules.obj("module_stat")
    val likeCount = stat?.obj("like")?.lng("count") ?: 0
    val liked = stat?.obj("like")?.int("status") == 1
    val commentStat = stat?.obj("comment")
    val commentCount = commentStat?.lng("count") ?: 0
    val forwardCount = stat?.obj("forward")?.lng("count") ?: 0
    val basic = e.obj("basic")
    val threadId = basic?.lng("comment_id_str")?.takeIf { it > 0 }
        ?: basic?.lng("comment_id")?.takeIf { it > 0 }
    val threadType = basic?.int("comment_type")?.takeIf { it > 0 }

    fun post(
        fallbackOid: Long,
        fallbackType: Int,
        title: String = "",
        text: String = "",
        pics: List<String> = emptyList(),
    ) = DynamicPost(
        id = id,
        oid = threadId ?: fallbackOid,
        commentType = threadType ?: fallbackType,
        title = title, text = text, pics = pics,
        likeCount = likeCount, commentCount = commentCount, forwardCount = forwardCount, liked = liked,
        commentsClosed = commentStat?.optBoolean("forbidden") == true || commentStat?.int("forbidden") == 1,
    )

    // 转发：内容取原稿，外层作者/附言保留。
    if (type == "DYNAMIC_TYPE_FORWARD") {
        val orig = e.obj("orig") ?: return null
        val inner = parseDynamicEntry(orig) ?: return null
        return inner.copy(
            id = id,
            authorName = name,
            authorMid = mid,
            authorFace = face,
            pubTs = pubTs,
            desc = descText.ifBlank { inner.desc },
            forwarded = true,
            original = inner,
            post = post(
                id.toLongOrNull() ?: 0L, 17,
                title = inner.post?.title.orEmpty(),
                text = inner.post?.text.orEmpty(),
                pics = inner.post?.pics.orEmpty(),
            ),
        )
    }

    val major = dyn?.obj("major")
    val majorType = major?.str("type").orEmpty()

    if (type == "DYNAMIC_TYPE_AV" || majorType == "MAJOR_TYPE_ARCHIVE") {
        val archive = major?.obj("archive") ?: return null
        val bvid = archive.str("bvid")
        if (bvid.isBlank()) return null
        val astat = archive.obj("stat")
        val video = VideoItem(
            bvid = bvid,
            aid = archive.lng("aid"),
            cid = archive.cidOrHistory(),
            title = archive.str("title").stripHtml(),
            cover = normalizeUrl(archive.str("cover")),
            author = name,
            ownerMid = mid,
            ownerFace = face,
            durationText = archive.str("duration_text"),
            durationSec = archive.int("duration"),
            pubdate = pubTs.takeIf { it > 0 } ?: archive.lng("pubdate"),
            viewCount = astat?.lng("play")?.takeIf { it > 0 } ?: astat?.lng("view") ?: 0,
            danmakuCount = astat?.lng("danmaku") ?: 0,
        )
        return app.ailiaili.core.model.DynamicEntry(
            id = id, authorName = name, authorMid = mid, authorFace = face,
            pubTs = pubTs, desc = descText, video = video, post = post(video.aid, 1),
        )
    }

    val parsed = when {
        majorType == "MAJOR_TYPE_OPUS" -> {
            val opus = major?.obj("opus") ?: return null
            val pics = opus.arr("pics")?.objects().orEmpty().mapNotNull { p ->
                p.str("url").ifBlank { p.str("live_url") }.takeIf { it.isNotBlank() }?.let { normalizeUrl(it) }
            }
            val text = opus.obj("summary")?.str("text").orEmpty().ifBlank { descText }
            val jump = opus.str("jump_url")
            val oid = OPUS_ID.find(jump)?.groupValues?.get(1)?.toLongOrNull()
                ?: id.toLongOrNull() ?: 0L
            post(oid, if (type == "DYNAMIC_TYPE_WORD") 17 else 11, opus.str("title"), text, pics)
        }
        majorType == "MAJOR_TYPE_ARTICLE" -> {
            val article = major?.obj("article") ?: return null
            val covers = article.arr("covers")?.let { arr ->
                buildList { for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { add(normalizeUrl(it)) } }
            }.orEmpty().ifEmpty { listOfNotNull(article.str("cover").takeIf { it.isNotBlank() }?.let { normalizeUrl(it) }) }
            post(
                article.lng("id"), 12, article.str("title"),
                article.str("desc").ifBlank { article.str("summary") }.ifBlank { descText }, covers,
            )
        }
        type == "DYNAMIC_TYPE_DRAW" -> {
            val pics = mutableListOf<String>()
            var oid = e.obj("item")?.lng("id") ?: 0L
            e.obj("item")?.arr("pictures")?.objects()?.forEach { p ->
                p.str("img_src").takeIf { it.isNotBlank() }?.let { pics += normalizeUrl(it) }
            }
            if (pics.isEmpty()) {
                major?.obj("draw")?.arr("items")?.objects()?.forEach { p ->
                    p.str("src").takeIf { it.isNotBlank() }?.let { pics += normalizeUrl(it) }
                }
                if (oid <= 0) oid = major?.obj("draw")?.lng("id") ?: 0L
            }
            val text = e.obj("item")?.str("description").orEmpty().ifBlank { descText }
            if (pics.isEmpty() && text.isBlank()) return null
            post(
                if (oid > 0) oid else id.toLongOrNull() ?: 0L,
                if (majorType == "MAJOR_TYPE_DRAW") 11 else 2,
                text = text, pics = pics,
            )
        }
        type == "DYNAMIC_TYPE_WORD" -> {
            if (descText.isBlank()) return null
            post(id.toLongOrNull() ?: 0L, 17, text = descText)
        }
        else -> null
    }
    parsed ?: return null

    return app.ailiaili.core.model.DynamicEntry(
        id = id, authorName = name, authorMid = mid, authorFace = face,
        pubTs = pubTs, desc = if (parsed.text == descText) "" else descText, post = parsed,
    )
}

internal fun JSONObject.reasonText(): String {
    val raw = opt("rcmd_reason") ?: return ""
    return when (raw) {
        is JSONObject -> raw.str("content")
        is String -> raw
        else -> ""
    }
}

internal fun JSONObject.cidOrHistory(): Long {
    val direct = lng("cid")
    if (direct > 0) return direct
    return obj("history")?.lng("cid") ?: 0L
}

private fun bvidFromJump(url: String): String {
    val i = url.indexOf("/video/")
    if (i < 0) return ""
    val rest = url.substring(i + "/video/".length)
    return rest.substringBefore('?').substringBefore('/')
}

private fun commentTime(epoch: Long): String = formatMonthDayHour(epoch)
