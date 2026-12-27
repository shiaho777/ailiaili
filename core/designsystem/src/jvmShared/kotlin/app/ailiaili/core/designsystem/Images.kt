package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.ailiaili.core.model.USER_AGENT
import app.ailiaili.core.model.ioDispatcher
import app.ailiaili.core.network.HttpStream
import app.ailiaili.core.network.SharedHttp
import coil3.ImageLoader
import coil3.Uri
import coil3.compose.setSingletonImageLoaderFactory
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.ForwardingSource
import okio.Source
import okio.buffer
import okio.source

private const val COVER_DISK_MAX_BYTES = 256L * 1024 * 1024
private const val THUMBNAIL_MAX_BYTES = 2L * 1024 * 1024
private const val THUMBNAIL_MAX_AGE_MS = 24L * 60 * 60 * 1000

@Composable
fun InstallBiliImages() {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .fetcherCoroutineContext(ioDispatcher)
            .components {
                add(ThumbnailRequests())
                add(BiliImageFetcher.Factory())
            }
            .memoryCache {
                coil3.memory.MemoryCache.Builder()
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(
                        app.ailiaili.core.data.imageCacheDirs().first().absolutePath.toPath(),
                    )
                    .maxSizeBytes(COVER_DISK_MAX_BYTES)
                    .build()
            }
            .build()
    }
    LaunchedEffect(Unit) {
        withContext(ioDispatcher) {
            app.ailiaili.core.data.imageCacheDirs().drop(1).forEach { legacy ->
                runCatching { if (legacy.exists()) legacy.deleteRecursively() }
            }
        }
    }
}

private fun String.toPath(): okio.Path = with(okio.Path.Companion) { this@toPath.toPath() }

internal class BiliImageFetcher(
    private val uri: Uri,
    private val options: Options,
    private val diskCache: () -> DiskCache?,
    private val open: suspend (String) -> HttpStream = { url ->
        SharedHttp.default.openStream(
            url,
            mapOf("User-Agent" to USER_AGENT, "Referer" to "https://www.bilibili.com/"),
            readAheadBytes = if (uri.isPublicThumbnail()) 128 * 1024 else 0,
        )
    },
) : Fetcher {
    override suspend fun fetch(): SourceFetchResult? {
        val url = uri.toString()
        val key = options.diskCacheKey ?: url
        val policy = options.diskCachePolicy
        val cache = if ((policy.readEnabled || policy.writeEnabled) && uri.isPublicThumbnail()) {
            runCatching { diskCache() }.getOrNull()
        } else null
        if (cache != null && policy.readEnabled) {
            cache.readThumbnail(key)?.let { return it }
        }
        if (!options.networkCachePolicy.readEnabled) return null
        val stream = open(url)
        try {
            currentCoroutineContext().ensureActive()
            val source = if (cache != null && policy.writeEnabled) cache.cacheThumbnail(key, stream) else stream.source()
            return SourceFetchResult(
                source = ImageSource(source = source.buffer(), fileSystem = options.fileSystem),
                mimeType = stream.contentType,
                dataSource = DataSource.NETWORK,
            )
        } catch (t: Throwable) {
            stream.close()
            throw t
        }
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != "http" && data.scheme != "https") return null
            return BiliImageFetcher(data, options, { imageLoader.diskCache })
        }
    }
}

private val thumbnailPath = Regex("/bfs/(archive|face|bangumi|season|live|emote)/[a-zA-Z0-9._-]+@[0-9]+w_[0-9]+h")

internal fun Uri.isPublicThumbnail(): Boolean =
    scheme == "https" && authority?.endsWith(".hdslb.com") == true && query == null && fragment == null &&
        thumbnailPath.matches(path.orEmpty())

private fun DiskCache.readThumbnail(key: String): SourceFetchResult? = runCatching {
    val snapshot = openSnapshot(key) ?: return null
    try {
        val valid = fileSystem.source(snapshot.metadata).buffer().use {
            it.readLong() > System.currentTimeMillis() && it.readLong() == fileSystem.metadata(snapshot.data).size
        }
        if (!valid) {
            snapshot.close()
            return null
        }
        SourceFetchResult(
            source = ImageSource(file = snapshot.data, fileSystem = fileSystem, diskCacheKey = key, closeable = snapshot),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    } catch (t: Throwable) {
        snapshot.close()
        throw t
    }
}.getOrNull()

private fun DiskCache.cacheThumbnail(key: String, stream: HttpStream): Source {
    val upstream = stream.source()
    val now = System.currentTimeMillis()
    if (stream.cacheUntilMillis <= now || stream.contentType?.startsWith("image/") != true ||
        stream.contentLength > THUMBNAIL_MAX_BYTES || stream.contentLength == 0L
    ) return upstream
    val editor = runCatching { openEditor(key) }.getOrNull() ?: return upstream
    val output = runCatching { fileSystem.sink(editor.data).buffer() }.getOrElse {
        runCatching { editor.abort() }
        return upstream
    }
    return object : ForwardingSource(upstream) {
        private var bytes = 0L
        private var writing = true

        override fun read(sink: Buffer, byteCount: Long): Long {
            val count = super.read(sink, byteCount)
            if (!writing) return count
            if (count > 0) {
                bytes += count
                if (bytes > THUMBNAIL_MAX_BYTES) {
                    abort()
                } else {
                    runCatching {
                        sink.copyTo(output.buffer, sink.size - count, count)
                        output.emitCompleteSegments()
                    }.onFailure { abort() }
                }
            }
            if (writing && (count == -1L || bytes == stream.contentLength)) {
                if (bytes > 0 && (stream.contentLength < 0 || bytes == stream.contentLength)) {
                    runCatching {
                        output.close()
                        fileSystem.sink(editor.metadata).buffer().use {
                            it.writeLong(minOf(stream.cacheUntilMillis, now + THUMBNAIL_MAX_AGE_MS))
                            it.writeLong(bytes)
                        }
                        editor.commit()
                        writing = false
                    }.onFailure { abort() }
                } else abort()
            }
            return count
        }

        private fun abort() {
            writing = false
            runCatching { output.close() }
            runCatching { editor.abort() }
        }

        override fun close() {
            if (writing) abort()
            super.close()
        }
    }
}
