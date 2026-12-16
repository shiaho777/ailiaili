package app.ailiaili.core.model

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed class UrlHit {
    data class Video(val bvid: String, val page: Int? = null, val positionMs: Long? = null) : UrlHit()
    data class Space(val mid: Long) : UrlHit()
    data class Live(val roomId: Long) : UrlHit()
    data class Post(val id: String) : UrlHit()
    data class ShortLink(val url: String) : UrlHit()
    data class Keyword(val word: String) : UrlHit()
}

/**
 * 搜索框里粘贴的 B 站链接：视频 BV / av、UP 空间、直播间、搜索词。
 * 算法常量和 av→bv 换算与网页端一致。
 */
object UrlParser {
    private const val BV_XOR = 23442827791579L
    private const val BV_MASK = 2251799813685247L
    private const val BV_MAX_AID = 1L shl 51
    private const val BV_ALPHABET = "FcwAPNKTMug3GV5Lj7EJnHpWsx4tb8haYeviqBz6rkCy12mUSDQX9RdoZf"
    private val BV_ENCODE_MAP = intArrayOf(8, 7, 0, 5, 1, 3, 2, 4, 6)

    private val shortLink = Regex(
        """(?<![A-Za-z0-9_./@:%=&?#-])(?:(?:https?:)?//)?b23\.tv/([A-Za-z0-9_-]+)/?(\?[A-Za-z0-9_%=&.+~:-]+)?(?![A-Za-z0-9_/%@-])""",
        RegexOption.IGNORE_CASE,
    )
    private val bvidExact = Regex("""^BV[0-9A-Za-z]{10}$""", RegexOption.IGNORE_CASE)
    private val bvidFind = Regex("""BV[0-9A-Za-z]{10}""")
    private val avExact = Regex("""^av(\d+)$""", RegexOption.IGNORE_CASE)
    private val avFind = Regex("""(?:^|/)av(\d+)""", RegexOption.IGNORE_CASE)
    private val spaceFind = Regex("""(?:space\.bilibili\.com/|/space/)(\d+)""")
    private val liveFind = Regex("""live\.bilibili\.com/(\d+)""")
    private val postFind = Regex("""(?<![A-Za-z0-9_.-])(?:t\.bilibili\.com/|(?:www\.|m\.)?bilibili\.com/opus/)(\d+)(?=[/?#\s]|$)""")
    private val keywordFind = Regex("""[?&]keyword=([^&]+)""")
    private val timestamp = Regex("""\d{1,10}(?:\.\d+)?""")

    fun avToBv(aid: Long): String {
        if (aid <= 0) return ""
        val body = CharArray(9)
        var tmp = (BV_MAX_AID or aid) xor BV_XOR
        for (i in BV_ENCODE_MAP.indices) {
            body[BV_ENCODE_MAP[i]] = BV_ALPHABET[(tmp % 58).toInt()]
            tmp /= 58
        }
        return "BV1" + body.concatToString()
    }

    fun bvToAv(bvid: String): Long {
        if (bvid.length < 12 || !bvid.startsWith("BV1")) return 0
        val body = bvid.substring(3)
        var tmp = 0L
        for (i in BV_ENCODE_MAP.lastIndex downTo 0) {
            val idx = BV_ALPHABET.indexOf(body[BV_ENCODE_MAP[i]])
            if (idx < 0) return 0
            tmp = tmp * 58 + idx
        }
        return (tmp and BV_MASK) xor BV_XOR
    }

    fun parse(raw: String): UrlHit {
        val text = raw.trim()
        if (text.isEmpty()) return UrlHit.Keyword("")
        if (bvidExact.matches(text)) return UrlHit.Video(normalizeBvid(text))
        avExact.matchEntire(text)?.let { m ->
            val bv = avToBv(m.groupValues[1].toLongOrNull() ?: 0)
            if (bv.isNotEmpty()) return UrlHit.Video(bv)
        }
        shortLink.find(text)?.let { match ->
            val (code, query) = match.destructured
            if (bvidExact.matches(code)) return video(normalizeBvid(code), query)
            avExact.matchEntire(code)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0 }?.let {
                return video(avToBv(it), query)
            }
            return UrlHit.ShortLink("https://b23.tv/$code$query")
        }
        val looksUrl = text.contains("://") ||
            text.startsWith("//") ||
            text.contains("bilibili.com", ignoreCase = true) ||
            text.contains("b23.tv", ignoreCase = true)
        if (!looksUrl) return UrlHit.Keyword(text)
        postFind.find(text)?.let { return UrlHit.Post(it.groupValues[1]) }
        bvidFind.find(text)?.let { return video(normalizeBvid(it.value), text.substring(it.range.last + 1)) }
        liveFind.find(text)?.groupValues?.get(1)?.toLongOrNull()?.let { return UrlHit.Live(it) }
        spaceFind.find(text)?.groupValues?.get(1)?.toLongOrNull()?.let { return UrlHit.Space(it) }
        avFind.find(text)?.let { m ->
            val bv = avToBv(m.groupValues[1].toLongOrNull() ?: 0)
            if (bv.isNotEmpty()) return video(bv, text.substring(m.range.last + 1))
        }
        keywordFind.find(text)?.let { m ->
            val word = runCatching {
                URLDecoder.decode(m.groupValues[1].replace('+', ' '), StandardCharsets.UTF_8.name())
            }.getOrDefault(m.groupValues[1])
            if (word.isNotBlank()) return UrlHit.Keyword(word)
        }
        return UrlHit.Keyword(text)
    }

    fun shortLinkTarget(target: URI, source: UrlHit.ShortLink): UrlHit? {
        if (target.scheme !in setOf("http", "https") || target.userInfo != null || target.port != -1) return null
        val host = target.host?.lowercase() ?: return null
        val path = target.rawPath.orEmpty()
        val url = "https://$host$path" + (target.rawQuery?.let { "?$it" } ?: "")
        val hit = when {
            host == "b23.tv" && shortLink.matches(url) -> parse(url)
            host == "search.bilibili.com" -> {
                val keyword = parse(url) as? UrlHit.Keyword
                return keyword?.takeIf { it.word != url && it.word.isNotBlank() }
            }
            host == "bilibili.com" || host.endsWith(".bilibili.com") -> parse("https://$host$path")
            else -> return null
        }
        if (hit !is UrlHit.Video) return hit.takeUnless { it is UrlHit.Keyword }
        val destination = video(hit.bvid, url)
        val shared = video(hit.bvid, source.url)
        return destination.copy(
            page = destination.page ?: shared.page,
            positionMs = destination.positionMs ?: shared.positionMs,
        )
    }

    private fun normalizeBvid(bvid: String): String =
        if (bvid.length >= 2) "BV" + bvid.substring(2) else bvid

    private fun video(bvid: String, suffix: String): UrlHit.Video {
        val query = suffix.takeWhile { !it.isWhitespace() && it !in "<>)]】）" }
            .substringBefore('#').substringAfter('?', "").split('&')
        val page = query.firstOrNull { it.startsWith("p=") }?.substring(2)
            ?.toIntOrNull()?.takeIf { it > 0 }
        val position = query.firstOrNull { it.startsWith("t=") }?.substring(2)
            ?.takeIf(timestamp::matches)?.toBigDecimalOrNull()?.movePointRight(3)?.toLong()
        return UrlHit.Video(bvid, page, position)
    }
}

fun videoMomentUrl(bvid: String, page: Int, positionMs: Long): String =
    "https://www.bilibili.com/video/$bvid/?p=${page.coerceAtLeast(1)}&t=${positionMs.coerceAtLeast(0) / 1_000}"
