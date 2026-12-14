package app.ailiaili.feature.player

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.*
import java.lang.reflect.Proxy
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class NewDownloadTest {
    private val id = "BV1xx411c7mD"
    private val base = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
        _, method, _ -> error(method.name)
    } as BiliRepository
    private val repo = object : BiliRepository by base {
        override suspend fun resolveShortLink(link: UrlHit.ShortLink): Result<UrlHit> =
            Result.success(UrlHit.Video(id, page = 2))

        override suspend fun video(bvid: String, refresh: Boolean) = Result.success(
            VideoDetail(bvid, 1, 101, "旅行", "", "作者", 1, "", "", 0, 0, 0, 0, 0, 0, 60,
                pages = listOf(VideoPage(101, 1, "早晨", 60), VideoPage(202, 2, "傍晚", 60))),
        )

        override suspend fun playAt(bvid: String, cid: Long, qn: Int, forceDash: Boolean) =
            Result.success(PlayInfo("", null, emptyList(), 60_000, emptyList(), qn))
    }

    @Test
    fun linksAndRecentPlaybackPointToTheExactPartBeforeEnqueue() = runBlocking {
        val regular = downloadTarget("https://www.bilibili.com/video/$id?p=2", repo, 64)
        assertEquals(202L, regular.cid)
        assertEquals(64, regular.info?.actualQn)
        assertEquals(202L, downloadTarget("https://b23.tv/abcD", repo, 80).cid)
        assertEquals(202L, downloadTarget(id, repo, 80, 202).cid)
        assertEquals(101L, downloadTarget("av170001", repo, 80).cid)
        assertEquals(80, downloadTarget(id, repo, 0).info?.actualQn)
    }

    @Test
    fun missingPartsAndNonVideoLinksAreRejected() = runBlocking {
        assertFailsWith<IllegalStateException> { downloadTarget("https://www.bilibili.com/video/$id?p=3", repo, 80) }
        assertFailsWith<IllegalStateException> { downloadTarget(id, repo, 80, 999) }
        assertFailsWith<IllegalArgumentException> { downloadTarget("https://live.bilibili.com/123", repo, 80) }
        Unit
    }
}
