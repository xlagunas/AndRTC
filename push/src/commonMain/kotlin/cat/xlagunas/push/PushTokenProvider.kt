package cat.xlagunas.push

interface PushTokenProvider {
    suspend fun getPushToken(): String

    fun isTokenRegistered(): Boolean

    fun markTokenAsRegistered()

    fun clearTokenRegistration()

    suspend fun invalidatePushToken()
}
