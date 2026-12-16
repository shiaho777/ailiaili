package app.ailiaili.core.designsystem

import app.ailiaili.core.network.HttpEngine
import app.ailiaili.core.network.HttpStream
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.Uri
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.Fetcher
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.Options
import coil3.toUri
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import okio.buffer
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ImageCacheTest {
    private val url = "https://i0.hdslb.com/bfs/archive/cover.jpg@800w_450h"
    private val bytes = ByteArray(32_768) { it.toByte() }
    private val options = Options(PlatformContext.INSTANCE)

    private fun withCache(test: suspend (DiskCache) -> Unit) = runBlocking {
        val dir = createTempDirectory().toFile()
        val cache = DiskCache.Builder().directory(dir.toOkioPath()).maxSizeBytes(4L * 1024 * 1024).build()
        try {
            test(cache)
        } finally {
            cache.shutdown()
            dir.deleteRecursively()
        }
    }

    private fun stream(length: Long = bytes.size.toLong()) =
        HttpStream(bytes.inputStream(), "image/jpeg", length, Long.MAX_VALUE)

    private suspend fun BiliImageFetcher.read(): DataSource {
        val result = assertNotNull(fetch())
        result.source.use { assertContentEquals(bytes, it.source().readByteArray()) }
        return result.dataSource
    }

    @Test
    fun newLoaderDecodesFromReopenedDiskWithoutNetwork() = withCache { cache ->
        val png = ByteArrayOutputStream().apply {
            ImageIO.write(BufferedImage(48, 27, BufferedImage.TYPE_INT_ARGB), "png", this)
        }.toByteArray()
        val context = PlatformContext.INSTANCE
        suspend fun decode(disk: DiskCache, online: Boolean): DataSource {
            val loader = ImageLoader.Builder(context).diskCache(disk).components {
                add(Fetcher.Factory<Uri> { data, opts, images ->
                    BiliImageFetcher(data, opts, { images.diskCache }) {
                        check(online)
                        HttpStream(png.inputStream(), "image/png", png.size.toLong(), Long.MAX_VALUE)
                    }
                })
            }.build()
            try {
                val request = ImageRequest.Builder(context).data(url)
                    .networkCachePolicy(if (online) CachePolicy.ENABLED else CachePolicy.DISABLED).build()
                val result = assertIs<SuccessResult>(loader.execute(request))
                assertEquals(48, result.image.width)
                assertEquals(27, result.image.height)
                return result.dataSource
            } finally {
                loader.shutdown()
                disk.shutdown()
            }
        }
        assertEquals(DataSource.NETWORK, decode(cache, true))
        val reopened = DiskCache.Builder().directory(cache.directory).maxSizeBytes(cache.maxSize).build()
        assertEquals(DataSource.DISK, decode(reopened, false))
    }

    @Test
    fun repeatReadsUseDiskUntilClearedAndHonorHttpPolicy() = withCache { cache ->
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { call ->
            requests.incrementAndGet()
            call.responseHeaders.add("Cache-Control", call.requestURI.path.drop(1))
            call.responseHeaders.add("Content-Type", "image/jpeg")
            call.sendResponseHeaders(200, bytes.size.toLong())
            call.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val http = HttpEngine(2000, 2000)
            fun fetcher(policy: String) = BiliImageFetcher(url.toUri(), options, { cache }) {
                http.openStream("http://127.0.0.1:${server.address.port}/$policy", emptyMap())
            }
            assertEquals(DataSource.NETWORK, fetcher("max-age=120").read())
            assertEquals(DataSource.DISK, fetcher("max-age=120").read())
            assertEquals(1, requests.get())
            cache.clear()
            for (policy in listOf("no-store", "no-cache", "private", "max-age=0")) {
                assertEquals(DataSource.NETWORK, fetcher(policy).read())
                assertNull(cache.openSnapshot(url))
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun onlyPublicResizedImagesAreEligible() = withCache { cache ->
        for (link in listOf(
            url.substringBefore('@'), "$url?token=test", url.replace("archive", "im"),
            url.replace("hdslb.com", "hdslb.com.invalid"), url.replace("https:", "http:"),
        )) {
            val fetcher = BiliImageFetcher(link.toUri(), options, { cache }) { stream() }
            assertEquals(DataSource.NETWORK, fetcher.read())
            assertNull(cache.openSnapshot(link))
        }
        val offline = options.copy(networkCachePolicy = CachePolicy.DISABLED)
        assertNull(BiliImageFetcher(url.toUri(), offline, { cache }) { error("network") }.fetch())
        val readOnly = options.copy(diskCachePolicy = CachePolicy.READ_ONLY)
        BiliImageFetcher(url.toUri(), readOnly, { cache }) { stream() }.read()
        assertNull(cache.openSnapshot(url))
    }

    @Test
    fun abortedAndTruncatedTransfersDoNotPoisonNextRead() = withCache { cache ->
        val fetcher = BiliImageFetcher(url.toUri(), options, { cache }) { stream(-1) }
        assertNotNull(fetcher.fetch()).source.use { it.source().readByte() }
        assertNull(cache.openSnapshot(url))
        BiliImageFetcher(url.toUri(), options, { cache }) { stream(bytes.size + 1L) }.read()
        assertNull(cache.openSnapshot(url))
        assertEquals(DataSource.NETWORK, fetcher.read())
        assertEquals(DataSource.DISK, fetcher.read())
        cache.shutdown()
        assertEquals(DataSource.NETWORK, fetcher.read())
    }

    @Test
    fun expiredEntriesAreReplacedAndCanBeReadOfflineByExplicitKey() = withCache { cache ->
        val key = "custom-key"
        val editor = assertNotNull(cache.openEditor(key))
        cache.fileSystem.sink(editor.metadata).buffer().use { it.writeLong(0) }
        cache.fileSystem.sink(editor.data).buffer().use { it.writeUtf8("old") }
        editor.commit()
        val keyed = options.copy(diskCacheKey = key)
        assertEquals(DataSource.NETWORK, BiliImageFetcher(url.toUri(), keyed, { cache }) { stream() }.read())
        val offline = keyed.copy(networkCachePolicy = CachePolicy.DISABLED)
        assertEquals(DataSource.DISK, BiliImageFetcher(url.toUri(), offline, { cache }) { error("network") }.read())
    }
}
