package cat.xlagunas.viv.push

import cat.xlagunas.push.PushTokenSource
import dev.zacsweers.metro.Inject

/** The iPhone gets no pushes yet: a login goes on without a token, and a logout has nothing to delete. */
@Inject
class NoPushTokenSource : PushTokenSource {
    override suspend fun getToken(): String = throw IllegalStateException("No push token until the app registers with APNs")

    override suspend fun deleteToken() = Unit
}
