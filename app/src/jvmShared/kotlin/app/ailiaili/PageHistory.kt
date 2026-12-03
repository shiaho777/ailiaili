package app.ailiaili

import androidx.compose.ui.Modifier

internal expect fun Modifier.pageMouseButtons(move: (Int) -> Unit): Modifier

internal class PageHistory {
    private val previous = ArrayDeque<List<Dest>>()
    private val next = ArrayDeque<List<Dest>>()

    fun enter(from: List<Dest>) {
        previous.remember(from)
        next.clear()
    }

    fun close(from: List<Dest>): List<Dest> {
        val parent = from.dropLast(1)
        val parentIndex = previous.indexOfLast { it == parent }
        if (parentIndex >= 0) {
            repeat(previous.size - parentIndex) { previous.removeLast() }
        } else {
            while (previous.lastOrNull()?.take(parent.size) == parent) previous.removeLast()
        }
        next.remember(from)
        return parent
    }

    fun back(from: List<Dest>): List<Dest>? {
        if (from.size > 1) return close(from)
        val target = previous.removeLastOrNull() ?: return null
        next.remember(from)
        return target
    }

    fun forward(from: List<Dest>): List<Dest>? {
        val target = next.removeLastOrNull() ?: return null
        previous.remember(from)
        return target
    }

    private fun ArrayDeque<List<Dest>>.remember(stack: List<Dest>) {
        if (size == 80) removeFirst()
        addLast(stack)
    }
}
