package cat.xlagunas.user.social

import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException

private val log = Logger.withTag("SocialRepositoryImpl")

private const val STATUS_AUTHENTICATED = "AUTHENTICATED"
private const val STATUS_REGISTRATION_REQUIRED = "REGISTRATION_REQUIRED"

@Inject
class SocialRepositoryImpl(
    private val socialApi: SocialApi,
    private val authenticationRepository: AuthenticationRepository,
) : SocialRepository {
    override suspend fun requestNonce(): String = socialCall { socialApi.requestNonce().nonce }

    override suspend fun login(idToken: String): SocialLoginResult =
        socialCall {
            val response = socialApi.login(idToken)
            when (response.status) {
                STATUS_AUTHENTICATED -> {
                    startSession(response)
                    SocialLoginResult.Authenticated
                }

                STATUS_REGISTRATION_REQUIRED ->
                    SocialLoginResult.RegistrationRequired(checkNotNull(response.suggestion).toSuggestion())

                else -> error("Unknown status")
            }
        }

    override suspend fun register(
        idToken: String,
        username: String,
        firstName: String,
        lastName: String,
    ) = socialCall {
        val response = socialApi.register(idToken, username, firstName, lastName)
        check(response.status == STATUS_AUTHENTICATED) { "Unknown status" }
        startSession(response)
    }

    override suspend fun link(idToken: String) {
        socialCall { socialApi.link(idToken) }
        // Google is linked at this point: a failed refresh only leaves the stored user as it was.
        try {
            authenticationRepository.refreshUser()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log.w("Error refreshing the user after linking (${e::class.simpleName})")
        }
    }

    private suspend fun startSession(response: SocialResponseDto) = authenticationRepository.startSession(checkNotNull(response.token))

    private suspend fun <T> socialCall(block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val failure = e.toSocialException()
            // Only the type: the message of a parsing error quotes the body, which may hold a token or a nonce.
            log.w("Google request failed: ${failure.error} (${e::class.simpleName})")
            throw failure
        }

    private suspend fun Throwable.toSocialException(): SocialException {
        val body =
            try {
                (this as? ResponseException)?.response?.body<SocialErrorDto>()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                null
            }
        return SocialException(body?.let { socialErrorOf(it.code) } ?: SocialError.Unknown, body?.suggestion?.toSuggestion())
    }
}
