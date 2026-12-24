package cat.xlagunas.user.login

import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException

private val log = Logger.withTag("LoginCompletion")

/** What follows every successful login, once the session is saved. */
@Inject
class LoginCompletion(
    private val authenticationRepository: AuthenticationRepository,
    private val pushTokenRepository: PushTokenRepository,
    private val navigator: Navigator,
    private val appMessages: AppMessages,
) {
    /** [message] is shown by the contacts home instead of the welcome message. */
    suspend fun complete(message: AppMessage? = null) {
        // The user is already logged in at this point: nothing here may be reported as a login error.
        bestEffort("registering the push token") { pushTokenRepository.registerPushToken() }
        // Shown by the contacts home: a snackbar on the login screen would outlive it and cover its FAB.
        bestEffort("greeting the user") {
            val greeting = message ?: authenticationRepository.findUser()?.let { AppMessage.WelcomeBack(it.username) }
            greeting?.let(appMessages::post)
        }
        navigator.navigateToContacts()
    }

    private suspend fun bestEffort(
        action: String,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log.w("Error $action", e)
        }
    }
}
