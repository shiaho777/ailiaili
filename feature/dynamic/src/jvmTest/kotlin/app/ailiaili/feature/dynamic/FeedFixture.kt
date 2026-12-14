package app.ailiaili.feature.dynamic

import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.DynamicFeed
import app.ailiaili.core.model.DynamicPost
import app.ailiaili.core.model.FollowUser
import app.ailiaili.core.model.ItemPage
import app.ailiaili.core.model.Session
import app.ailiaili.core.model.VideoItem
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.MutableStateFlow

private val unsupported = Proxy.newProxyInstance(BiliRepository::class.java.classLoader, arrayOf(BiliRepository::class.java)) {
    _, method, _ -> error(method.name)
} as BiliRepository

internal class FeedFixture : BiliRepository by unsupported {
    override val session = MutableStateFlow(Session(sessData = "fixture", dedeUserId = "1"))
    val names = listOf("海岸放映室", "陈小光", "木工日记", "山野之间", "城市观察员", "小岛电台", "摄影手记", "野生咖啡师", "食物研究室")
    val authors = names.mapIndexed { i, name -> FollowUser(i + 1L, name, "") }
    val rows = (0..31).map { i ->
        val user = authors[i % authors.size]
        val time = System.currentTimeMillis() / 1000 - (i + 1) * 520
        val post = if (i % 3 == 1) DynamicPost("$i", i.toLong(), 11, "初冬的第一场日落", "整理照片时，又想起那天在桥上等光的半小时。你们喜欢哪一张？",
            emptyList(), 210, 36, 8) else null
        val video = if (post == null) VideoItem("BV$i", aid = 100L + i, title = when (i % 3) {
            0 -> "沿着海岸骑行 48 小时，去看冬天的海"
            else -> "把一块旧木板做成一盏阅读灯"
        }, pubdate = time, durationText = "12:38", author = user.name, ownerMid = user.mid, viewCount = 18200, danmakuCount = 206) else null
        DynamicEntry("$i", user.name, user.mid, "", time, video = video, post = post)
    }
    var head = DynamicFeed(rows, null, false)
    var more = DynamicFeed(emptyList(), null, false)
    var creator: suspend (Long) -> DynamicFeed = { mid -> DynamicFeed(rows.filter { it.authorMid == mid }, null, false) }
    var live = emptyList<VideoItem>()
    var failure = false
    val offsets = mutableListOf<String?>()
    override suspend fun followingLive() = Result.success(live)
    override suspend fun followings(mid: Long, page: Int) = Result.success(ItemPage(authors, false))
    override suspend fun dynamicFeed(offset: String?): Result<DynamicFeed> {
        offsets += offset
        if (failure) return Result.failure(IllegalStateException("timeout"))
        return Result.success(if (offset == null) head else more)
    }
    override suspend fun creatorFeed(mid: Long, offset: String?) = Result.success(creator(mid))
    override suspend fun spaceVideos(mid: Long, page: Int, order: String, keyword: String) =
        Result.success(ItemPage(rows.filter { it.authorMid == mid }.mapNotNull { it.video }, false))
}
