package cat.xlagunas.conference.ui

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A list the fakes write from any thread; reading it iterates over a snapshot. */
class RecordedList<T> : AbstractList<T>() {
    private val items = MutableStateFlow(emptyList<T>())

    override val size: Int
        get() = items.value.size

    override fun get(index: Int): T = items.value[index]

    override fun iterator(): Iterator<T> = items.value.iterator()

    operator fun plusAssign(item: T) = items.update { it + item }

    operator fun minusAssign(item: T) = items.update { it - item }
}

/** The few map operations the fakes need, from any thread. */
class ThreadSafeMap<K, V : Any> {
    private val lock = SynchronizedObject()
    private val items = mutableMapOf<K, V>()

    operator fun set(
        key: K,
        value: V,
    ) = synchronized(lock) { items[key] = value }

    fun getValue(key: K): V = synchronized(lock) { items.getValue(key) }

    fun getOrPut(
        key: K,
        create: () -> V,
    ): V = synchronized(lock) { items.getOrPut(key, create) }

    fun remove(key: K): V? = synchronized(lock) { items.remove(key) }
}
