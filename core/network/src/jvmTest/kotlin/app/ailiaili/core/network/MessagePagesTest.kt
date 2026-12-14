package app.ailiaili.core.network

import app.ailiaili.core.model.MessageCounts
import app.ailiaili.core.model.MessageCursor
import app.ailiaili.core.model.NoticeKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessagePagesTest {
    @Test
    fun countsDoNotDoubleCountMergedMentions() {
        val chat = JSONObject("""{"follow_unread":2,"unfollow_unread":1}""")
        val separate = JSONObject("""{"reply":2,"at":3,"recv_reply":2,"like":7,"sys_msg":1}""")
        val merged = JSONObject("""{"recv_reply":5,"at":3,"recv_like":7,"sys_msg":1}""")
        val expected = MessageCounts(3, 2, 3, 7, 1)
        assertEquals(expected, messageCounts(separate, chat))
        assertEquals(expected, messageCounts(merged, chat))
        assertEquals(16, expected.total)
    }

    @Test
    fun decodesSharedVideosWithoutFetchingArbitraryCovers() {
        val content = JSONObject().put("bvid", "BV1xx411c7mD").put("cover", "//i0.hdslb.com/demo.jpg")
        val message = JSONObject().put("msg_type", 7).put("content", content.toString())
        assertEquals("https://i0.hdslb.com/demo.jpg", message.sharedVideo()?.cover)
        message.put("content", content.put("cover", "https://example.org/cover").toString())
        assertEquals("", message.sharedVideo()?.cover)
        assertNull(message.put("msg_type", 1).sharedVideo())
    }

    @Test
    fun stopsIfTheServerRepeatsTheSamePage() {
        val data = JSONObject("""{"has_more":1}""")
        assertEquals(MessageCursor(31), data.olderMessages(31, null))
        assertNull(data.olderMessages(31, MessageCursor(31)))
        assertNull(data.olderMessages(null, MessageCursor(31)))
        assertNull(JSONObject("""{"has_more":0}""").olderMessages(1, null))
    }

    @Test
    fun readsGroupedLikesAndQuotedReplies() {
        val likes = JSONObject("""{"total":{"items":[{"id":42,"counts":2,"like_time":100,"users":[{"mid":3,"nickname":"小云"}],"item":{"title":"星空"}}],"cursor":{"id":42,"time":100,"is_end":false}}}""")
        val page = likes.noticePage(NoticeKind.Likes, null)
        assertEquals("小云 等 2 人", page.items.single().actor)
        assertEquals("星空", page.items.single().text)
        assertEquals(MessageCursor(42,100), page.next)
        assertNull(likes.noticePage(NoticeKind.Likes, page.next).next)
        val reply = JSONObject("""{"items":[{"id":"33","user":{"nickname":"测试"},"item":{"source_content":"新回复","target_reply_content":"原文","uri":"https://t.bilibili.com/42"}}],"cursor":{"is_end":true}}""")
            .noticePage(NoticeKind.Replies, null)
        assertEquals("原文", reply.items.single().context)
        assertEquals("新回复", reply.items.single().text)
        assertNull(reply.next)
    }
}
