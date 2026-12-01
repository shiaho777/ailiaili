package app.ailiaili.core.player

import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledThreadPoolExecutor

internal class LatestPlaybackCommand<T : Any>(
    private val executor: ScheduledThreadPoolExecutor,
    private val apply: (T) -> Unit,
) {
    private class Request<T>(val value: T)

    @Volatile private var request: Request<T>? = null
    private var task: Future<*>? = null
    val latest: T? get() = request?.value

    @Synchronized
    fun submit(value: T) {
        val next = Request(value)
        request = next
        task?.cancel(false)
        task = try {
            executor.submit {
                try {
                    if (request === next) apply(value)
                } finally {
                    clear(next)
                }
            }
        } catch (_: RejectedExecutionException) {
            request = null
            null
        }
    }

    @Synchronized
    private fun clear(completed: Request<T>) {
        if (request === completed) {
            request = null
            task = null
        }
    }
}
