package app.ailiaili.core.network

import app.ailiaili.core.model.ContentKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchDecodeTest {
    @Test
    fun nullDataIsEmptySuccess() {
        val page = decodeSearchSuccess(ContentKind.Video, 1, null)
        assertFalse(page.blocked)
        assertEquals(0, page.items.size)
        assertFalse(page.hasMore)
    }

    @Test
    fun parsesBangumiAndStripsHtml() {
        val e = JSONObject("""{"season_id":123,"title":"<em class=\"keyword\">咒术</em>回战","cover":"//i0.hdslb.com/c.jpg","badge":"番剧","index_show":"更新至第2话","ep_size":24}""")
        val item = parseBangumiItem(e)!!
        assertEquals(123L, item.seasonId)
        assertEquals("咒术回战", item.title)
        assertTrue(item.cover.startsWith("https://"))
        assertEquals("更新至第2话", item.indexShow)
    }

    @Test
    fun mergeDedupesBySeasonId() {
        val a = parseBangumiItem(JSONObject("""{"season_id":1,"title":"A","cover":"x"}"""))!!
        val b = parseBangumiItem(JSONObject("""{"season_id":1,"title":"A2","cover":"y"}"""))!!
        val c = parseBangumiItem(JSONObject("""{"season_id":2,"title":"纪录片","cover":"z"}"""))!!
        val merged = mergeBangumi(listOf(a), listOf(b, c))
        assertEquals(listOf(1L, 2L), merged.map { it.seasonId })
    }

    @Test
    fun parsesUserSearch() {
        val data = JSONObject(
            """
            {"result":[{"mid":42,"uname":"<em>UP</em>主","upic":"//i0.hdslb.com/f.jpg","usign":"签名",
              "fans":1234,"videos":56,"level":6,"official_verify":{"type":0,"desc":"认证"}}],
             "numResults":1}
            """.trimIndent(),
        )
        val page = decodeSearchSuccess(ContentKind.User, 1, data)
        val user = page.userItems.single()
        assertEquals(42L, user.mid)
        assertEquals("UP主", user.name)
        assertEquals("签名", user.sign)
        assertEquals(1234L, user.fans)
        assertEquals(6, user.level)
        assertEquals("认证", user.official)
        assertTrue(user.face.startsWith("https://"))
    }

    @Test
    fun keepsPagingWhileEitherSeasonCatalogHasMore() {
        val kind = ContentKind.Bangumi
        val primary = JSONObject("""{"numResults":1,"result":[{"season_id":1}]}""")
        val films = (2L..21L).map { app.ailiaili.core.model.BangumiItem(it) }
        val first = decodeSearchSuccess(kind, 1, primary, films, extraHasMore = true)
        assertEquals(21, first.bangumiItems.size)
        assertTrue(first.hasMore)
        assertFalse(decodeSearchSuccess(kind, 2, null, films.takeLast(5)).hasMore)
        primary.put("numResults", 25)
        assertTrue(decodeSearchSuccess(kind, 1, primary).hasMore)
    }

    @Test
    fun documentaryOnlyLivesInFt() {
        val ft = parseBangumiItem(JSONObject("""{"season_id":9,"title":"人生一串","cover":"d","badge":"纪录片"}"""))!!
        val page = decodeSearchSuccess(ContentKind.Bangumi, 1, null, extraFt = listOf(ft))
        assertEquals(1, page.bangumiItems.size)
        assertEquals("人生一串", page.bangumiItems.single().title)
        assertFalse(page.hasMore)
    }
}
