package cat.xlagunas.user.social

import androidx.fragment.app.Fragment

/** The [SocialSignIn] of this Fragment's Activity; ask again for every view. */
internal fun Fragment.socialSignIn(): SocialSignIn =
    (requireActivity().application as HasSocialSignIn).socialSignInFactory().create(requireActivity())
