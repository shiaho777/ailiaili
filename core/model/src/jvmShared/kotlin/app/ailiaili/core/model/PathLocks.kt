package app.ailiaili.core.model

class PathLocks {
    private class Gate(var users: Int = 0)
    private val gates = mutableMapOf<String, Gate>()
    val size: Int get() = synchronized(gates) { gates.size }

    fun <T> withLock(path: String, action: () -> T): T {
        val gate = synchronized(gates) {
            gates.getOrPut(path) { Gate() }.also { it.users++ }
        }
        try {
            return synchronized(gate) { action() }
        } finally {
            synchronized(gates) {
                if (--gate.users == 0) gates.remove(path)
            }
        }
    }
}
