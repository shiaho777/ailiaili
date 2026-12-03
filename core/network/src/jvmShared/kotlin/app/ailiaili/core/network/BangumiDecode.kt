package app.ailiaili.core.network

import app.ailiaili.core.model.BangumiDetail
import app.ailiaili.core.model.BangumiEpisode
import app.ailiaili.core.model.normalizeUrl

fun parseBangumiEpisode(e: JSONObject): BangumiEpisode? {
    val bvid = e.str("bvid")
    if (bvid.isBlank()) return null
    val durationMs = e.dbl("duration")
    return BangumiEpisode(
        epId = e.lng("ep_id").takeIf { it > 0 } ?: e.lng("id"),
        bvid = bvid,
        cid = e.lng("cid"),
        title = e.str("title"),
        longTitle = e.str("long_title"),
        cover = normalizeUrl(e.str("cover")),
        durationSec = kotlin.math.round(durationMs / 1000.0).toInt(),
        aid = e.lng("aid"),
    )
}

fun parseBangumiDetail(seasonId: Long, result: JSONObject): BangumiDetail = BangumiDetail(
    seasonId = seasonId,
    title = result.str("title"),
    cover = normalizeUrl(result.str("cover")),
    evaluate = result.str("evaluate"),
    episodes = result.arr("episodes")?.objects().orEmpty().mapNotNull(::parseBangumiEpisode)
        .distinctBy { Triple(it.epId, it.bvid, it.cid) },
    latestEpisodeId = result.obj("new_ep")?.lng("id") ?: 0,
    followed = when (result.obj("user_status")?.str("follow")) {
        "1", "true" -> true
        "0", "false" -> false
        else -> null
    },
    followType = if (result.int("type") in setOf(0, 1, 4)) 1 else 2,
)
