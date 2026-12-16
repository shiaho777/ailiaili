package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

private class AccountStores : ViewModel() {
    private var retained: Owner? = null

    inner class Owner(val account: String?) : ViewModelStoreOwner, RememberObserver {
        override val viewModelStore = ViewModelStore()

        override fun onRemembered() {
            val previous = retained
            if (previous === this) return
            retained = this
            previous?.viewModelStore?.clear()
        }

        override fun onForgotten() = Unit

        override fun onAbandoned() {
            if (retained !== this) viewModelStore.clear()
        }
    }

    fun owner(account: String?) = retained?.takeIf { it.account == account } ?: Owner(account)

    override fun onCleared() {
        retained?.viewModelStore?.clear()
        retained = null
    }
}

@PublishedApi
internal val LocalAccountOwner = staticCompositionLocalOf<ViewModelStoreOwner> { error("Missing account owner") }

@Composable
fun AccountViewModels(account: String?, content: @Composable () -> Unit) {
    val stores = viewModel { AccountStores() }
    val owner = remember(stores, account) { stores.owner(account) }
    CompositionLocalProvider(LocalAccountOwner provides owner, content = content)
}

@Composable
inline fun <reified VM : ViewModel> accountViewModel(key: String, noinline create: () -> VM): VM =
    viewModel(viewModelStoreOwner = LocalAccountOwner.current, key = key) { create() }

internal class PageStores(private val capacity: Int = 8) : ViewModel() {
    private class Entry {
        val store = ViewModelStore()
        var users = 0
        var committed = false
    }

    private val active = mutableMapOf<String, Entry>()
    private val inactive = linkedMapOf<String, Entry>()

    fun acquire(page: String): ViewModelStoreOwner {
        val entry = active.getOrPut(page) { inactive.remove(page) ?: Entry() }
        entry.users++
        return object : ViewModelStoreOwner, RememberObserver {
            override val viewModelStore = entry.store
            override fun onRemembered() {
                entry.committed = true
            }

            override fun onAbandoned() = onForgotten()
            override fun onForgotten() {
                if (active[page] !== entry || --entry.users > 0) return
                active.remove(page)
                if (!entry.committed) {
                    entry.store.clear()
                    return
                }
                inactive[page] = entry
                if (inactive.size > capacity) inactive.remove(inactive.keys.first())?.store?.clear()
            }
        }
    }

    override fun onCleared() {
        val entries = active.values + inactive.values
        active.clear()
        inactive.clear()
        entries.forEach { it.store.clear() }
    }
}

@PublishedApi
@Composable
internal fun pageOwner(key: String): ViewModelStoreOwner {
    val pages = viewModel(viewModelStoreOwner = LocalAccountOwner.current) { PageStores() }
    return remember(pages, key) { pages.acquire(key) }
}

@Composable
inline fun <reified VM : ViewModel> pageViewModel(key: String, noinline create: () -> VM): VM =
    viewModel(viewModelStoreOwner = pageOwner(key), key = key) { create() }
