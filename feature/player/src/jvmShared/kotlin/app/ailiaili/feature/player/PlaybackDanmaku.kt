package app.ailiaili.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.model.Danmaku
import app.ailiaili.core.network.LiveDanmaku
import app.ailiaili.core.player.PlayerEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class PlaybackDanmaku {
    private val window = DanmakuWindow()
    private var echoes = emptyList<Danmaku>()
    private val chatBatch = ArrayDeque<LiveDanmaku>()
    private val overlayBatch = ArrayDeque<Danmaku>()
    var items by mutableStateOf(emptyList<Danmaku>())
        private set
    var chatEnd by mutableLongStateOf(0L)
        private set
    var chat by mutableStateOf(emptyList<LiveDanmaku>())
        private set

    fun echo(item: Danmaku) {
        echoes = (echoes + item).takeLast(100)
        items = window.merged(echoes)
    }

    fun echoLive(message: LiveDanmaku, seconds: Double) {
        enqueue(message, seconds)
        flush()
    }

    private fun enqueue(message: LiveDanmaku, seconds: Double) {
        if (chatBatch.size == 120) chatBatch.removeFirst()
        if (overlayBatch.size == 400) overlayBatch.removeFirst()
        chatBatch.addLast(message)
        overlayBatch.addLast(Danmaku(seconds, message.text, message.mode, message.color))
    }

    private fun flush() {
        if (chatBatch.isEmpty()) return
        chatEnd += chatBatch.size
        chat = (chat + chatBatch).takeLast(120)
        items = (items + overlayBatch).takeLast(400)
        chatBatch.clear()
        overlayBatch.clear()
    }

    suspend fun collectLive(messages: Flow<LiveDanmaku>, seconds: () -> Double) = coroutineScope {
        var pending: Job? = null
        try {
            messages.catch { }.collect { message ->
                enqueue(message, seconds())
                if (pending == null) pending = launch {
                    delay(100)
                    flush()
                    pending = null
                }
            }
        } finally {
            pending?.cancel()
            flush()
        }
    }

    suspend fun loadSegments(
        positionMs: () -> Long,
        durationSec: () -> Int,
        load: suspend (Int) -> Result<List<Danmaku>>,
    ) = coroutineScope {
        window.resetFailures()
        while (isActive) {
            val segment = (positionMs() / 360_000).toInt().coerceAtLeast(0)
            if (window.moveTo(segment)) items = window.merged(echoes)
            val duration = durationSec()
            val count = if (duration > 0) ((duration + 359) / 360).coerceIn(1, 120) else 20
            for (index in segment..segment + 1) {
                if (index >= count || !window.needs(index, System.nanoTime() / 1_000_000)) continue
                val result = load(index + 1)
                ensureActive()
                result.onSuccess {
                    window.loaded(index, it)
                    items = window.merged(echoes)
                }.onFailure { window.failed(index, System.nanoTime() / 1_000_000) }
                if (positionMs() / 360_000 != segment.toLong()) break
            }
            delay(500)
        }
    }
}

@Composable
internal fun rememberPlaybackDanmaku(
    engine: PlayerEngine,
    bvid: String?,
    cid: Long,
    liveRoom: Long?,
    attempt: Int,
    enabled: Boolean,
    durationSec: Int,
): PlaybackDanmaku {
    val duration by rememberUpdatedState(durationSec)
    val state = remember(bvid, cid, liveRoom, if (liveRoom != null) attempt else 0) { PlaybackDanmaku() }
    LaunchedEffect(state, enabled, engine) {
        if (!enabled) return@LaunchedEffect
        if (liveRoom != null) {
            while (isActive) {
                state.collectLive(AppGraph.repo.liveDanmaku(liveRoom)) { engine.currentPosition / 1000.0 }
                delay(3_000)
            }
        } else if (cid > 0) {
            state.loadSegments(
                { engine.currentPosition },
                { (engine.duration / 1000).toInt().takeIf { it > 0 } ?: duration },
                { index -> AppGraph.repo.danmakuSegment(cid, index) },
            )
        }
    }
    return state
}
