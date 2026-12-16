package app.ailiaili.feature.player

import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.network.LiveDanmaku
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackDanmakuTest {
    @Test
    fun quietRoomFlushesWithoutAnotherMessage() = runBlocking {
        val state = PlaybackDanmaku()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            state.collectLive(flow {
                emit(LiveDanmaku("hello"))
                awaitCancellation()
            }) { 2.0 }
        }
        try {
            assertTrue(state.chat.isEmpty())
            withTimeout(3000) { while (state.chat.isEmpty()) delay(20) }
            assertEquals("hello", state.chat.single().text)
            assertEquals(2.0, state.items.single().timeSec)
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun liveBurstKeepsOnlyRecentMessagesAndTheirArrivalTimes() = runBlocking {
        var seconds = 0.0
        val state = PlaybackDanmaku()
        state.collectLive(flow { repeat(1000) { emit(LiveDanmaku("$it")) } }) { seconds++ }
        assertEquals(120, state.chat.size)
        assertEquals("880", state.chat.first().text)
        assertEquals(400, state.items.size)
        assertEquals(600.0, state.items.first().timeSec)
        assertEquals(999.0, state.items.last().timeSec)
    }

    @Test
    fun reEnablingDoesNotLoadTheSamePartTwiceOrDelayLocalMessages() = runBlocking {
        val state = PlaybackDanmaku()
        val requests = mutableListOf<Int>()
        repeat(2) {
            val job = launch(start = CoroutineStart.UNDISPATCHED) {
                state.loadSegments({ 0 }, { 800 }) { index ->
                    requests += index
                    Result.success(listOf(Danmaku((index - 1) * 360.0, "remote", 1, 1)))
                }
            }
            job.cancelAndJoin()
        }
        state.echo(Danmaku(3.0, "local", 1, 1))
        assertEquals(listOf(1, 2), requests)
        assertEquals(listOf(0.0, 3.0, 360.0), state.items.map { it.timeSec })
    }
}
