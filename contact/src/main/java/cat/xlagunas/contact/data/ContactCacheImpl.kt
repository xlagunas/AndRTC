package cat.xlagunas.contact.data

import android.content.SharedPreferences
import androidx.core.content.edit
import cat.xlagunas.contact.domain.ContactCache
import cat.xlagunas.contact.domain.TimeProvider
import javax.inject.Inject

class ContactCacheImpl
    @Inject
    constructor(
        private val sharedPreferences: SharedPreferences,
        private val timeProvider: TimeProvider,
    ) : ContactCache {
        override suspend fun invalidateCache() {
            sharedPreferences.edit { remove(LAST_MODIFIED_DATE) }
        }

        override suspend fun updateCache() {
            sharedPreferences.edit { putLong(LAST_MODIFIED_DATE, timeProvider.getTimeMillis()) }
        }

        override suspend fun isCacheValid(): Boolean {
            val lastModified = sharedPreferences.getLong(LAST_MODIFIED_DATE, 0)
            return timeProvider.getTimeMillis() - lastModified <= MAX_VALID_CACHE_MILLIS
        }

        companion object {
            const val LAST_MODIFIED_DATE = "LAST_MODIFIED_DATE"
            const val MAX_VALID_CACHE_MILLIS = 60 * 60 * 1000L
        }
    }
