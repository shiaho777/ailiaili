package app.ailiaili.core.data

import app.ailiaili.core.model.PlayInfo
import app.ailiaili.core.model.CacheEntry
import app.ailiaili.core.model.ViewChapter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class DownloadQueueTest {
    @Test
    fun networkLossDuringExtrasRequeuesOnlyMissingWork() = runBlocking {
        val dir = Files.createTempDirectory("download-reconnect").toFile()
        try {
            val request = DownloadRequest("BVextras", 8, "Part", "", 80, includeSubtitles = true)
            val entry = CacheEntry(request.bvid, "Part", "", "video.mp4", null, 80, request.cid)
            val started = kotlinx.coroutines.CompletableDeferred<Unit>()
            val retry = kotlinx.coroutines.CompletableDeferred<Unit>()
            val media = AtomicInteger()
            val extras = AtomicInteger()
            val queue = DownloadQueue(
                AppFile(dir.resolve("tasks.json").path),
                resolve = { PlayInfo("url", null, emptyList(), 0, emptyList(), 80) },
                transfer = { _, _, _, _ -> media.incrementAndGet(); entry },
                removePartial = {},
                savedEntry = { _, path -> entry.takeIf { path == entry.videoPath } },
                saveExtras = { _, _ ->
                    if (extras.incrementAndGet() == 1) {
                        started.complete(Unit)
                        retry.await()
                        error("interrupted")
                    }
                },
            )
            queue.enqueue(listOf(request))
            withTimeout(3000) { started.await() }
            queue.setNetwork(DownloadNetwork.Offline)
            retry.complete(Unit)
            val row = withTimeout(3000) {
                queue.tasks.first { it.single().phase != DownloadPhase.Finalizing }.single()
            }
            assertEquals(DownloadPhase.Queued, row.phase)
            assertEquals(entry.videoPath, row.savedVideoPath)
            queue.setNetwork(DownloadNetwork.Available)
            withTimeout(3000) { queue.completedRevision.first { it == 1 } }
            assertEquals(1, media.get())
            assertEquals(2, extras.get())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun bulkPausePublishesOneSnapshotWithoutInterruptingFinalization() = runBlocking {
        val tmp = Files.createTempDirectory("download-bulk").toFile()
        val release = kotlinx.coroutines.CompletableDeferred<Unit>()
        try {
            val queue = DownloadQueue(
                AppFile(tmp.resolve("tasks.json").path),
                resolve = { PlayInfo("url", null, emptyList(), 0, emptyList(), 80) },
                transfer = { request, _, _, _ -> CacheEntry(request.bvid, "", "", "file", null, 80, request.cid) },
                saveExtras = { _, _ -> release.await() },
                removePartial = {},
            )
            val items = (1L..1000L).map { DownloadRequest("BV1", it, "part", "", 80, includeSubtitles = it == 1L) }
            queue.enqueue(items)
            withTimeout(5000) { queue.tasks.first { it.first().phase == DownloadPhase.Finalizing } }
            val snapshots = mutableListOf<List<DownloadTask>>()
            val collector = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
                queue.tasks.collect { snapshots += it }
            }
            try {
                queue.pauseAll()
                assertEquals(2, snapshots.size)
                assertEquals(DownloadPhase.Finalizing, snapshots.last().first().phase)
                assertEquals(999, snapshots.last().count { it.phase == DownloadPhase.Paused })
            } finally {
                collector.cancel()
                release.complete(Unit)
            }
            withTimeout(5000) { queue.completedRevision.first { it == 1 } }
            assertEquals(items.drop(1), queue.tasks.value.map { it.request })
        } finally {
            release.complete(Unit)
            tmp.deleteRecursively()
        }
    }

    @Test
    fun incompleteExportSurvivesRestartAndRetriesOfflineWithoutDownloadingAgain() = runBlocking {
        val tmp = Files.createTempDirectory("offline-export").toFile()
        try {
            val file = AppFile(tmp.resolve("tasks.json").absolutePath)
            val request = DownloadRequest("BVpart", 4, "part", "", 80, destination = "content://old", includeDanmaku = true)
            val entry = CacheEntry(request.bvid, request.title, "", "video.m4s", "audio.m4s", 80, request.cid)
            val extras = AtomicInteger()
            val transfers = AtomicInteger()
            val queue = DownloadQueue(file,
                resolve = { PlayInfo("", null, emptyList(), 9000, emptyList(), 80) },
                transfer = { _, _, _, _ -> transfers.incrementAndGet(); entry },
                removePartial = {},
                saveExtras = { _, _ -> extras.incrementAndGet() },
                exportFiles = { files, _ -> files.size - 1 },
            )
            queue.enqueue(listOf(request))
            withTimeout(5000) { queue.tasks.first { it.singleOrNull()?.phase == DownloadPhase.Failed } }
            assertEquals(true, queue.tasks.value.single().exportPending)
            assertEquals(0, queue.completedRevision.value)
            val attempts = AtomicInteger()
            val restored = DownloadQueue(file,
                resolve = { error("unexpected network") },
                transfer = { _, _, _, _ -> error("unexpected download") },
                removePartial = {},
                savedEntry = { _, path -> entry.takeIf { it.videoPath == path } },
                saveExtras = { _, _ -> extras.incrementAndGet() },
                exportFiles = { files, destination ->
                    attempts.incrementAndGet()
                    if (destination == "content://old") throw SecurityException()
                    assertEquals("content://new", destination)
                    assertEquals(2, files.size)
                    files.size
                },
            )
            restored.setNetwork(DownloadNetwork.Offline)
            restored.resume(request.key)
            withTimeout(5000) { restored.tasks.first { it.singleOrNull()?.phase == DownloadPhase.Failed } }
            assertEquals(true, restored.tasks.value.single().exportPending)
            restored.retryExport(request.key, "content://new")
            withTimeout(5000) { restored.completedRevision.first { it == 1 } }
            assertEquals(2, attempts.get())
            assertEquals(1, transfers.get())
            assertEquals(1, extras.get())
            assertEquals(emptyList(), restored.tasks.value)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun prioritizingAQueuedPartPreservesPausedTasksAndSurvivesRestart() {
        val dir = Files.createTempDirectory("download-priority").toFile()
        try {
            val file = AppFile(dir.resolve("tasks.json").path)
            fun queue() = DownloadQueue(file, resolve = { error("offline") },
                transfer = { _, _, _, _ -> error("offline") }, removePartial = {})
            val queue = queue()
            queue.setNetwork(DownloadNetwork.Offline)
            val parts = (1L..4L).map { DownloadRequest("BV1", it, "Part $it", "", 80) }
            queue.enqueue(parts)
            queue.pause(parts.first().key)
            assertEquals(false, queue.prioritize(parts.first().key))
            assertEquals(true, queue.prioritize(parts.last().key))
            assertEquals(false, queue.prioritize(parts.last().key))
            assertEquals(DownloadPhase.Paused, queue.tasks.value.first().phase)
            assertEquals(listOf(1L, 4L, 2L, 3L), queue().tasks.value.map { it.request.cid })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun retriesOnlyRequestedExtrasAfterRestart() = runBlocking {
        val tmp = Files.createTempDirectory("ailiaili-extra-retry").toFile()
        try {
            val file = AppFile(tmp.resolve("queue.json").path)
            val request = DownloadRequest("BVfixture", 1, "视频", "", 80, includeSubtitles = true)
            val video = tmp.resolve("part.mp4").apply { writeBytes(byteArrayOf(1)) }
            val entry = CacheEntry(request.bvid, request.title, "", video.path, null, 80, request.cid)
            val queue = DownloadQueue(file,
                resolve = { PlayInfo("", null, emptyList(), 20_000, emptyList(), 80) },
                transfer = { _, _, _, _ -> entry }, removePartial = {},
                saveExtras = { _, _ -> error("字幕保存失败") },
            )
            queue.enqueue(listOf(request))
            withTimeout(5_000) { queue.tasks.first { it.singleOrNull()?.phase == DownloadPhase.Failed } }
            assertEquals(0, queue.completedRevision.value)
            assertEquals(video.path, queue.tasks.value.single().savedVideoPath)
            val retries = AtomicInteger()
            val restored = DownloadQueue(file,
                resolve = { error("unexpected media request") },
                transfer = { _, _, _, _ -> error("unexpected media transfer") }, removePartial = {},
                savedEntry = { item, path -> entry.takeIf { item == request && path == video.path } },
                saveExtras = { _, _ -> retries.incrementAndGet() },
            )
            assertEquals(DownloadPhase.Failed, restored.tasks.value.single().phase)
            restored.retryFailed()
            withTimeout(5_000) { restored.completedRevision.first { it == 1 } }
            assertEquals(1, retries.get())
            assertEquals(emptyList(), restored.tasks.value)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun savesChaptersWhenNeitherOptionalOverlayWasSelected() = runBlocking {
        val tmp = Files.createTempDirectory("ailiaili-queued-chapters").toFile()
        try {
            val item = DownloadRequest("BV1xx411c7mD", 101, "Part", "", 80)
            val chapter = ViewChapter(0, 12, "开头")
            val video = tmp.resolve("part.mp4").apply { writeBytes(byteArrayOf(1)) }
            val entry = CacheEntry(item.bvid, item.title, "", video.absolutePath, null, item.qn, item.cid)
            val queue = DownloadQueue(
                AppFile(tmp.resolve("downloads.json").absolutePath),
                resolve = { PlayInfo("unused", null, emptyList(), 12_000, emptyList(), 80) },
                transfer = { _, _, _, _ -> entry },
                removePartial = {},
                saveExtras = { request, saved ->
                    assertEquals(item, request)
                    writeCachedPlayback(saved, CachedPlayback(chapters = listOf(chapter)))
                },
            )
            queue.enqueue(listOf(item))
            withTimeout(5_000) { queue.completedRevision.first { it == 1 } }
            assertEquals(listOf(chapter), readCachedPlayback(entry).chapters)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun retryingFailuresLeavesPausedTasksAloneAndWaitsForNetwork() = runBlocking {
        val tmp = Files.createTempDirectory("ailiaili-retry-queue").toFile()
        try {
            val failed = DownloadRequest("BV1xx411c7mD", 101, "First part", "", 80)
            val paused = failed.copy(cid = 202)
            val attempts = AtomicInteger()
            val info = PlayInfo("unused", null, emptyList(), 0, emptyList(), 80)
            val queue = DownloadQueue(
                AppFile(tmp.resolve("downloads.json").absolutePath),
                resolve = {
                    check(it == failed)
                    if (attempts.incrementAndGet() == 1) error("probe failed")
                    info
                },
                transfer = { _, _, _, _ -> null },
                removePartial = {},
            )
            queue.setNetwork(DownloadNetwork.Offline)
            queue.enqueue(listOf(failed, paused))
            queue.pause(paused.key)
            queue.setNetwork(DownloadNetwork.Available)
            withTimeout(5_000) { queue.tasks.first { it.first().phase == DownloadPhase.Failed } }

            queue.setNetwork(DownloadNetwork.Offline)
            queue.retryFailed()
            assertEquals(listOf(DownloadPhase.Queued, DownloadPhase.Paused), queue.tasks.value.map { it.phase })
            assertEquals(null, queue.tasks.value.first().error)
            assertEquals(1, attempts.get())

            queue.setNetwork(DownloadNetwork.Available)
            withTimeout(5_000) { queue.completedRevision.first { it == 1 } }
            assertEquals(listOf(paused), queue.tasks.value.map { it.request })
            assertEquals(2, attempts.get())
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun changingToAMeteredNetworkSuspendsAndResumesTheSameTask() = runBlocking {
        val tmp = Files.createTempDirectory("ailiaili-network-queue").toFile()
        try {
            val item = DownloadRequest("BV1xx411c7mD", 101, "Part one", "", 80)
            val attempts = AtomicInteger()
            val info = PlayInfo("unused", null, emptyList(), 0, emptyList(), 80)
            val queue = DownloadQueue(
                AppFile(tmp.resolve("downloads.json").absolutePath),
                resolve = { info },
                transfer = { _, _, token, progress ->
                    progress(DownloadPhase.Video, 3, 10)
                    if (attempts.incrementAndGet() == 1) {
                        while (true) {
                            token.check()
                            Thread.sleep(10)
                        }
                    }
                    null
                },
                removePartial = {},
            )
            queue.enqueue(listOf(item))
            withTimeout(5_000) { queue.tasks.first { it.singleOrNull()?.phase == DownloadPhase.Video } }
            queue.setNetwork(DownloadNetwork.Metered)
            withTimeout(5_000) { queue.tasks.first { it.singleOrNull()?.phase == DownloadPhase.Queued } }
            assertEquals(1, attempts.get())

            queue.pauseAll()
            assertEquals(DownloadPhase.Paused, queue.tasks.value.single().phase)
            queue.resumeAll()
            assertEquals(DownloadPhase.Queued, queue.tasks.value.single().phase)
            queue.setNetwork(DownloadNetwork.Available)
            withTimeout(5_000) { queue.completedRevision.first { it == 1 } }
            assertEquals(2, attempts.get())
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun pausesRestoresAndResumesIndependentParts() = runBlocking {
        val tmp = Files.createTempDirectory("ailiaili-queue").toFile()
        try {
            val file = AppFile(tmp.resolve("downloads.json").absolutePath)
            val first = DownloadRequest("BV1xx411c7mD", 101, "Part one", "", 80)
            val second = first.copy(cid = 202, title = "Part two")
            val attempts = AtomicInteger()
            val info = PlayInfo("unused", null, emptyList(), 0, emptyList(), 80)
            val queue = DownloadQueue(
                file,
                resolve = { info },
                transfer = { request, _, token, progress ->
                    progress(DownloadPhase.Video, 3, 10)
                    if (request == first && attempts.incrementAndGet() == 1) {
                        while (true) {
                            token.check()
                            Thread.sleep(10)
                        }
                    }
                    null
                },
                removePartial = {},
            )

            assertEquals(2, queue.enqueue(listOf(first, first, second)))
            withTimeout(5_000) { queue.tasks.first { it.firstOrNull()?.phase == DownloadPhase.Video } }
            queue.pause(first.key)
            withTimeout(5_000) { queue.completedRevision.first { it == 1 } }
            assertEquals(DownloadPhase.Paused, queue.tasks.value.single().phase)

            val restored = DownloadQueue(file, resolve = { info }, transfer = { _, _, _, _ -> null }, removePartial = {})
            assertEquals(listOf(first), restored.tasks.value.map { it.request })
            assertEquals(DownloadPhase.Paused, restored.tasks.value.single().phase)

            queue.resume(first.key)
            withTimeout(5_000) { queue.completedRevision.first { it == 2 } }
            assertEquals(emptyList(), queue.tasks.value)
        } finally {
            tmp.deleteRecursively()
        }
    }
}
