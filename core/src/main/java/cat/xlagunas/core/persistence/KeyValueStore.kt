package cat.xlagunas.core.persistence

/**
 * Small synchronous key-value store for app preferences (auth token, current user, flags).
 * Platform-free so it can move to the shared KMP core: Android implements it with
 * [SharedPreferencesKeyValueStore]; iOS will implement it over `NSUserDefaults`.
 *
 * Reading a key stored with another type is undefined; every key keeps a single type.
 */
interface KeyValueStore {
    fun getString(key: String): String?

    fun putString(
        key: String,
        value: String,
    )

    fun getLong(
        key: String,
        defaultValue: Long,
    ): Long

    fun putLong(
        key: String,
        value: Long,
    )

    fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean

    fun putBoolean(
        key: String,
        value: Boolean,
    )

    operator fun contains(key: String): Boolean

    fun remove(key: String)

    /** Removes every key. */
    fun clear()
}
