package app.ailiaili.core.data

import app.ailiaili.core.model.SavedAccount
import app.ailiaili.core.model.Session
import app.ailiaili.core.model.UserState
import app.ailiaili.core.network.BiliClient
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountLifecycleTest {
    private class Fixture(val dir: File) {
        fun file(name: String) = AppFile(dir.resolve(name).absolutePath)
        val session = SessionStore(file("session.json")).apply { load() }
        val accounts = AccountStore(file("accounts.json")).apply { load() }
        val repo = BiliRepositoryImpl(
            BiliClient({ session.current }, session::save), SettingsStore(file("settings.json")), session, accounts,
        )
    }

    private fun checkAccounts(test: suspend Fixture.() -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("account-lifecycle").toFile()
        try {
            val fixture = Fixture(dir)
            fixture.session.save(Session("s1", "c1", "1", buvid3 = "device"))
            fixture.accounts.upsert(SavedAccount("2", sessData = "s2", biliJct = "c2"))
            fixture.repo.rememberCurrentAccount().getOrThrow()
            fixture.test()
        } finally {
            dir.deleteRecursively()
        }
    }

    private suspend fun Fixture.blockWrites(name: String, action: suspend () -> Unit) {
        val target = dir.resolve(name)
        val saved = dir.resolve("$name.original")
        check(target.renameTo(saved))
        check(target.mkdir())
        target.resolve("busy").writeText("busy")
        try {
            action()
        } finally {
            check(target.deleteRecursively())
            check(saved.renameTo(target))
        }
    }

    @Test
    fun failedSessionWriteRestoresSavedSlotsAndAllowsRetry() = checkAccounts {
        val before = accounts.accounts.value
        val published = mutableListOf<List<SavedAccount>>()
        coroutineScope {
            val observer = launch(Dispatchers.Unconfined) { repo.accounts.collect { published += it } }
            try {
                blockWrites("session.json") {
                    assertTrue(repo.logout().isFailure)
                    assertTrue(repo.switchAccount("2").isFailure)
                    assertEquals("1", session.current.dedeUserId)
                    assertEquals(before, accounts.accounts.value)
                }
            } finally {
                observer.cancel()
            }
        }
        assertEquals(listOf(before), published)
        val restored = Fixture(dir)
        assertEquals(before, restored.accounts.accounts.value)
        assertEquals("1", restored.session.current.dedeUserId)
        restored.repo.removeAccount("1").getOrThrow()
        assertFalse(Fixture(dir).session.current.loggedIn)
        assertTrue(Fixture(dir).repo.switchAccount("1").isFailure)
    }

    @Test
    fun failedAccountWriteDoesNotPublishRemovalOrSwitch() = checkAccounts {
        val before = accounts.accounts.value
        blockWrites("accounts.json") {
            assertTrue(repo.logout().isFailure)
            assertTrue(repo.removeAccount("2").isFailure)
            assertTrue(repo.switchAccount("2").isFailure)
            assertEquals(before, accounts.accounts.value)
            assertEquals("1", session.current.dedeUserId)
        }
        assertEquals(before, Fixture(dir).accounts.accounts.value)
        assertEquals("1", Fixture(dir).session.current.dedeUserId)
    }

    @Test
    fun staleProfileCannotOverwriteNewAccount() = checkAccounts {
        repo.switchAccount("2").getOrThrow()
        repo.rememberCurrentAccount(UserState(true, 1, "old")).getOrThrow()
        assertEquals("", accounts.accounts.value.first().name)
        repo.rememberCurrentAccount(UserState(true, 2, "current")).getOrThrow()
        assertEquals("current", Fixture(dir).accounts.accounts.value.first().name)
    }

    @Test
    fun logoutRemovesOnlyCurrentSlotAcrossRestarts() = checkAccounts {
        repo.logout().getOrThrow()
        val restored = Fixture(dir)
        assertFalse(restored.session.current.loggedIn)
        assertEquals("device", restored.session.current.buvid3)
        assertEquals(listOf("2"), restored.accounts.accounts.value.map { it.uid })
        assertTrue(restored.repo.switchAccount("1").isFailure)
        restored.repo.switchAccount("2").getOrThrow()
        assertEquals("2", restored.session.current.dedeUserId)
    }

    @Test
    fun switchingThenRemovingInactiveSlotKeepsSession() = checkAccounts {
        repo.switchAccount("2").getOrThrow()
        repo.removeAccount("1").getOrThrow()
        val restored = Fixture(dir)
        assertEquals("2", restored.session.current.dedeUserId)
        assertEquals("device", restored.session.current.buvid3)
        assertEquals(listOf("2"), restored.accounts.accounts.value.map { it.uid })
    }
}
