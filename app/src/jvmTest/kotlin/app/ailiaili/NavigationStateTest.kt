package app.ailiaili

import androidx.lifecycle.SavedStateHandle
import app.ailiaili.core.designsystem.StageMotion
import app.ailiaili.core.model.QueueItem
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationStateTest {
    @Test
    fun pageKeysStayDistinctAndStableAcrossPlaybackAndBack() {
        val search = Dest.Search("A\n1")
        val routes = listOf(Dest.Home, search, Dest.Play("BV1"), Dest.Space(7), search)
        val pages = shellPages(routes)
        assertEquals(listOf(Dest.Home, search, Dest.Space(7), search), pages.map { it.dest })
        assertEquals(pages.size, pages.map { it.key }.distinct().size)
        assertEquals(pages.dropLast(1), shellPages(routes.dropLast(1)))
        assertEquals(listOf(StageMotion.Channel, StageMotion.Vertical, StageMotion.Zoom, StageMotion.Vertical), pages.map { it.motion })
    }

    @Test
    fun separatorsInLabelsCannotCreateExtraPagesOrQueueItems() {
        val title = "A\rB\nC\tD|~%0A\\n"
        val saved = SavedStateHandle()
        val shell = ShellViewModel(saved)
        shell.push(Dest.Search(title))
        shell.push(Dest.Play("BV1", title = title, author = title, queue = listOf(
            QueueItem("BV1", 123, title, plannedStartMs = 0),
            QueueItem("BV2", 456, title, epId = 789, plannedStartMs = 6000),
        ), queueIndex = 1, startAtMs = 0, stopAfterQueue = true))
        assertEquals(shell.stack, ShellViewModel(saved).stack)
    }

    @Test
    fun legacyRoutesPreserveLiteralEscapesAndStartSemantics() {
        fun restore(line: String) = ShellViewModel(SavedStateHandle(mapOf("stack" to line))).current
        assertEquals(Dest.Play("BV1", cid = 2, title = "%0A"), restore("play\tBV1\t2\t0\t0\t0\t%0A"))
        val fields = "BV2\t1\t2\t100\t3\t4\t5\t6\t7\t8\t9\tname\towner\tcover\tface"
        val base = Dest.Play("BV2", 1, 2, "name", "cover", "owner", 3, 100, 4, 5, 6, 7, 8, "face", 9)
        assertEquals(base, restore("play2\t$fields"))
        assertEquals(base, restore("play3\t$fields\t0\t\t0\t0"))
        assertEquals(base.copy(startAtMs = 0), restore("play4\t$fields\t0\t\t0\t0"))
    }
}
