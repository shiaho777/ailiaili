package app.ailiaili.core.model

data class MessageCounts(
    val privateMessages: Int = 0,
    val replies: Int = 0,
    val mentions: Int = 0,
    val likes: Int = 0,
    val system: Int = 0,
) {
    val total: Int get() = privateMessages + replies + mentions + likes + system
}

enum class NoticeKind { Replies, Mentions, Likes }

data class MessageCursor(val before: Long, val time: Long = 0)

data class MessagePage<T>(val items: List<T>, val next: MessageCursor? = null)

data class InteractionNotice(
    val id: Long,
    val actorId: Long,
    val actor: String,
    val face: String,
    val time: Long,
    val text: String,
    val context: String,
    val url: String,
)
