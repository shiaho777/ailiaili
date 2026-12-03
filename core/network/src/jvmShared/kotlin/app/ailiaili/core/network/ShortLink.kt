package app.ailiaili.core.network

import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import java.io.IOException
import java.net.URI

internal fun expandShortLink(source: UrlHit.ShortLink, redirect: (String) -> String?): UrlHit {
    require(UrlParser.parse(source.url) == source) { "短链接格式有误" }
    val visited = mutableSetOf<String>()
    var url = source.url
    repeat(4) {
        check(visited.add(url)) { "短链接跳转异常" }
        val location = try {
            redirect(url)
        } catch (e: IOException) {
            throw IOException("短链接请求失败，请检查网络后重试", e)
        } ?: error("短链接已失效或无法打开")
        val target = runCatching { URI(url).resolve(location) }.getOrNull()
            ?: error("短链接的目标地址无效")
        when (val hit = UrlParser.shortLinkTarget(target, source)) {
            is UrlHit.ShortLink -> url = hit.url
            null -> error("暂不支持打开此短链接指向的页面")
            else -> return hit
        }
    }
    error("短链接跳转次数过多")
}
