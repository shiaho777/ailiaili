package app.ailiaili.core.data

import app.ailiaili.core.model.Session
import app.ailiaili.core.model.ioDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * 观看进度上报：起播过 3 秒就报一次，播放中每 15 秒，暂停和离开时补报。
 * 未登录或失败都忽略，不能挡住播放。
 */
class HistorySync internal constructor(
    private val repo: BiliRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
) {
    private data class Key(val owner: String, val aid: Long, val cid: Long)
    private data class Report(val key: Key, val bvid: String, val seconds: Long, val session: Session)

    private val pending = linkedMapOf<Key, Report>()
    private var running = false
    private var lastKey: Key? = null
    private var lastSeconds = 0L
    private var lastAt = 0L

    private fun active(session: Session): Boolean {
        val current = repo.session.value
        return current.accountKey == session.accountKey && current.sessData == session.sessData &&
            current.biliJct == session.biliJct
    }

    @Synchronized
    fun report(session: Session, aid: Long, cid: Long, bvid: String, seconds: Long, immediate: Boolean) {
        val key = Key(session.accountKey ?: return, aid, cid)
        if (aid <= 0 || cid <= 0 || seconds < 3 || !active(session)) return
        val now = System.nanoTime() / 1_000_000
        if (lastKey == key) {
            if (!immediate && (now - lastAt < 15_000 || kotlin.math.abs(seconds - lastSeconds) < 2)) return
            if (immediate && lastSeconds == seconds && now - lastAt < 1_000) return
        }
        lastKey = key
        lastSeconds = seconds
        lastAt = now
        pending[key] = Report(key, bvid, seconds, session)
        if (running) return
        running = true
        scope.launch { drain() }
    }

    @Synchronized
    private fun next(): Report? {
        val key = pending.keys.firstOrNull()
        if (key == null) {
            running = false
            return null
        }
        return pending.remove(key)
    }

    private suspend fun drain() {
        while (true) {
            val (key, bvid, seconds, session) = next() ?: return
            if (!active(session)) continue
            try {
                repo.reportHistory(key.aid, key.cid, seconds, session)
                if (bvid.isNotBlank() && active(session)) repo.heartbeat(bvid, key.cid, seconds, session)
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
            }
        }
    }
}
