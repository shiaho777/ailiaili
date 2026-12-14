package app.ailiaili.core.network

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoDetailDecodeTest {
    @Test
    fun distinguishesMissingStatisticsFromReportedZeroes() {
        val data = JSONObject("""{"stat":{"view":0,"like":0,"coin":0,"favorite":0,"reply":0,"danmaku":0,"share":0}}""")
        assertEquals(true, parseDetail("BVfirst", data).hasFullStats)
        assertEquals(false, parseDetail("BVfirst", JSONObject("""{"stat":{"view":100}}""")).hasFullStats)
        assertEquals(false, parseDetail("BVfirst", JSONObject()).hasFullStats)
    }

    @Test
    fun readsEachCollectionEpisodeCoverFromItsArchive() {
        val data = JSONObject(
            """
            {
              "pic": "//i0.hdslb.com/current.jpg",
              "ugc_season": {
                "title": "合集",
                "cover": "//i0.hdslb.com/collection.jpg",
                "sections": [{
                  "title": "正片",
                  "episodes": [
                    {"bvid": "BV1first", "cid": 11, "title": "第一集", "arc": {"pic": "http://i0.hdslb.com/first.jpg"}},
                    {"bvid": "BV1second", "cid": 12, "title": "第二集", "arc": {"pic": "//i0.hdslb.com/second.jpg"}}
                  ]
                }]
              }
            }
            """.trimIndent(),
        )

        val episodes = parseDetail("BV1first", data).episodes

        assertEquals(
            listOf("https://i0.hdslb.com/first.jpg", "https://i0.hdslb.com/second.jpg"),
            episodes.map { it.cover },
        )
    }

    @Test
    fun keepsCoversProvidedDirectlyByTheEpisode() {
        val data = JSONObject(
            """
            {
              "ugc_season": {
                "sections": [{
                  "episodes": [
                    {"bvid": "BV1first", "arc_cover": "//i0.hdslb.com/first.jpg"},
                    {"bvid": "BV1second", "cover": "https://i0.hdslb.com/second.jpg"}
                  ]
                }]
              }
            }
            """.trimIndent(),
        )

        assertEquals(
            listOf("https://i0.hdslb.com/first.jpg", "https://i0.hdslb.com/second.jpg"),
            parseDetail("BV1first", data).episodes.map { it.cover },
        )
    }
}
