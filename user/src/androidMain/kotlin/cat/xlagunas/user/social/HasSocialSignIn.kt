package cat.xlagunas.user.social

import android.app.Activity

/** Creates the [SocialSignIn] of a screen: Google's UI needs the Activity that shows it. */
fun interface SocialSignInFactory {
    fun create(activity: Activity): SocialSignIn
}

/** Implemented by the Application, so the Fragments can reach the factory of their build variant. */
interface HasSocialSignIn {
    fun socialSignInFactory(): SocialSignInFactory
}
