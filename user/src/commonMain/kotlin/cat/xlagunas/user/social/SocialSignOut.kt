package cat.xlagunas.user.social

/** Makes the platform forget which Google account signed in, after a logout. */
fun interface SocialSignOut {
    suspend fun signOut()
}
