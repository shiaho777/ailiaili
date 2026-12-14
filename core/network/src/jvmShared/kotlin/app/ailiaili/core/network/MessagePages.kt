package app.ailiaili.core.network

import app.ailiaili.core.model.InteractionNotice
import app.ailiaili.core.model.MessageCounts
import app.ailiaili.core.model.MessageCursor
import app.ailiaili.core.model.MessagePage
import app.ailiaili.core.model.NoticeKind
import app.ailiaili.core.model.SharedVideo
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import java.net.URI
import app.ailiaili.core.model.normalizeUrl

internal fun messageCounts(notice: JSONObject?, chat: JSONObject?): MessageCounts {
    val mentions = notice?.int("at")?.coerceAtLeast(0) ?: 0
    return MessageCounts(
        privateMessages = chat?.let { it.int("follow_unread") + it.int("unfollow_unread") }?.coerceAtLeast(0) ?: 0,
        replies = notice?.let { maxOf(0, it.int("reply"), it.int("recv_reply") - mentions) } ?: 0,
        mentions = mentions,
        likes = notice?.let { maxOf(0, it.int("like"), it.int("recv_like")) } ?: 0,
        system = notice?.int("sys_msg")?.coerceAtLeast(0) ?: 0,
    )
}

internal fun JSONObject.olderMessages(key: Long?, cursor: MessageCursor?): MessageCursor? {
    if (key == null || key <= 0 || (cursor != null && key >= cursor.before)) return null
    return if (int("has_more") == 1 || optBoolean("has_more")) MessageCursor(key) else null
}

internal val NoticeKind.endpoint get() = when (this) {
    NoticeKind.Replies -> "reply"
    NoticeKind.Mentions -> "at"
    NoticeKind.Likes -> "like"
}

internal fun JSONObject.noticePage(kind: NoticeKind, previous: MessageCursor?): MessagePage<InteractionNotice> {
    val page = obj("total") ?: this
    val entries = page.arr("items")?.objects().orEmpty().mapNotNull { row ->
        val id = row.lng("id").takeIf { it > 0 } ?: return@mapNotNull null
        val user = row.obj("user") ?: row.arr("users")?.objects()?.firstOrNull()
        val item = row.obj("item") ?: row
        val count = row.int("counts")
        val actor = user?.str("nickname").orEmpty().ifBlank { user?.str("name").orEmpty() }.ifBlank { "哔哩哔哩用户" }
        val body = listOf("source_content", "content", "title", "description", "desc")
            .firstNotNullOfOrNull { (item.opt(it) as? String)?.takeIf(String::isNotBlank) }.orEmpty()
        val quote = listOf("target_reply_content", "root_reply_content", "title", "business")
            .firstNotNullOfOrNull { item.str(it).takeIf { value -> value.isNotBlank() && value != body } }.orEmpty()
        InteractionNotice(
            id = id, actorId = user?.lng("mid") ?: 0,
            actor = if (count > 1) "$actor 等 $count 人" else actor,
            face = normalizeUrl(user?.str("avatar").orEmpty()),
            time = row.lng("${kind.endpoint}_time").takeIf { it > 0 } ?: row.lng("time"),
            text = body, context = quote, url = item.str("uri").ifBlank { item.str("url") },
        )
    }.distinctBy { it.id }
    val next = page.obj("cursor")?.run {
        val id = lng("id")
        val time = lng("time")
        if (entries.isEmpty() || optBoolean("is_end") || int("is_end") == 1 || id <= 0 || time <= 0) null
        else MessageCursor(id, time).takeUnless { it == previous }
    }
    return MessagePage(entries, next)
}

internal fun JSONObject.sharedVideo(): SharedVideo? {
    if (int("msg_type") != 7) return null
    val body = runCatching { JSONObject(str("content")) }.getOrNull() ?: return null
    val video = UrlParser.parse(body.str("bvid")) as? UrlHit.Video ?: return null
    val cover = normalizeUrl(body.str("cover")).takeIf {
        it.startsWith("https://") && runCatching { URI(it).host?.endsWith(".hdslb.com") == true }.getOrDefault(false)
    }.orEmpty()
    return SharedVideo(video.bvid, cover)
}
