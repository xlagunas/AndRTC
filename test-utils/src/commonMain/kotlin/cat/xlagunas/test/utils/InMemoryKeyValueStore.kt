package cat.xlagunas.test.utils

import cat.xlagunas.core.persistence.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Thread-safe in-memory [KeyValueStore] for tests; behaves like the real ones. */
class InMemoryKeyValueStore : KeyValueStore {
    private val values = MutableStateFlow(emptyMap<String, Any>())

    override fun getString(key: String): String? = values.value[key] as String?

    override fun putString(
        key: String,
        value: String,
    ) {
        values.update { it + (key to value) }
    }

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = values.value[key] as Long? ?: defaultValue

    override fun putLong(
        key: String,
        value: Long,
    ) {
        values.update { it + (key to value) }
    }

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean = values.value[key] as Boolean? ?: defaultValue

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        values.update { it + (key to value) }
    }

    override fun contains(key: String): Boolean = key in values.value

    override fun remove(key: String) {
        values.update { it - key }
    }

    override fun clear() {
        values.value = emptyMap()
    }
}
