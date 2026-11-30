package app.ailiaili

import androidx.lifecycle.SavedStateHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageHistoryTest {
    @Test
    fun traversesTabsAndNestedPagesInBothDirections() {
        val shell = ShellViewModel(SavedStateHandle())
        val region = Dest.RegionRank(1, "动画")
        val space = Dest.Space(42)
        shell.tab(Dest.Regions)
        shell.push(region)
        shell.push(space)
        shell.tab(Dest.Dynamic)

        for (expected in listOf(space, region, Dest.Regions, Dest.Home)) {
            assertTrue(shell.movePage(-1))
            assertEquals(expected, shell.current)
        }
        assertFalse(shell.movePage(-1))

        for (expected in listOf(Dest.Regions, region, space, Dest.Dynamic)) {
            assertTrue(shell.movePage(1))
            assertEquals(expected, shell.current)
        }
        assertFalse(shell.movePage(1))
    }

    @Test
    fun inPageBackKeepsForwardUntilOpeningANewPage() {
        val shell = ShellViewModel(SavedStateHandle())
        val post = Dest.DynamicPost("42")
        shell.tab(Dest.Dynamic)
        shell.push(post)
        shell.pop()
        assertEquals(Dest.Dynamic, shell.current)
        assertTrue(shell.movePage(1))
        assertEquals(post, shell.current)
        assertTrue(shell.movePage(-1))

        shell.push(Dest.Space(42))
        assertFalse(shell.movePage(1))
        assertTrue(shell.movePage(-1))
        assertEquals(Dest.Dynamic, shell.current)
    }

    @Test
    fun restoredDetailsCanStillCloseAndReopen() {
        val shell = ShellViewModel(SavedStateHandle(mapOf("stack" to "home\nspace\t7\ndynpost\t32")))
        assertTrue(shell.movePage(-1))
        assertEquals(Dest.Space(7), shell.current)
        assertTrue(shell.movePage(-1))
        assertEquals(Dest.Home, shell.current)
        assertTrue(shell.movePage(1))
        assertTrue(shell.movePage(1))
        assertEquals(Dest.DynamicPost("32"), shell.current)
    }

    @Test
    fun switchingVideoWithinThePlayerDoesNotCreateAPageHistoryStep() {
        val shell = ShellViewModel(SavedStateHandle())
        val first = Dest.Play("BV1")
        val second = Dest.Play("BV2")
        for (entry in listOf(first, second)) {
            shell.push(entry)
            shell.recordPlayback(entry, entry)
        }
        assertTrue(shell.movePlayback(second, -1))
        shell.recordPlayback(first, first)
        assertTrue(shell.movePage(-1))
        assertEquals(Dest.Home, shell.current)
        assertFalse(shell.movePage(-1))
        assertTrue(shell.movePage(1))
        assertEquals(first, shell.current)
        assertFalse(shell.movePage(1))
    }
}
