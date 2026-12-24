package cat.xlagunas.viv.e2e

import android.app.Activity
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.user.social.SocialSignInFactory

/** A Google sign-in that needs neither Play services nor an account: the fake backend takes any token. */
class E2eSocialSignIn : SocialSignInFactory {
    override fun create(activity: Activity): SocialSignIn = SocialSignIn { SocialCredential("e2e-id-token") }
}
