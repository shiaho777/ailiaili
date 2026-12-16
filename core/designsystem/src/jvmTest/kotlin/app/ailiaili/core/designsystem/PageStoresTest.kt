package app.ailiaili.core.designsystem

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.isActive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PageStoresTest {
    private class Tracked(val id: String, val cleared: MutableList<String>) : ViewModel() {
        override fun onCleared() {
            cleared += id
        }
    }

    @Test
    fun abandonedPagesDoNotOccupyTheCacheOrEvictVisitedPages() {
        val pages = PageStores(capacity = 1)
        val visited = pages.acquire("visited")
        (visited as RememberObserver).onRemembered()
        visited.onForgotten()
        val abandoned = pages.acquire("abandoned")
        (abandoned as RememberObserver).onAbandoned()
        val restored = pages.acquire("visited")
        assertSame(visited.viewModelStore, restored.viewModelStore)
        val retried = pages.acquire("abandoned")
        assertNotSame(abandoned.viewModelStore, retried.viewModelStore)
        (retried as RememberObserver).onAbandoned()
        (restored as RememberObserver).onAbandoned()
    }

    @Test
    fun activePagesSurviveChurnAndHostDestructionReleasesAllStores() = runComposeUiTest {
        val host = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        val cleared = mutableListOf<String>()
        val created = mutableListOf<String>()
        val selected = mutableStateOf(0)
        val account = mutableStateOf("a")
        setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides host) {
                AccountViewModels(account.value) {
                    pageViewModel("visible") { Tracked("visible", cleared) }
                    val key = "search-${selected.value}"
                    val id = "${account.value}:$key"
                    pageViewModel(key) {
                        created += id
                        Tracked(id, cleared)
                    }
                }
            }
        }
        for (index in 1..100) runOnIdle { selected.value = index }
        runOnIdle {
            assertEquals(101, created.size)
            assertEquals(92, cleared.size)
            assertTrue("visible" !in cleared)
            selected.value = 99
        }
        runOnIdle {
            assertEquals(101, created.size)
            account.value = "b"
        }
        runOnIdle {
            assertEquals("b:search-99", created.last())
            assertEquals(102, cleared.size)
            host.viewModelStore.clear()
            assertEquals(104, cleared.size)
            assertTrue("visible" in cleared)
        }
    }

    @Test
    fun switchingAccountsCancelsOldModelsEvenWhenTheirPagesAreNotVisible() = runComposeUiTest {
        val host = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        val account = mutableStateOf<String?>("first")
        val visible = mutableStateOf(true)
        val models = mutableListOf<Tracked>()
        val cleared = mutableListOf<String>()
        setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides host) {
                AccountViewModels(account.value) {
                    if (visible.value) {
                        accountViewModel("inbox") { Tracked("inbox", cleared).also(models::add) }
                        pageViewModel("chat") { Tracked("chat", cleared).also(models::add) }
                    }
                }
            }
        }
        runOnIdle { visible.value = false }
        runOnIdle { visible.value = true }
        runOnIdle {
            assertEquals(2, models.size)
            assertTrue(models.all { it.viewModelScope.isActive })
            visible.value = false
        }
        runOnIdle { account.value = null }
        runOnIdle {
            assertEquals(2, cleared.size)
            models.forEach { assertFalse(it.viewModelScope.isActive) }
            account.value = "first"
            visible.value = true
        }
        runOnIdle {
            assertEquals(4, models.size)
            host.viewModelStore.clear()
            assertEquals(4, cleared.size)
        }
    }
}
