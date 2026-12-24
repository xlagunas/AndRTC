package cat.xlagunas.push

/** Where the push token of this device comes from: Firebase Cloud Messaging on Android. */
interface PushTokenSource {
    /** The current token, requested if there is none. Fails if the push service is unavailable. */
    suspend fun getToken(): String

    /** Deletes the token, so pushes sent to it no longer reach this device. */
    suspend fun deleteToken()
}
