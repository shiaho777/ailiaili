package app.ailiaili.core.network

import app.ailiaili.core.model.UrlHit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ShortLinkTest {
    private val source = UrlHit.ShortLink("https://b23.tv/start?p=2&t=6")

    @Test
    fun resolvesRelativeHopsAndPreservesTheSharedPartWhenTheDestinationOverridesTime() {
        val hops = mapOf(source.url to "/next", "https://b23.tv/next" to "//www.bilibili.com/video/BV1xx411c7mD?t=1.25")
        assertEquals(UrlHit.Video("BV1xx411c7mD", 2, 1_250), expandShortLink(source, hops::get))
    }

    @Test
    fun routesSupportedDestinationsWithoutFetchingTheDestinationPage() {
        val cases = mapOf(
            "https://live.bilibili.com/42" to UrlHit.Live(42),
            "https://space.bilibili.com/123" to UrlHit.Space(123),
            "https://m.bilibili.com/opus/1234" to UrlHit.Post("1234"),
            "https://search.bilibili.com/all?keyword=a+b" to UrlHit.Keyword("a b"),
        )
        for ((target, expected) in cases) {
            assertEquals(expected, expandShortLink(source) { assertEquals(source.url, it); target })
        }
    }

    @Test
    fun refusesMissingUnsupportedAndLoopingRedirects() {
        for (target in listOf(null, source.url, "https://www.bilibili.com/read/cv42", "https://example.com/video/BV1xx411c7mD")) {
            var requests = 0
            assertFailsWith<IllegalStateException> {
                expandShortLink(source) { requests++; target }
            }
            assertEquals(1, requests)
        }
    }
}
