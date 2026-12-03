package app.ailiaili.core.player

import java.util.concurrent.CountDownLatch
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LatestPlaybackCommandTest {
    @Test
    fun keepsOnlyLatestCommandWhileThePlaybackWorkerIsBusy() {
        val worker = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
        val busy = CountDownLatch(1)
        val release = CountDownLatch(1)
        val applied = mutableListOf<Long>()
        val command = LatestPlaybackCommand<Long>(worker) { applied += it }
        try {
            worker.execute {
                busy.countDown()
                release.await()
            }
            assertTrue(busy.await(5, TimeUnit.SECONDS))
            repeat(50) { command.submit(it.toLong()) }

            assertEquals(49L, command.latest)
            assertEquals(1, worker.queue.size)
            release.countDown()
            worker.submit {}.get(5, TimeUnit.SECONDS)

            assertEquals(listOf(49L), applied)
            assertNull(command.latest)
        } finally {
            release.countDown()
            worker.shutdownNow()
        }
    }

    @Test
    fun finishingTheRunningCommandKeepsTheNewRequest() {
        val worker = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val applied = mutableListOf<Float>()
        val command = LatestPlaybackCommand<Float>(worker) { speed ->
            if (speed == 3f) {
                started.countDown()
                release.await()
            }
            applied += speed
        }
        try {
            command.submit(3f)
            assertTrue(started.await(5, TimeUnit.SECONDS))
            command.submit(2f)
            command.submit(1f)

            assertEquals(1f, command.latest)
            release.countDown()
            worker.submit {}.get(5, TimeUnit.SECONDS)

            assertEquals(listOf(3f, 1f), applied)
            assertNull(command.latest)
        } finally {
            release.countDown()
            worker.shutdownNow()
        }
    }
}
