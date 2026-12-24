package cat.xlagunas.user.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.social.SocialError
import cat.xlagunas.user.social.SocialException
import cat.xlagunas.user.social.SocialLoginResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith

class SocialRepositoryCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    private val repository by lazy { harness.socialRepository() }

    private fun coreTest(test: suspend () -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = UserCoreHarness(backend, rule)
                try {
                    runTest { test() }
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenBackend_whenRequestNonce_thenReturnsIt() =
        coreTest {
            backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))

            assertThat(repository.requestNonce()).isEqualTo("nonce-1")
        }

    @Test
    fun givenKnownUser_whenLogin_thenSessionAndUserAreStored() =
        coreTest {
            backend.respondTo("POST", "/auth/social", ok("user/social_authenticated.json"))
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))

            val result = repository.login("id-token")

            assertThat(result).isInstanceOf<SocialLoginResult.Authenticated>()
            assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
            assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(3L)
            assertThat(harness.userDao.loadAllByUserId(3).map { it.username }).containsExactly("anna")
            assertThat(backend.awaitRequest().body).isEqualTo("""{"provider":"google","idToken":"id-token"}""")
            assertThat(backend.awaitRequest().header("Authorization")).isEqualTo("token-123")
        }

    @Test
    fun givenNewUser_whenLogin_thenRegistrationRequiredAndNothingStored() =
        coreTest {
            backend.respondTo("POST", "/auth/social", ok("user/social_registration_required.json"))

            val result = repository.login("id-token") as SocialLoginResult.RegistrationRequired

            assertThat(result.suggestion.username).isEqualTo("anna")
            assertThat(result.suggestion.firstName).isEqualTo("Anna")
            assertThat(result.suggestion.lastName).isEqualTo("Puig")
            assertThat(result.suggestion.email).isEqualTo("anna@example.com")
            assertThat(result.suggestion.imageUrl).isNull()
            assertNoSession()
        }

    @Test
    fun givenMissingNamesInSuggestion_whenLogin_thenTheyAreEmpty() =
        coreTest {
            backend.respondTo(
                "POST",
                "/auth/social",
                json(200, """{"status":"REGISTRATION_REQUIRED","suggestion":{"email":"a@example.com","profilePic":"https://p/a"}}"""),
            )

            val result = repository.login("id-token") as SocialLoginResult.RegistrationRequired

            assertThat(result.suggestion.username).isEqualTo("")
            assertThat(result.suggestion.firstName).isEqualTo("")
            assertThat(result.suggestion.lastName).isEqualTo("")
            assertThat(result.suggestion.imageUrl).isEqualTo("https://p/a")
        }

    @Test
    fun givenEachErrorCode_whenLogin_thenMapped() =
        coreTest {
            val codes =
                listOf(
                    Triple("INVALID_REQUEST", 400, SocialError.InvalidRequest),
                    Triple("UNSUPPORTED_PROVIDER", 400, SocialError.UnsupportedProvider),
                    Triple("INVALID_TOKEN", 401, SocialError.InvalidToken),
                    Triple("EMAIL_NOT_VERIFIED", 403, SocialError.EmailNotVerified),
                    Triple("USERNAME_TAKEN", 409, SocialError.UsernameTaken),
                    Triple("EMAIL_IN_USE", 409, SocialError.EmailInUse),
                    Triple("IDENTITY_IN_USE", 409, SocialError.IdentityInUse),
                    Triple("ALREADY_LINKED", 409, SocialError.AlreadyLinked),
                    Triple("PROVIDER_UNAVAILABLE", 503, SocialError.ProviderUnavailable),
                )
            codes.forEach { (code, status, expected) ->
                backend.respondTo("POST", "/auth/social", json(status, """{"code":"$code"}"""))

                val failure = assertFailsWith<SocialException> { repository.login("id-token") }

                assertThat(failure.error).isEqualTo(expected)
                assertThat(failure.suggestion).isNull()
            }
            assertNoSession()
        }

    @Test
    fun givenUnknownCodeOrBodyOr500OrDisconnect_whenLogin_thenUnknown() =
        coreTest {
            val responses =
                listOf(
                    json(409, """{"code":"SOMETHING_NEW"}"""),
                    httpError(401),
                    httpError(409, "<html>"),
                    httpError(500),
                    disconnect(),
                    malformedJson(),
                    json(200, """{"status":"AUTHENTICATED"}"""),
                    json(200, """{"status":"REGISTRATION_REQUIRED"}"""),
                    json(200, """{"status":"SOMETHING_NEW"}"""),
                )
            responses.forEach { response ->
                backend.respondTo("POST", "/auth/social", response)

                val failure = assertFailsWith<SocialException> { repository.login("id-token") }

                assertThat(failure.error).isEqualTo(SocialError.Unknown)
            }
            assertNoSession()
        }

    @Test
    fun givenForm_whenRegister_thenBodySentAndSessionSaved() =
        coreTest {
            backend.respondTo("POST", "/auth/social/register", ok("user/social_authenticated.json"))
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))

            repository.register("id-token", "anna", "Anna", "Puig")

            assertThat(backend.awaitRequest().body).isEqualTo(
                """{"provider":"google","idToken":"id-token","username":"anna","firstname":"Anna","lastname":"Puig"}""",
            )
            assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
            assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(3L)
        }

    @Test
    fun givenUsernameTaken_whenRegister_thenErrorCarriesNewSuggestion() =
        coreTest {
            backend.respondTo(
                "POST",
                "/auth/social/register",
                json(409, """{"code":"USERNAME_TAKEN","suggestion":{"username":"anna482","email":"anna@example.com"}}"""),
            )

            val failure = assertFailsWith<SocialException> { repository.register("id-token", "anna", "Anna", "") }

            assertThat(failure.error).isEqualTo(SocialError.UsernameTaken)
            assertThat(failure.suggestion?.username).isEqualTo("anna482")
            assertNoSession()
        }

    @Test
    fun givenUserRequestFails_whenRegister_thenNoTokenIsLeft() =
        coreTest {
            backend.respondTo("POST", "/auth/social/register", ok("user/social_authenticated.json"))
            backend.respondTo("GET", "/user/", httpError(500))

            val failure = assertFailsWith<SocialException> { repository.register("id-token", "anna", "Anna", "Puig") }

            assertThat(failure.error).isEqualTo(SocialError.Unknown)
            assertNoSession()
        }

    @Test
    fun givenLoggedInUser_whenLink_thenStoredUserIsReplaced() =
        coreTest {
            harness.givenLoggedInUser()
            // The row is referenced by a friend, as on a phone that was used before linking.
            harness.friendDao.insert(FriendEntity(100, 3, "jordi", "Jordi", "", "", "ACCEPTED"))
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))

            repository.link("id-token")

            val link = backend.awaitRequest()
            assertThat(link.body).isEqualTo("""{"provider":"google","idToken":"id-token"}""")
            assertThat(link.header("Authorization")).isEqualTo("token-123")
            assertThat(harness.userDao.findUser()?.imageUrl).isEqualTo("https://example.com/anna.png")
            assertThat(harness.friendDao.observeUserFriends(3).first().map { it.username }).containsExactly("jordi")
        }

    @Test
    fun givenUserRefreshFails_whenLink_thenStillLinked() =
        coreTest {
            harness.givenLoggedInUser()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))
            backend.respondTo("GET", "/user/", httpError(500))

            repository.link("id-token")

            assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
            assertThat(harness.userDao.findUser()?.imageUrl).isNull()
        }

    @Test
    fun givenRefusedLink_whenLink_thenErrorAndStillLoggedIn() =
        coreTest {
            harness.givenLoggedInUser()
            backend.respondTo("POST", "/user/identities", json(409, """{"code":"IDENTITY_IN_USE"}"""))

            val failure = assertFailsWith<SocialException> { repository.link("id-token") }

            assertThat(failure.error).isEqualTo(SocialError.IdentityInUse)
            assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
            assertThat(backend.requests.map { it.path }).containsExactly("/user/identities")
        }

    private fun json(
        code: Int,
        body: String,
    ) = FakeResponse(code = code, body = body, json = true)

    private suspend fun assertNoSession() {
        assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
        assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
        assertThat(harness.userDao.loadAllByUserId(3)).isEmpty()
    }
}
