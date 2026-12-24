package cat.xlagunas.user.core

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.profile.LinkState
import cat.xlagunas.user.profile.LogoutState
import cat.xlagunas.user.profile.ProfileUserState
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialError
import cat.xlagunas.user.social.SocialLoginFailure
import cat.xlagunas.user.social.SocialSignInFailure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test

class ProfileCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = UserCoreHarness(backend, rule)
                harness.givenLoggedInUser()
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenLoggedInUser_whenProfileOpened_thenShowsUser() =
        coreTest {
            runTest {
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                val viewModel = harness.profileViewModel()
                assertThat(viewModel.user.value).isEqualTo(ProfileUserState.Loading)
                viewModel.user.test {
                    val loaded = awaitItem()
                    assertThat(loaded).isInstanceOf(ProfileUserState.Loaded::class)
                    loaded as ProfileUserState.Loaded
                    assertThat(loaded.user.username).isEqualTo("anna")
                    assertThat(loaded.user.email).isEqualTo("anna@example.com")
                }
            }
        }

    @Test
    fun givenNotificationsOff_whenProfileOpened_thenNotificationsOff() =
        coreTest {
            harness.notificationAccess.enabled = false

            assertThat(harness.profileViewModel().notificationsOff.value).isTrue()
        }

    @Test
    fun givenNotificationsTurnedOn_whenRefreshed_thenNoLongerOff() =
        coreTest {
            harness.notificationAccess.enabled = false
            runTest {
                val viewModel = harness.profileViewModel()
                viewModel.notificationsOff.test {
                    assertThat(awaitItem()).isTrue()

                    harness.notificationAccess.enabled = true
                    viewModel.refreshNotifications()

                    assertThat(awaitItem()).isFalse()
                }
            }
        }

    @Test
    fun givenUserFlowFails_whenObserving_thenStateStaysLoading() =
        coreTest {
            runTest {
                val viewModel = harness.profileViewModel()
                harness.driver.close()

                viewModel.user.test {
                    assertThat(awaitItem()).isEqualTo(ProfileUserState.Loading)
                    expectNoEvents()
                }
            }
        }

    @Test
    fun givenLoggedInUser_whenLogout_thenSessionClearedAndNavigatesToLogin() =
        coreTest {
            runTest {
                val viewModel = harness.profileViewModel()
                viewModel.logoutState.test {
                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)

                    viewModel.logout()

                    assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                    expectNoEvents()
                }
                assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
                assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
                assertThat(harness.userDao.loadAllByUserId(3)).isEmpty()
                assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
                assertThat(backend.requests).isEmpty()
            }
        }

    @Test
    fun givenStoredPreferences_whenLogout_thenEveryStoredPreferenceIsCleared() =
        coreTest {
            runTest {
                harness.settings.putLong("LAST_MODIFIED_DATE", 1_000L)
                harness.settings.putBoolean("pushTokenRegistered", true)
                val viewModel = harness.profileViewModel()
                viewModel.logoutState.test {
                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)

                    viewModel.logout()

                    assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                    expectNoEvents()
                }
                assertThat(harness.settings.contains("LAST_MODIFIED_DATE")).isFalse()
                assertThat(harness.settings.contains("pushTokenRegistered")).isFalse()
            }
        }

    @Test
    fun givenTokenInvalidationFails_whenLogout_thenErrorAndSessionKept() =
        coreTest {
            runTest {
                harness.pushTokenProvider.failure = IOException("Firebase unavailable")
                val viewModel = harness.profileViewModel()
                viewModel.logoutState.test {
                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)

                    viewModel.logout()

                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                    assertThat(awaitItem()).isEqualTo(LogoutState.Error)
                }
                assertThat(harness.navigator.calls.values).isEmpty()
                // Pins current behaviour, see #165 (logout is blocked by a Firebase failure)
                assertThat(harness.dataStore.isAuthTokenAvailable()).isTrue()
                assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(3L)
                assertThat(harness.userDao.loadAllByUserId(3).map { it.username }).containsExactly("anna")
            }
        }

    @Test
    fun givenLogoutError_whenErrorShown_thenIdle() =
        coreTest {
            runTest {
                harness.pushTokenProvider.failure = IOException("Firebase unavailable")
                val viewModel = harness.profileViewModel()
                viewModel.logoutState.test {
                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                    viewModel.logout()
                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                    assertThat(awaitItem()).isEqualTo(LogoutState.Error)

                    viewModel.onLogoutErrorShown()

                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                }
            }
        }

    @Test
    fun givenProfileShown_whenUserUpdated_thenShowsUpdatedUser() =
        coreTest {
            runTest {
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                val viewModel = harness.profileViewModel()
                assertThat(viewModel.user.value).isEqualTo(ProfileUserState.Loading)
                viewModel.user.test {
                    val first = awaitItem() as ProfileUserState.Loaded
                    assertThat(first.user.firstName).isEqualTo("Anna")

                    harness.userDao.deleteData()
                    harness.userDao.insert(UserEntity(3, "anna", "Annie", "Puig", "anna@example.com", null))

                    val updated = awaitItem() as ProfileUserState.Loaded
                    assertThat(updated.user.firstName).isEqualTo("Annie")
                    assertThat(updated.user.username).isEqualTo("anna")
                }
            }
        }

    @Test
    fun givenDatabaseClosed_whenLogout_thenErrorAndNoNavigation() =
        coreTest {
            runTest {
                val viewModel = harness.profileViewModel()
                viewModel.logoutState.test {
                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                    harness.driver.close()

                    viewModel.logout()

                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                    assertThat(awaitItem()).isEqualTo(LogoutState.Error)
                }
                assertThat(harness.navigator.calls.values).isEmpty()
                assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
            }
        }

    @Test
    fun givenLogoutFailed_whenRetrySucceeds_thenNavigatesToLoginOnce() =
        coreTest {
            runTest {
                harness.pushTokenProvider.failure = IOException("Firebase unavailable")
                val viewModel = harness.profileViewModel()
                viewModel.logoutState.test {
                    assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                    viewModel.logout()
                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                    assertThat(awaitItem()).isEqualTo(LogoutState.Error)

                    harness.pushTokenProvider.failure = null
                    viewModel.logout()

                    assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                }
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                // Logout makes no HTTP call: its work runs inline on the unconfined test dispatchers and is
                // complete when navigateToLogin() is recorded, so asserting "once" right away is safe.
                assertThat(harness.navigator.calls.values).hasSize(1)
            }
        }

    @Test
    fun givenLogoutInProgress_whenLogoutAgain_thenSingleInvalidation() =
        coreTest {
            val gate = CompletableDeferred<Unit>()
            harness.pushTokenProvider.invalidationGate = gate
            val viewModel = harness.profileViewModel()
            // Suspends inside invalidatePushToken until the gate is completed.
            viewModel.logout()
            harness.pushTokenProvider.invalidationStarted.awaitCount(1)

            viewModel.logout()
            gate.complete(Unit)

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
        }

    @Test
    fun givenLoggedInUser_whenLinkGoogle_thenLinkedAndPictureShown() =
        coreTest {
            givenBackendAcceptsLink()
            runTest {
                val viewModel = harness.profileViewModel()
                viewModel.user.test {
                    assertThat((awaitItem() as ProfileUserState.Loaded).user.imageUrl).isEqualTo("")

                    viewModel.linkGoogle()
                    harness.awaitHttpIdle()
                    viewModel.onCredential(SocialCredential("id-token"))

                    assertThat((awaitItem() as ProfileUserState.Loaded).user.imageUrl)
                        .isEqualTo("https://example.com/anna.png")
                }
                harness.awaitHttpIdle()
                assertThat(viewModel.linkState.value).isEqualTo(LinkState.Linked)
                val link = backend.requests.single { it.path == "/user/identities" }
                assertThat(link.body).isEqualTo("""{"provider":"google","idToken":"id-token"}""")
                assertThat(link.header("Authorization")).isEqualTo("token-123")

                viewModel.onLinkResultShown()

                assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
            }
        }

    @Test
    fun givenLinkGoogle_whenTapped_thenWorksAndThenAsksForACredential() =
        coreTest {
            val gate = ResponseGate()
            backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json").heldBy(gate))
            val viewModel = harness.profileViewModel()

            viewModel.linkGoogle()

            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Working)
            gate.release()
            harness.awaitHttpIdle()
            assertThat((viewModel.linkState.value as LinkState.RequestingCredential).nonce).isEqualTo("nonce-1")
        }

    @Test
    fun givenAlreadyLinkedOrIdentityInUse_whenLinkGoogle_thenItsOwnError() =
        coreTest {
            givenBackendAcceptsLink()
            listOf("ALREADY_LINKED" to SocialError.AlreadyLinked, "IDENTITY_IN_USE" to SocialError.IdentityInUse)
                .forEach { (code, error) ->
                    backend.respondTo("POST", "/user/identities", errorBody(409, code))

                    val viewModel = link()

                    assertThat(viewModel.linkState.value).isFailedWith(error)
                }
        }

    @Test
    fun givenServerDisconnectOrMalformed_whenLinkGoogle_thenUnknownError() =
        coreTest {
            givenBackendAcceptsLink()
            listOf(disconnect(), httpError(400), httpError(403), httpError(500), malformedJson().copy(code = 500))
                .forEach { response ->
                    backend.respondTo("POST", "/user/identities", response)

                    val viewModel = link()

                    assertThat(viewModel.linkState.value).isFailedWith(SocialError.Unknown)
                }
        }

    @Test
    fun givenNonceFails_whenLinkGoogle_thenErrorAndCanBeTappedAgain() =
        coreTest {
            backend.respondTo("POST", "/auth/social/nonce", httpError(500))
            val viewModel = harness.profileViewModel()

            viewModel.linkGoogle()
            harness.awaitHttpIdle()
            assertThat(viewModel.linkState.value).isFailedWith(SocialError.Unknown)

            givenBackendAcceptsLink()
            viewModel.linkGoogle()
            harness.awaitHttpIdle()

            assertThat(viewModel.linkState.value is LinkState.RequestingCredential).isTrue()
        }

    @Test
    fun givenCancelled_whenLinkGoogle_thenIdle() =
        coreTest {
            givenBackendAcceptsLink()
            val viewModel = harness.profileViewModel()
            viewModel.linkGoogle()
            harness.awaitHttpIdle()

            viewModel.onSignInFailure(SocialSignInFailure.Cancelled)

            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
            assertThat(backend.requests.map { it.path }).containsExactly("/auth/social/nonce")
        }

    @Test
    fun givenNoGoogleAccount_whenLinkGoogle_thenSignInError() =
        coreTest {
            givenBackendAcceptsLink()
            val viewModel = harness.profileViewModel()
            viewModel.linkGoogle()
            harness.awaitHttpIdle()

            viewModel.onSignInFailure(SocialSignInFailure.NoAccount)

            assertThat(viewModel.linkState.value)
                .isEqualTo(LinkState.Failed(SocialLoginFailure.SignIn(SocialSignInFailure.NoAccount)))
        }

    @Test
    fun givenExpiredSession_whenLinkGoogle_thenUnknownErrorAndStillLoggedIn() =
        coreTest {
            givenBackendAcceptsLink()
            backend.respondTo("POST", "/user/identities", httpError(401))

            val viewModel = link()

            assertThat(viewModel.linkState.value).isFailedWith(SocialError.Unknown)
            assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
            assertThat(harness.navigator.calls.values).isEmpty()
        }

    @Test
    fun givenExpiredGoogleToken_whenLinkGoogle_thenAsksGoogleOnceMoreAndLinks() =
        coreTest {
            givenBackendAcceptsLink()
            backend.respondTo("POST", "/user/identities", errorBody(401, "INVALID_TOKEN"))
            val viewModel = link()
            assertThat(viewModel.linkState.value is LinkState.RequestingCredential).isTrue()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))

            viewModel.onCredential(SocialCredential("new-token"))
            harness.awaitHttpIdle()

            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Linked)
            assertThat(backend.requests.last { it.path == "/user/identities" }.body)
                .isEqualTo("""{"provider":"google","idToken":"new-token"}""")
        }

    @Test
    fun givenSecondTokenAlsoRefused_whenLinkGoogle_thenErrorWithoutAskingAgain() =
        coreTest {
            givenBackendAcceptsLink()
            backend.respondTo("POST", "/user/identities", errorBody(401, "INVALID_TOKEN"))
            val viewModel = link()

            viewModel.onCredential(SocialCredential("new-token"))
            harness.awaitHttpIdle()

            assertThat(viewModel.linkState.value).isFailedWith(SocialError.InvalidToken)
            assertThat(backend.requests.count { it.path == "/auth/social/nonce" }).isEqualTo(2)

            // A new tap starts over: it may ask again once more.
            viewModel.linkGoogle()
            harness.awaitHttpIdle()
            viewModel.onCredential(SocialCredential("third-token"))
            harness.awaitHttpIdle()

            assertThat(viewModel.linkState.value is LinkState.RequestingCredential).isTrue()
        }

    @Test
    fun givenLinkInProgress_whenTappedAgain_thenSingleRequest() =
        coreTest {
            givenBackendAcceptsLink()
            val gate = ResponseGate()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204).heldBy(gate))
            val viewModel = harness.profileViewModel()
            viewModel.linkGoogle()
            harness.awaitHttpIdle()

            // With the picker open, and then with the request in flight.
            viewModel.linkGoogle()
            viewModel.onCredential(SocialCredential("id-token"))
            viewModel.linkGoogle()
            viewModel.onCredential(SocialCredential("id-token"))
            gate.release()
            harness.awaitHttpIdle()

            assertThat(backend.requests.count { it.path == "/auth/social/nonce" }).isEqualTo(1)
            assertThat(backend.requests.count { it.path == "/user/identities" }).isEqualTo(1)
        }

    @Test
    fun givenPickerOpen_whenScreenRecreated_thenSameNonceAndOneLink() =
        coreTest {
            givenBackendAcceptsLink()
            runTest {
                val viewModel = harness.profileViewModel()
                viewModel.linkGoogle()
                harness.awaitHttpIdle()

                // The recreated screen collects the state again and asks Google with what it finds.
                viewModel.linkState.test {
                    assertThat((awaitItem() as LinkState.RequestingCredential).nonce).isEqualTo("nonce-1")
                    viewModel.onCredential(SocialCredential("id-token"))
                    harness.awaitHttpIdle()
                    cancelAndIgnoreRemainingEvents()
                }

                assertThat(viewModel.linkState.value).isEqualTo(LinkState.Linked)
                assertThat(backend.requests.count { it.path == "/user/identities" }).isEqualTo(1)
            }
        }

    @Test
    fun givenPickerOpen_whenLogout_thenNothingIsLinked() =
        coreTest {
            givenBackendAcceptsLink()
            val viewModel = harness.profileViewModel()
            viewModel.linkGoogle()
            harness.awaitHttpIdle()

            viewModel.logout()
            viewModel.onCredential(SocialCredential("id-token"))
            harness.awaitHttpIdle()

            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
            assertThat(backend.requests.map { it.path }).containsExactly("/auth/social/nonce")
        }

    @Test
    fun givenNonceInFlight_whenLogout_thenGoogleIsNotAsked() =
        coreTest {
            val gate = ResponseGate()
            backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json").heldBy(gate))
            val viewModel = harness.profileViewModel()
            viewModel.linkGoogle()
            backend.awaitRequest()

            viewModel.logout()
            gate.release()
            harness.awaitHttpIdle()

            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
        }

    @Test
    fun givenLinkInFlight_whenLogout_thenNoResultAndNoUserStored() =
        coreTest {
            givenBackendAcceptsLink()
            val gate = ResponseGate()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204).heldBy(gate))
            val viewModel = link(awaitIdle = false)
            repeat(2) { backend.awaitRequest() }

            viewModel.logout()
            gate.release()
            harness.awaitHttpIdle()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
            assertThat(backend.requests.map { it.path }).containsExactly("/auth/social/nonce", "/user/identities")
            assertLoggedOut()
        }

    @Test
    fun givenUserRefreshInFlightAfterLinking_whenLogout_thenNoUserStored() =
        coreTest {
            givenBackendAcceptsLink()
            val gate = ResponseGate()
            backend.respondTo("GET", "/user/", ok("user/user_anna.json").heldBy(gate))
            val viewModel = link(awaitIdle = false)
            repeat(3) { backend.awaitRequest() }

            viewModel.logout()
            gate.release()
            harness.awaitHttpIdle()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
            assertLoggedOut()
        }

    @Test
    fun givenLogoutInProgress_whenLinkGoogle_thenIgnored() =
        coreTest {
            val gate = CompletableDeferred<Unit>()
            harness.pushTokenProvider.invalidationGate = gate
            val viewModel = harness.profileViewModel()
            viewModel.logout()
            harness.pushTokenProvider.invalidationStarted.awaitCount(1)

            viewModel.linkGoogle()

            assertThat(viewModel.linkState.value).isEqualTo(LinkState.Idle)
            gate.complete(Unit)
            harness.navigator.calls.awaitCount(1)
            harness.awaitHttpIdle()
            assertThat(backend.requests).isEmpty()
        }

    @Test
    fun givenLogout_whenDone_thenGoogleSignedOutAfterTheLocalLogout() =
        coreTest {
            var sessionAtSignOut: Boolean? = null
            harness.socialSignOut.onSignOut = { sessionAtSignOut = harness.dataStore.isAuthTokenAvailable() }

            harness.profileViewModel().logout()

            harness.navigator.calls.awaitCount(1)
            assertThat(harness.socialSignOut.calls).isEqualTo(1)
            assertThat(sessionAtSignOut).isEqualTo(false)
        }

    @Test
    fun givenGoogleSignOutFails_whenLogout_thenStillNavigatesToLogin() =
        coreTest {
            harness.socialSignOut.onSignOut = { throw IllegalStateException("No provider") }
            val viewModel = harness.profileViewModel()

            viewModel.logout()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            assertThat(viewModel.logoutState.value).isEqualTo(LogoutState.InProgress)
            assertThat(harness.socialSignOut.calls).isEqualTo(1)
        }

    @Test
    fun givenGoogleSignOutNeverEnds_whenLogout_thenStillNavigatesToLogin() =
        coreTest {
            harness.socialSignOut.onSignOut = { CompletableDeferred<Unit>().await() }

            harness.profileViewModel().logout()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        }

    @Test
    fun givenGoogleSignOutInProgress_whenScreenLeft_thenItStillFinishes() =
        coreTest {
            val gate = CompletableDeferred<Unit>()
            var finished = false
            harness.socialSignOut.onSignOut = {
                gate.await()
                finished = true
            }
            harness.profileViewModel().logout()
            harness.navigator.calls.awaitCount(1)

            harness.leaveScreens()
            gate.complete(Unit)

            assertThat(finished).isTrue()
        }

    @Test
    fun givenLocalLogoutFails_whenLogout_thenGoogleNotSignedOut() =
        coreTest {
            harness.pushTokenProvider.failure = IOException("Firebase unavailable")

            harness.profileViewModel().logout()

            assertThat(harness.socialSignOut.calls).isEqualTo(0)
        }

    private fun givenBackendAcceptsLink() {
        backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))
        backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))
        backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
    }

    /** Taps "Link Google account" and hands over the token Google returned. */
    private fun link(awaitIdle: Boolean = true): ProfileViewModel {
        val viewModel = harness.profileViewModel()
        viewModel.linkGoogle()
        harness.awaitHttpIdle()
        viewModel.onCredential(SocialCredential("id-token"))
        if (awaitIdle) harness.awaitHttpIdle()
        return viewModel
    }

    private fun assertLoggedOut() =
        runTest {
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            assertThat(harness.userDao.loadAllByUserId(3)).isEmpty()
        }

    private fun assertk.Assert<LinkState>.isFailedWith(error: SocialError) = isEqualTo(LinkState.Failed(SocialLoginFailure.Server(error)))

    private fun errorBody(
        code: Int,
        error: String,
    ) = FakeResponse(code = code, body = """{"code":"$error"}""", json = true)
}
