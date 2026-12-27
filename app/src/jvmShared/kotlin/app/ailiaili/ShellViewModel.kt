package app.ailiaili

import app.ailiaili.core.designsystem.StageMotion
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import app.ailiaili.core.data.isDesktopHost
import app.ailiaili.core.model.StartupPage

enum class NavKind { Push, Pop, Tab }

class ShellViewModel(private val saved: SavedStateHandle, startup: StartupPage = StartupPage.Home) : ViewModel() {
    private val playbackHistory = PlaybackHistory()
    private val pageHistory = if (isDesktopHost()) PageHistory() else null
    var stack by mutableStateOf(saved.get<String>(KEY)?.let(::decodeStack) ?: listOf(when (startup) {
        StartupPage.Home -> Dest.Home
        StartupPage.Regions -> Dest.Regions
        StartupPage.Dynamic -> Dest.Dynamic
        StartupPage.Mine -> Dest.Mine
    }))
        private set
    var kind by mutableStateOf(NavKind.Tab)
        private set

    val current: Dest get() = stack.last()

    fun channel(dest: Dest) {
        val players = stack.filter { it.isPlayerLayer() }
        val target = if (players.isEmpty()) listOf(dest) else listOf(stack.first()) + players + dest
        enterPage(target, NavKind.Tab)
    }

    fun push(dest: Dest) {
        enterPage(stack + dest, NavKind.Push)
    }

    fun pop() {
        if (stack.size <= 1) return
        showPage(pageHistory?.close(stack) ?: stack.dropLast(1), NavKind.Pop)
    }

    internal fun movePage(direction: Int): Boolean {
        val history = pageHistory ?: return false
        val target = (if (direction < 0) history.back(stack) else history.forward(stack)) ?: return false
        showPage(target, if (direction < 0) NavKind.Pop else NavKind.Push)
        return true
    }

    private fun enterPage(target: List<Dest>, kind: NavKind) {
        if (target == stack) return
        pageHistory?.enter(stack)
        showPage(target, kind)
    }

    private fun showPage(target: List<Dest>, kind: NavKind) {
        this.kind = kind
        stack = target
        persist()
    }

    internal fun recordPlayback(route: Dest, played: Dest) {
        if (stack.lastOrNull { it.isPlayerLayer() } === route) playbackHistory.record(route, played)
    }

    internal fun canMovePlayback(route: Dest, direction: Int): Boolean =
        current === route && route.isPlayerLayer() && playbackHistory.canMove(route, direction)

    internal fun movePlayback(route: Dest, direction: Int): Boolean {
        if (!canMovePlayback(route, direction)) return false
        val target = playbackHistory.move(route, direction) ?: return false
        kind = NavKind.Tab
        stack = stack.dropLastWhile { it.isPlayerLayer() } + target
        persist()
        return true
    }

    private fun persist() {
        saved[KEY] = encodeStack(stack)
    }

    private companion object {
        const val KEY = "stack"
    }
}

internal fun Dest.isChannel(): Boolean = this in axisDests

internal fun Dest.showsShellChrome(): Boolean = isChannel()

internal val axisDests: List<Dest> = listOf(
    Dest.Home,
    Dest.Regions,
    Dest.Dynamic,
    Dest.Messages,
    Dest.WatchLater,
    Dest.History,
    Dest.Cache,
    Dest.Favorites,
    Dest.Mine,
    Dest.Settings,
)

internal fun axisSelection(base: Dest): Int = axisDests.indexOf(base).takeIf { it >= 0 } ?: axisDests.indexOf(Dest.Home)

internal fun Dest.isPlayerLayer(): Boolean =
    this is Dest.Play || this is Dest.Live || this is Dest.Local

internal fun composeOverlayLayer(overlay: Dest?, held: Dest?): Boolean =
    overlay != null || held != null

internal fun playerLayers(stack: List<Dest>): Pair<Dest, Dest?> {
    val top = stack.lastOrNull() ?: Dest.Home
    val player = stack.lastOrNull { it.isPlayerLayer() } ?: return top to null
    if (!top.isPlayerLayer()) return top to player
    val base = stack.lastOrNull { !it.isPlayerLayer() } ?: Dest.Home
    return base to player
}

internal fun playerOnTop(stack: List<Dest>): Boolean = stack.lastOrNull()?.isPlayerLayer() == true

internal data class ShellPage(val dest: Dest, val key: String, val motion: StageMotion)

internal fun shellPages(stack: List<Dest>): List<ShellPage> {
    val occurrences = mutableMapOf<String, Int>()
    return stack.filterNot { it.isPlayerLayer() }.ifEmpty { listOf(Dest.Home) }.map { dest ->
        val name = encodeDestination(dest)
        val occurrence = occurrences.getOrDefault(name, 0)
        occurrences[name] = occurrence + 1
        val motion = when {
            dest.isChannel() -> StageMotion.Channel
            dest is Dest.Search || dest == Dest.Login -> StageMotion.Vertical
            dest is Dest.Space || dest is Dest.Bangumi -> StageMotion.Zoom
            else -> StageMotion.Detail
        }
        ShellPage(dest, if (occurrence == 0) name else "$name\n$occurrence", motion)
    }
}
