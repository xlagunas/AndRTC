package cat.xlagunas.user.profile

import cat.xlagunas.user.social.SocialLoginFailure

/** Linking Google to the logged-in user. */
sealed interface LinkState {
    data object Idle : LinkState

    data object Working : LinkState

    /** The screen has to ask Google with [nonce]. Not a data class: the nonce must not be printed. */
    class RequestingCredential(val nonce: String) : LinkState

    data object Linked : LinkState

    data class Failed(val reason: SocialLoginFailure) : LinkState
}

/** Whether "Link Google account" can be tapped. */
fun LinkState.isReady() = this !is LinkState.Working && this !is LinkState.RequestingCredential
