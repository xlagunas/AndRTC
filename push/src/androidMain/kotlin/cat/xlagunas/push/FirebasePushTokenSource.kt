package cat.xlagunas.push

import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import dev.zacsweers.metro.Inject

/** Blocks its thread while Firebase answers, so call it on the IO dispatcher. */
@Inject
class FirebasePushTokenSource : PushTokenSource {
    override suspend fun getToken(): String = Tasks.await(FirebaseMessaging.getInstance().token)

    override suspend fun deleteToken() {
        Tasks.await(FirebaseMessaging.getInstance().deleteToken())
    }
}
