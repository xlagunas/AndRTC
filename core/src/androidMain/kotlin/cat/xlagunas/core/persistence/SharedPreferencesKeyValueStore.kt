package cat.xlagunas.core.persistence

import android.content.SharedPreferences

/**
 * [KeyValueStore] over [SharedPreferences]. Writes use `apply()`, so they are visible to readers
 * at once and reach disk asynchronously. Keys and value types are stored as they are, so files
 * written by earlier versions of the app read back unchanged.
 */
class SharedPreferencesKeyValueStore(
    private val preferences: SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String): String? = preferences.getString(key, null)

    override fun putString(
        key: String,
        value: String,
    ) = preferences.edit().putString(key, value).apply()

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = preferences.getLong(key, defaultValue)

    override fun putLong(
        key: String,
        value: Long,
    ) = preferences.edit().putLong(key, value).apply()

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean = preferences.getBoolean(key, defaultValue)

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = preferences.edit().putBoolean(key, value).apply()

    override fun contains(key: String): Boolean = preferences.contains(key)

    override fun remove(key: String) = preferences.edit().remove(key).apply()

    override fun clear() = preferences.edit().clear().apply()
}
