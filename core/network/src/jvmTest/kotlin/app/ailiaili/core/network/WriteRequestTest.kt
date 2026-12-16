package app.ailiaili.core.network

import app.ailiaili.core.model.QrStatus
import app.ailiaili.core.model.Session
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals

class WriteRequestTest {
    @Test
    fun staleSenderCannotStartAnUploadOrSendText() = runBlocking {
        val original = Session(sessData = "one", dedeUserId = "1")
        val client = BiliClient({ Session(sessData = "two", dedeUserId = "2") }, {})
        val upload = client.sendUploadedImage(42, original) { error("unexpected upload") }
        val text = client.sendMsg(42, "test", original)
        assertEquals("登录状态已变更，请重新操作", upload.exceptionOrNull()?.message)
        assertEquals("登录状态已变更，请重新操作", text.exceptionOrNull()?.message)
    }

    @Test
    fun identityChangeDuringUploadStopsBeforeSending() = runBlocking {
        val original = Session(sessData = "one", dedeUserId = "1")
        for (next in listOf(Session(), Session("two", dedeUserId = "2"), original.copy(sessData = "renewed"))) {
            var active = original
            val client = BiliClient({ active }, {})
            val result = client.sendUploadedImage(42, original) { snapshot ->
                assertEquals(original, snapshot)
                active = next
                "https://example.invalid/image.png"
            }
            assertEquals("登录状态已变更，请重新操作", result.exceptionOrNull()?.message)
        }
    }

    @Test
    fun qrLoginRequiresCompleteAndPersistedCredentials() = runBlocking {
        val original = Session("one", "c1", "1", "old", buvid3 = "device")
        var active = original
        val client = BiliClient({ active }, { active = it })
        val headers = listOf("SESSDATA=two; Path=/", "bili_jct=c2", "DedeUserID=2")
        assertEquals(QrStatus.Failed, client.absorbCookies(headers.dropLast(1)))
        assertEquals(original, active)
        val blocked = BiliClient({ active }, { throw java.io.IOException() })
        assertEquals(QrStatus.Failed, blocked.absorbCookies(headers))
        assertEquals(QrStatus.Success, client.absorbCookies(headers))
        assertEquals(Session("two", "c2", "2", buvid3 = "device"), active)
    }

    @Test
    fun serviceUnavailableDoesNotReplayAnyPostBody() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<String>()
        server.createContext("/") { exchange ->
            exchange.use {
                it.requestBody.readBytes()
                requests += it.requestMethod + it.requestURI.path
                it.responseHeaders.add("Retry-After", "0")
                it.sendResponseHeaders(503, -1)
            }
        }
        server.start()
        try {
            val http = HttpEngine(2000, 2000)
            val base = "http://127.0.0.1:${server.address.port}"
            assertEquals(503, http.post("$base/form", mapOf("a" to "1")).code)
            assertEquals(503, http.postJson("$base/json", "{}", emptyMap()).code)
            assertEquals(503, http.postMultipart("$base/image", emptyMap(), "file", "a.png", byteArrayOf(1), "image/png", emptyMap()).code)
            assertEquals(listOf("POST/form", "POST/json", "POST/image"), requests.toList())
        } finally {
            server.stop(0)
        }
    }
}
