package app.ailiaili.core.data

import app.ailiaili.core.model.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import app.ailiaili.core.network.JSONArray
import app.ailiaili.core.network.JSONObject

class SessionStore(private val file: AppFile) {
    private val _session = MutableStateFlow(Session())
    val session: StateFlow<Session> = _session
    var current: Session
        get() = _session.value
        private set(value) {
            _session.value = value
        }

    fun load() {
        current = runCatching {
            if (!file.exists()) return@runCatching Session()
            val o = JSONObject(file.readText())
            Session(
                sessData = o.optString("sessData").ifBlank { null },
                biliJct = o.optString("biliJct").ifBlank { null },
                dedeUserId = o.optString("dedeUserId").ifBlank { null },
                dedeUserIdCkMd5 = o.optString("dedeUserIdCkMd5").ifBlank { null },
                buvid3 = o.optString("buvid3").ifBlank { null },
                buvid4 = o.optString("buvid4").ifBlank { null },
                bNut = o.optString("bNut").ifBlank { null },
            )
        }.getOrDefault(Session())
    }

    fun save(session: Session) {
        file.parentFile?.mkdirs()
        val o = JSONObject()
            .put("sessData", session.sessData)
            .put("biliJct", session.biliJct)
            .put("dedeUserId", session.dedeUserId)
            .put("dedeUserIdCkMd5", session.dedeUserIdCkMd5)
            .put("buvid3", session.buvid3)
            .put("buvid4", session.buvid4)
            .put("bNut", session.bNut)
        file.writeTextAtomic(o.toString(2))
        current = session
    }
}

/**
 * 多账号槽位存储（accounts.json，与 session.json 同目录同规格）。
 * 只存身份 cookie 与展示信息；最多 8 个，按 uid 去重，新登录的排最前。
 * 设备指纹不随账号走：切换时保留当前 Session 的 buvid/bNut。
 */
class AccountStore(private val file: AppFile) {
    private val _accounts = MutableStateFlow<List<app.ailiaili.core.model.SavedAccount>>(emptyList())
    val accounts: StateFlow<List<app.ailiaili.core.model.SavedAccount>> = _accounts

    fun load() {
        _accounts.value = runCatching {
            if (!file.exists()) return@runCatching emptyList()
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uid = o.optString("uid")
                    val sess = o.optString("sessData")
                    val jct = o.optString("biliJct")
                    if (uid.isBlank() || sess.isBlank() || jct.isBlank()) continue
                    add(
                        app.ailiaili.core.model.SavedAccount(
                            uid = uid,
                            name = o.optString("name"),
                            face = o.optString("face"),
                            sessData = sess,
                            biliJct = jct,
                            dedeUserIdCkMd5 = o.optString("ckMd5").ifBlank { null },
                        ),
                    )
                    if (size >= MAX_ACCOUNTS) break
                }
            }.distinctBy { it.uid }
        }.getOrDefault(emptyList())
    }

    internal fun commit(next: List<app.ailiaili.core.model.SavedAccount>, saveSession: () -> Unit = {}) {
        val previous = _accounts.value
        if (previous == next) return saveSession()
        persist(next)
        try {
            saveSession()
        } catch (failure: Exception) {
            runCatching { persist(previous) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
        _accounts.value = next
    }

    private fun persist(next: List<app.ailiaili.core.model.SavedAccount>) {
        file.parentFile?.mkdirs()
        val arr = JSONArray()
        next.forEach { a ->
            arr.put(
                JSONObject()
                    .put("uid", a.uid)
                    .put("name", a.name)
                    .put("face", a.face)
                    .put("sessData", a.sessData)
                    .put("biliJct", a.biliJct)
                    .put("ckMd5", a.dedeUserIdCkMd5),
            )
        }
        file.writeTextAtomic(arr.toString())
    }

    /** 登录成功/切换后归档：同 uid 覆盖并置顶。 */
    fun upsert(account: app.ailiaili.core.model.SavedAccount) {
        if (account.uid.isBlank() || account.sessData.isBlank() || account.biliJct.isBlank()) return
        commit((listOf(account) + _accounts.value.filterNot { it.uid == account.uid }).take(MAX_ACCOUNTS))
    }

    /** 补齐展示信息（昵称/头像），不动凭据。 */
    fun updateProfile(uid: String, name: String, face: String) {
        val list = _accounts.value
        val idx = list.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val old = list[idx]
        if (old.name == name && old.face == face) return
        commit(list.toMutableList().also { it[idx] = old.copy(name = name, face = face) })
    }

    fun remove(uid: String) {
        commit(_accounts.value.filterNot { it.uid == uid })
    }

    companion object {
        const val MAX_ACCOUNTS = 8
    }
}

fun appFiles(): AppFile = appStorageDir()
