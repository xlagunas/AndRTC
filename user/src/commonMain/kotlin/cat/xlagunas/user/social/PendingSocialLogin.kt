package cat.xlagunas.user.social

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Carries a Google ID token between the login, username and linking screens. In memory only: it is
 * gone if the app is killed.
 */
@SingleIn(AppScope::class)
@Inject
class PendingSocialLogin {
    private val _value = MutableStateFlow<Pending?>(null)
    val value: StateFlow<Pending?> = _value.asStateFlow()

    fun startRegistration(
        idToken: String,
        suggestion: SocialSuggestion,
    ) {
        _value.value = Pending.Registration(idToken, suggestion)
    }

    fun startLinking(idToken: String) {
        _value.value = Pending.Linking(idToken)
    }

    fun clear() {
        _value.value = null
    }

    sealed interface Pending {
        val idToken: String

        class Registration(
            override val idToken: String,
            val suggestion: SocialSuggestion,
        ) : Pending

        class Linking(override val idToken: String) : Pending
    }
}
