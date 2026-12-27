package app.ailiaili.core.network

import app.ailiaili.core.model.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import kotlin.test.Test
import kotlin.test.assertTrue

class ReadCancellationTest {
    @Test
    fun cancellingSmallThumbnailDuringReadAheadClosesItsSocket() = runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 5000
            val job = launch(Dispatchers.IO) {
                SharedHttp.default.openStream("http://127.0.0.1:${server.localPort}/thumbnail", emptyMap(), 1024).use {
                    error("Unexpected partial image")
                }
            }
            server.accept().use { socket ->
                socket.soTimeout = 2000
                val reader = socket.getInputStream().bufferedReader()
                while (!reader.readLine().isNullOrEmpty()) Unit
                socket.getOutputStream().apply {
                    write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\na".encodeToByteArray())
                    flush()
                }
                job.cancel()
                assertTrue(try { reader.read() == -1 } catch (_: SocketException) { true })
                withTimeout(1500) { job.join() }
            }
        }
    }

    @Test
    fun cancellingTheLastReaderClosesTheInProgressResponse() = runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 5000
            val job = launch(Dispatchers.IO) {
                ApiReads({ Session() }).text("http://127.0.0.1:${server.localPort}/slow", "test")
            }
            server.accept().use { socket ->
                socket.soTimeout = 3000
                val reader = socket.getInputStream().bufferedReader()
                while (!reader.readLine().isNullOrEmpty()) Unit
                socket.getOutputStream().apply {
                    write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\n{".encodeToByteArray())
                    flush()
                }
                job.cancel()
                val closed = try {
                    reader.read() == -1
                } catch (_: SocketException) {
                    true
                }
                assertTrue(closed)
                withTimeout(1500) { job.join() }
            }
        }
    }
}
