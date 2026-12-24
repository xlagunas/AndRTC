package cat.xlagunas.test.utils

/** Minimal thread-safe list; readers get a copy, so they can iterate while others write. */
internal class SynchronizedList<T> {
    private val monitor = createMonitor()
    private val items = mutableListOf<T>()

    fun add(item: T) = monitor.withLock { items.add(item) }

    fun addFirst(item: T) = monitor.withLock { items.add(0, item) }

    fun clear() = monitor.withLock { items.clear() }

    fun toList(): List<T> = monitor.withLock { items.toList() }
}
