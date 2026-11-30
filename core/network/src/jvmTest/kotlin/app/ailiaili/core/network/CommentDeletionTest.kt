package app.ailiaili.core.network

import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.Session
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class CommentDeletionTest {
    private val comment = Comment(42L, "发布者", "", "测试评论", 0, "", 0, mid = 7L)
    private var current = Session(sessData = "session", dedeUserId = "7")
    private val client = BiliClient({ current }, {})

    @Test
    fun rejectsDeletingAfterAccountChanges() = runBlocking {
        current = current.copy(dedeUserId = "8")
        assertEquals("只能删除自己的评论", client.deleteComment(50L, comment, 11).exceptionOrNull()?.message)
    }

    @Test
    fun rejectsDeletingAfterLoggingOut() = runBlocking {
        current = current.copy(sessData = null)
        assertEquals("只能删除自己的评论", client.deleteComment(50L, comment, 1).exceptionOrNull()?.message)
    }

    @Test
    fun requiresTheSignedInOwnersCsrfToken() = runBlocking {
        assertEquals("请先登录后再操作", client.deleteComment(50L, comment, 11).exceptionOrNull()?.message)
    }
}
