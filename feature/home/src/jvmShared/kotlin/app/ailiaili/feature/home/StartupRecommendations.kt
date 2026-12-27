package app.ailiaili.feature.home

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.RecommendSource
import app.ailiaili.core.model.StartupPage
import app.ailiaili.core.model.VideoItem
import app.ailiaili.core.model.ioDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import java.util.concurrent.atomic.AtomicReference

object StartupRecommendations {
    private class Request(
        val repo: BiliRepository,
        val account: String?,
        val source: RecommendSource,
        val started: Long,
        val result: Deferred<Result<List<VideoItem>>>,
    ) {
        fun matches(current: BiliRepository) = current === repo && current.session.value.accountKey == account &&
            current.settings.value.recommendSource == source && System.nanoTime() - started < 30_000_000_000L
    }

    private val pending = AtomicReference<Request?>()

    fun start(repo: BiliRepository) {
        val settings = repo.settings.value
        if (!settings.disclaimerAccepted || settings.appearance.replayGuide || settings.startupPage != StartupPage.Home) return
        val request = Request(repo, repo.session.value.accountKey, settings.recommendSource, System.nanoTime(),
            CoroutineScope(ioDispatcher).async { repo.recommend() })
        pending.getAndSet(request)?.result?.cancel()
    }

    internal suspend fun take(repo: BiliRepository): Result<List<VideoItem>>? {
        val request = pending.getAndSet(null) ?: return null
        if (!request.matches(repo)) {
            request.result.cancel()
            return null
        }
        return request.result.await().takeIf { it.isSuccess && request.matches(repo) }
    }
}
