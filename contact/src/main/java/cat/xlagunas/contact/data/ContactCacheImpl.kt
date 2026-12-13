package cat.xlagunas.contact.data

import cat.xlagunas.contact.domain.ContactCache
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.core.persistence.KeyValueStore
import javax.inject.Inject

class ContactCacheImpl
    @Inject
    constructor(
        private val settings: KeyValueStore,
        private val timeProvider: TimeProvider,
    ) : ContactCache {
        override suspend fun invalidateCache() {
            settings.remove(LAST_MODIFIED_DATE)
        }

        override suspend fun updateCache() {
            settings.putLong(LAST_MODIFIED_DATE, timeProvider.getTimeMillis())
        }

        override suspend fun isCacheValid(): Boolean {
            val lastModified = settings.getLong(LAST_MODIFIED_DATE, 0L)
            return timeProvider.getTimeMillis() - lastModified <= MAX_VALID_CACHE_MILLIS
        }

        companion object {
            const val LAST_MODIFIED_DATE = "LAST_MODIFIED_DATE"
            const val MAX_VALID_CACHE_MILLIS = 60 * 60 * 1000L
        }
    }
