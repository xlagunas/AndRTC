package cat.xlagunas.contact.domain

interface ContactCache {
    suspend fun isCacheValid(): Boolean

    suspend fun invalidateCache()

    suspend fun updateCache()
}
