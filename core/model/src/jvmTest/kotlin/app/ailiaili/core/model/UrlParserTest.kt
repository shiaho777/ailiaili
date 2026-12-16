package app.ailiaili.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class UrlParserTest {
    @Test
    fun decodesChineseKeywordsSpacesAndEncodedPlusSigns() {
        assertEquals(UrlHit.Keyword("猫 C++"), UrlParser.parse("https://search.bilibili.com/all?keyword=%E7%8C%AB+C%2B%2B"))
    }

    @Test
    fun momentLinksRoundTripAtSecondPrecision() {
        val bvid = "BV1xx411c7mD"
        assertEquals(UrlHit.Video(bvid, 3, 62_000), UrlParser.parse(videoMomentUrl(bvid, 3, 62_500)))
        assertEquals(UrlHit.Video(bvid, 1, 0), UrlParser.parse(videoMomentUrl(bvid, 1, 0)))
    }

    @Test
    fun retainsValidParametersInPastedTextAndIgnoresInvalidParameters() {
        val bvid = "BV1xx411c7mD"
        assertEquals(
            UrlHit.Video(bvid, 2, 12_345),
            UrlParser.parse("分享 https://www.bilibili.com/video/$bvid/?t=12.345&p=2#t=8 继续分享"),
        )
        assertEquals(UrlHit.Video(bvid), UrlParser.parse("https://www.bilibili.com/video/$bvid/?p=0&t=-10"))
        assertEquals(UrlHit.Video(bvid), UrlParser.parse(bvid))
        assertEquals(UrlHit.Video(UrlParser.avToBv(170001), 2, 15_000), UrlParser.parse("https://www.bilibili.com/video/av170001/?p=2&t=15"))
    }

    @Test
    fun extractsShortLinksFromShareTextAndKeepsDirectVideoIdsLocal() {
        val short = UrlHit.ShortLink("https://b23.tv/aB12")
        assertEquals(short, UrlParser.parse("【分享标题】https://b23.tv/aB12。"))
        assertEquals(short, UrlParser.parse("//B23.TV/aB12"))
        assertEquals(short, UrlParser.parse("b23.tv/aB12"))
        assertEquals(UrlHit.Video("BV1xx411c7mD", 2, 3_000), UrlParser.parse("https://b23.tv/BV1xx411c7mD?p=2&t=3"))
        for (text in listOf("b23.tv", "notb23.tv/aB12", "https://example.com/b23.tv/aB12", "b23.tv.example.com/aB12")) {
            assertEquals(UrlHit.Keyword(text), UrlParser.parse(text))
        }
    }
}
