package app.ailiaili

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue

internal class PlaybackHistory {
    private data class Traversal(val route: Dest, val index: Int)

    private var entries by mutableStateOf<List<Dest>>(emptyList())
    private var cursor by mutableIntStateOf(-1)
    private var currentRoute by mutableStateOf<Dest?>(null, referentialEqualityPolicy())
    private var traversal by mutableStateOf<Traversal?>(null, referentialEqualityPolicy())

    fun record(route: Dest, played: Dest) {
        val index = traversal?.takeIf { it.route === route }?.index
            ?: cursor.takeIf { entries.getOrNull(it)?.sameMedia(played) == true }
        if (index == null) {
            entries = entries.take(cursor + 1) + played
            cursor = entries.lastIndex
        } else {
            entries = entries.toMutableList().also { it[index] = played }
            cursor = index
        }
        currentRoute = route
        traversal = null
    }

    fun canMove(route: Dest, direction: Int): Boolean = targetIndex(route, direction) in entries.indices

    fun move(route: Dest, direction: Int): Dest? {
        val index = targetIndex(route, direction)
        val target = entries.getOrNull(index) ?: return null
        traversal = Traversal(target, index)
        return target
    }

    private fun targetIndex(route: Dest, direction: Int): Int {
        val pending = traversal?.takeIf { it.route === route }
        return when {
            pending != null -> pending.index + direction
            route === currentRoute || entries.getOrNull(cursor)?.sameMedia(route) == true -> cursor + direction
            direction < 0 -> cursor
            else -> -1
        }
    }
}

private fun Dest.sameMedia(other: Dest): Boolean = when (this) {
    is Dest.Play -> other is Dest.Play && bvid == other.bvid && epId == other.epId
    is Dest.Live -> other is Dest.Live && roomId == other.roomId
    is Dest.Local -> other is Dest.Local && bvid == other.bvid
    else -> false
}
