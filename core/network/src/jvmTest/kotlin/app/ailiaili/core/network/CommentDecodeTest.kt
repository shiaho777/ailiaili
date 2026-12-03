package app.ailiaili.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommentDecodeTest {
    @Test
    fun decodesRichCommentFields() {
        val json = JSONObject(
            """
            {
              "rpid": 1,
              "member": {
                "uname": "测试用户",
                "avatar": "//i0.hdslb.com/avatar.jpg",
                "mid": 42,
                "level_info": { "current_level": 5 }
              },
              "content": {
                "message": "回复 @雨霁影清 看这个[微笑]",
                "emote": {
                  "[微笑]": {
                    "url": "//i0.hdslb.com/emote.png",
                    "meta": { "size": 2 }
                  }
                },
                "pictures": [
                  {
                    "img_src": "//i0.hdslb.com/pic.jpg",
                    "img_width": 1200,
                    "img_height": 800
                  }
                ]
              },
              "like": 3,
              "rcount": 2,
              "action": 1,
              "reply_control": {
                "location": "IP属地：上海",
                "time_desc": "1小时前"
              },
              "replies": []
            }
            """.trimIndent(),
        )

        val comment = parseComment(json, upperMid = 42)

        assertEquals("测试用户", comment.name)
        assertEquals("https://i0.hdslb.com/avatar.jpg", comment.face)
        assertEquals(listOf("雨霁影清"), comment.mentions)
        assertEquals(1, comment.emotes.size)
        assertEquals("https://i0.hdslb.com/emote.png", comment.emotes["[微笑]"]?.url)
        assertEquals(2, comment.emotes["[微笑]"]?.size)
        assertEquals(1, comment.pictures.size)
        assertEquals("https://i0.hdslb.com/pic.jpg", comment.pictures[0].url)
        assertEquals(1200, comment.pictures[0].width)
        assertEquals(800, comment.pictures[0].height)
        assertEquals("上海", comment.location)
        assertEquals(5, comment.level)
        assertTrue(comment.up)
        assertTrue(comment.liked)
    }

    @Test
    fun dropsEmoteNotUsedInMessage() {
        val json = JSONObject(
            """
            {
              "rpid": 2,
              "content": {
                "message": "纯文本",
                "emote": {
                  "[微笑]": { "url": "//i0.hdslb.com/emote.png" }
                }
              }
            }
            """.trimIndent(),
        )
        val comment = parseComment(json)
        assertTrue(comment.emotes.isEmpty())
    }

    @Test
    fun stopsAfterFullFinalCommentPageEvenWhenTotalIncludesMoreReplies() {
        val data = JSONObject()
            .put("cursor", JSONObject("""{"all_count":158,"next":8,"is_end":true}"""))
            .put("replies", commentRows(1..20))

        val page = parseCommentPage(data, requestedCursor = 5)

        assertEquals(20, page.items.size)
        assertEquals(158, page.total)
        assertNull(page.next)
    }

    @Test
    fun followsServerCursorOnShortCommentPage() {
        val data = JSONObject(
            """{"cursor":{"next":12,"is_end":false},"top":{"upper":{"rpid":1}},"replies":[{"rpid":1},{"rpid":2}]}""",
        )

        val first = parseCommentPage(data, requestedCursor = 0)
        val repeated = parseCommentPage(data, requestedCursor = 12)

        assertEquals(listOf(1L, 2L), first.items.map { it.rpid })
        assertTrue(first.items.first().pinned)
        assertEquals(12, first.next)
        assertNull(repeated.next)
    }

    @Test
    fun stopsAfterFullFinalReplyPageUsingServerPageSizeAndCount() {
        val data = JSONObject("""{"page":{"num":1,"size":2,"count":4},"replies":[{"rpid":1},{"rpid":2}]}""")
        val first = parseCommentReplyPage(data, requestedPage = 1)
        data.put("page", JSONObject("""{"num":2,"size":2,"count":4}"""))
        data.put("replies", commentRows(3..4))
        val last = parseCommentReplyPage(data, requestedPage = 2)

        assertEquals(2, first.next)
        assertEquals(listOf(3L, 4L), last.items.map { it.rpid })
        assertNull(last.next)
    }

    @Test
    fun stopsOnEmptyPagesEvenIfMetadataSuggestsMore() {
        val comments = JSONObject("""{"cursor":{"next":12,"is_end":false},"replies":null}""")
        val replies = JSONObject("""{"page":{"num":1,"size":20,"count":200},"replies":[]}""")

        assertNull(parseCommentPage(comments, requestedCursor = 0).next)
        assertNull(parseCommentReplyPage(replies, requestedPage = 1).next)
    }

    @Test
    fun retainsPaginationOnlyWhileAppendingNewComments() {
        val data = JSONObject().put("cursor", JSONObject("""{"next":12,"is_end":false}"""))
        val first = parseCommentPage(data.put("replies", commentRows(1..2)), requestedCursor = 0)
        val repeated = first.appendTo(first.items)
        val overlapping = parseCommentPage(data.put("replies", commentRows(2..3)), requestedCursor = 4)
            .appendTo(first.items)

        assertEquals(first.items, repeated.items)
        assertNull(repeated.next)
        assertEquals(listOf(1L, 2L, 3L), overlapping.items.map { it.rpid })
        assertEquals(12, overlapping.next)
    }

    private fun commentRows(ids: IntRange): JSONArray = JSONArray().apply {
        for (id in ids) put(JSONObject().put("rpid", id))
    }
}
