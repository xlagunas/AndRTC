package cat.xlagunas.push

interface PushTokenRepository {
    suspend fun addPushToken(token: PushTokenDto)

    suspend fun registerPushToken()

    /** Sends [token] to the backend; marks it registered on success, clears the flag on error. */
    suspend fun registerPushToken(token: String)

    fun markPushTokenAsRegistered()

    fun isPushTokenRegistered(): Boolean

    suspend fun invalidatePushToken()
}
