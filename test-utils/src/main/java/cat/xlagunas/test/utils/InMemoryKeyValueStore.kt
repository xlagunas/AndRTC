package cat.xlagunas.test.utils

import cat.xlagunas.core.persistence.KeyValueStore
import java.util.concurrent.ConcurrentHashMap

/** Thread-safe in-memory [KeyValueStore] for tests; behaves like the SharedPreferences one. */
class InMemoryKeyValueStore : KeyValueStore {
    private val values = ConcurrentHashMap<String, Any>()

    override fun getString(key: String): String? = values[key] as String?

    override fun putString(
        key: String,
        value: String,
    ) {
        values[key] = value
    }

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = values[key] as Long? ?: defaultValue

    override fun putLong(
        key: String,
        value: Long,
    ) {
        values[key] = value
    }

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean = values[key] as Boolean? ?: defaultValue

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        values[key] = value
    }

    override fun contains(key: String): Boolean = values.containsKey(key)

    override fun remove(key: String) {
        values.remove(key)
    }

    override fun clear() = values.clear()
}
