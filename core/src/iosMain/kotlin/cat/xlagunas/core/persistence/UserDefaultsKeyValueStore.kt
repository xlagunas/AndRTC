package cat.xlagunas.core.persistence

import platform.Foundation.NSUserDefaults

/**
 * [KeyValueStore] over the `NSUserDefaults` suite [suiteName]. The suite only holds this app's
 * keys, so [clear] can remove all of them. It must not be the app's bundle identifier.
 */
class UserDefaultsKeyValueStore(
    private val suiteName: String,
) : KeyValueStore {
    private val defaults = NSUserDefaults(suiteName = suiteName)

    override fun getString(key: String): String? = defaults.stringForKey(key)

    override fun putString(
        key: String,
        value: String,
    ) = defaults.setObject(value, forKey = key)

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = if (key in this) defaults.integerForKey(key) else defaultValue

    override fun putLong(
        key: String,
        value: Long,
    ) = defaults.setInteger(value, forKey = key)

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean = if (key in this) defaults.boolForKey(key) else defaultValue

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = defaults.setBool(value, forKey = key)

    override fun contains(key: String): Boolean = defaults.objectForKey(key) != null

    override fun remove(key: String) = defaults.removeObjectForKey(key)

    override fun clear() = defaults.removePersistentDomainForName(suiteName)
}
