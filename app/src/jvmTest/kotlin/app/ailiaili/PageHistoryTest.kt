package app.ailiaili

import androidx.lifecycle.SavedStateHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageHistoryTest {
    @Test
    fun onlyRecentDetailStatesAreRetainedWithoutEvictingChannels() {
        val recent = arrayListOf<String>()
        val evicted = mutableListOf<String>()
        fun visit(dest: Dest) = trackRecentSection(recent, dest, evicted::add)
        repeat(100) {
            visit(Dest.Search("query-$it"))
            visit(Dest.Space(42))
            visit(Dest.Home)
            visit(Dest.Bangumi(10, "season"))
        }
        assertEquals(8, recent.size)
        assertEquals((0..93).map { encodeDestination(Dest.Search("query-$it")) }, evicted)
        assertEquals(8, recent.distinct().size)
    }

    @Test
    fun restoredPlayerOnlyStackCanReturnHome() {
        val shell = ShellViewModel(SavedStateHandle(mapOf("stack" to "play\tBV1")))
        assertTrue(playerOnTop(shell.stack))
        shell.pop()
        assertEquals(listOf<Dest>(Dest.Home), shell.stack)
    }

    @Test
    fun messagesIsAChannelAndChatReturnsToInbox() {
        val shell = ShellViewModel(SavedStateHandle())
        shell.channel(Dest.Messages)
        assertEquals(listOf<Dest>(Dest.Messages), shell.stack)
        assertTrue(shell.current.showsShellChrome())
        shell.push(Dest.Chat(42, "测试"))
        assertFalse(shell.current.showsShellChrome())
        shell.pop()
        assertEquals(Dest.Messages, shell.current)
    }

    @Test
    fun traversesChannelsAndNestedPagesInBothDirections() {
        val shell = ShellViewModel(SavedStateHandle())
        val region = Dest.RegionRank(1, "动画")
        val space = Dest.Space(42)
        shell.channel(Dest.Regions)
        shell.push(region)
        shell.push(space)
        shell.channel(Dest.Dynamic)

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
    fun switchingChannelsKeepsThePlayerLayerAlive() {
        val shell = ShellViewModel(SavedStateHandle())
        val play = Dest.Play("BV1")
        shell.push(play)
        shell.push(Dest.Space(7))
        shell.channel(Dest.Dynamic)

        assertEquals(Dest.Dynamic, shell.current)
        assertFalse(playerOnTop(shell.stack))
        assertEquals(play, playerLayers(shell.stack).second)
        shell.pop()
        assertEquals(play, shell.current)
        shell.pop()
        assertEquals(Dest.Home, shell.current)
        assertEquals(null, playerLayers(shell.stack).second)
        assertTrue(shell.movePage(1))
        assertEquals(play, shell.current)
        assertTrue(shell.movePage(1))
        assertEquals(Dest.Dynamic, shell.current)
    }

    @Test
    fun inPageBackKeepsForwardUntilOpeningANewPage() {
        val shell = ShellViewModel(SavedStateHandle())
        val post = Dest.DynamicPost("42")
        shell.channel(Dest.Dynamic)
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
