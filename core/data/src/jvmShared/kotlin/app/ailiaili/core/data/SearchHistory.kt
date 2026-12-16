package app.ailiaili.core.data

import app.ailiaili.core.network.JSONArray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SearchHistory(private val file: AppFile) {
    private val _items = MutableStateFlow<List<String>>(emptyList())
    val items: StateFlow<List<String>> = _items

    fun load() {
        _items.value = runCatching {
            if (!file.exists()) return@runCatching emptyList()
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            }.distinctBy { it.lowercase() }.take(20)
        }.getOrDefault(emptyList())
    }

    fun add(keyword: String) {
        val word = keyword.trim()
        if (word.isEmpty()) return
        val next = (listOf(word) + _items.value.filterNot { it.equals(word, ignoreCase = true) }).take(20)
        commit(next)
    }

    fun remove(keyword: String) {
        removeAll(setOf(keyword))
    }

    fun clear() {
        commit(emptyList())
    }

    fun removeAll(words: Set<String>): Boolean {
        val keys = words.map { it.lowercase() }.toSet()
        return commit(items.value.filterNot { it.lowercase() in keys })
    }

    fun restore(previous: List<String>, removed: Set<String>): Boolean {
        val next = items.value.toMutableList()
        previous.forEachIndexed { index, word ->
            if (word in removed && next.none { it.equals(word, ignoreCase = true) }) {
                next.add(index.coerceAtMost(next.size), word)
            }
        }
        return commit(next.take(20))
    }

    private fun commit(next: List<String>): Boolean {
        if (_items.value == next) return true
        return runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            next.forEach { arr.put(it) }
            file.writeTextAtomic(arr.toString())
            _items.value = next
        }.isSuccess
    }
}
