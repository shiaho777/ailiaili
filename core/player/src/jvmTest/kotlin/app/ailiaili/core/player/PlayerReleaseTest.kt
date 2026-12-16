package app.ailiaili.core.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class PlayerReleaseTest {
    @Test
    fun abandonedAndForgottenPlayersDetachTheirHandlersImmediately() {
        repeat(100) { index ->
            val engine = PlayerEngine()
            val lifetime = PlayerLifetime(engine)
            engine.setMediaInfo("test", "")
            checkNotNull(DesktopMediaKeys.handler)
            if (index % 2 == 0) {
                lifetime.onAbandoned()
            } else {
                lifetime.onRemembered()
                lifetime.onForgotten()
            }
            assertNull(DesktopMediaKeys.handler)
            engine.release()
        }
    }

    @Test
    fun previousPlayerCannotClearNewPlayerMediaKeys() {
        val first = PlayerEngine()
        val second = PlayerEngine()
        var received = 0
        try {
            first.setMediaInfo("first", "")
            second.setMediaKeyNav { received = it }
            second.setMediaInfo("second", "")
            val active = checkNotNull(DesktopMediaKeys.handler)
            first.setMediaKeyNav(null)
            first.release()
            assertSame(active, DesktopMediaKeys.handler)
            active.onMediaKey(2)
            assertEquals(2, received)
        } finally {
            first.release()
            second.setMediaKeyNav(null)
            second.release()
        }
    }

    @Test
    fun releaseDropsNavigationAndRejectsLateRegistrations() {
        val player = PlayerEngine()
        var actions = 0
        try {
            player.setMediaKeyNav { actions++ }
            player.setMediaInfo("sample", "")
            val stale = checkNotNull(DesktopMediaKeys.handler)
            player.release()
            assertNull(DesktopMediaKeys.handler)
            player.setMediaKeyNav { actions++ }
            player.setMediaInfo("late", "")
            stale.onMediaKey(1)
            assertEquals(0, actions)
            assertNull(DesktopMediaKeys.handler)
        } finally {
            player.setMediaKeyNav(null)
            player.release()
        }
    }
}
