package app.ailiaili.core.data

import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject

class DynamicSeenStore(private val file: AppFile) {
    private val map = mutableMapOf<String, String>()
    private var dirty = false

    fun load() {
        map.clear()
        runCatching {
            if (!file.exists()) return@runCatching
            val o = JSONObject(file.readText())
            val keys = o.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val bvid = o.optString(key)
                if ('/' in key && bvid.isNotBlank()) map[key] = bvid
            }
        }
    }

    /** 某个 UP 上次看到的最新 bvid；没有基准时返回 null。 */
    fun seen(uid: Long, mid: Long): String? = map["$uid/$mid"]

    /** 只改内存，批量更新后调用 [flush] 落盘。 */
    fun put(uid: Long, mid: Long, bvid: String) {
        if (uid <= 0 || mid <= 0 || bvid.isBlank()) return
        val key = "$uid/$mid"
        if (map[key] == bvid) return
        map[key] = bvid
        dirty = true
    }

    private fun values(key: String): Set<String> = runCatching {
        val array = JSONArray(map[key] ?: "[]")
        buildSet {
            for (i in 0 until array.length()) add(array.optString(i))
        }
    }.getOrDefault(emptySet())

    fun readKeys(uid: Long) = values("read/$uid")

    fun stars(uid: Long) = values("stars/$uid").mapNotNull { it.toLongOrNull() }.toSet()

    @Synchronized
    fun update(uid: Long, read: Set<String>, stars: Set<Long>) {
        if (uid <= 0) return
        map["read/$uid"] = JSONArray().apply { read.forEach { put(it) } }.toString()
        map["stars/$uid"] = JSONArray().apply { stars.forEach { put(it.toString()) } }.toString()
        dirty = true
    }

    @Synchronized
    fun flush() {
        if (!dirty) return
        runCatching {
            file.parentFile?.mkdirs()
            val o = JSONObject()
            map.forEach { (key, bvid) -> o.put(key, bvid) }
            file.writeTextAtomic(o.toString(2))
            dirty = false
        }
    }
}
