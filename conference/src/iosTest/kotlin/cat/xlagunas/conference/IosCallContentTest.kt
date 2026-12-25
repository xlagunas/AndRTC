package cat.xlagunas.conference

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.viewModelScope
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.call.CallApi
import cat.xlagunas.call.CallConverter
import cat.xlagunas.call.CallRepositoryImpl
import cat.xlagunas.call.IceServerRepositoryImpl
import cat.xlagunas.conference.di.FakeNativeCalls
import cat.xlagunas.conference.di.IosConferenceDependencies
import cat.xlagunas.conference.di.IosConferenceGraph
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.ui.CALL_MEDIA
import cat.xlagunas.conference.ui.CallPermissionGate
import cat.xlagunas.conference.ui.CallPermissionStatus
import cat.xlagunas.conference.ui.CallPermissions
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.cancel
import kotlin.test.Test

/** The page of the permissions, over a call that has not started. */
@OptIn(ExperimentalTestApi::class)
class IosCallContentTest {
    private class FakePermissions(var current: CallPermissionStatus) : CallPermissions {
        override fun status() = current

        override suspend fun request() {
            current = CallPermissionStatus.Denied
        }

        override fun openSettings() = Unit
    }

    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val native = FakeNativeCalls()
    private var closes = 0

    private fun viewModel() =
        CallApi(HttpClientFactory.ktorClient(backend.engine, backend.url)).let { api ->
            val dependencies =
                object : IosConferenceDependencies {
                    override fun callRepository() = CallRepositoryImpl(api, CallConverter())

                    override fun iceServerRepository() = IceServerRepositoryImpl(api)

                    override fun coroutineDispatchers() = rule.dispatchers
                }
            createGraphFactory<IosConferenceGraph.Factory>()
                .create(
                    dependencies,
                    CallTarget.Outgoing(CallContact(10, "Jordi", "jordi")),
                    ConferenceSettings("https://signaling.test"),
                    native,
                )
                .viewModel
        }

    @Test
    fun givenPermissionsNotAnswered_whenNotNow_thenClosesWithoutCreatingTheCall() =
        rule.wrap {
            backend.wrap {
                val viewModel = viewModel()
                val gate = CallPermissionGate(FakePermissions(CallPermissionStatus.CanAsk)) { viewModel.onStart(CALL_MEDIA) }
                gate.check()
                runComposeUiTest {
                    setContent { IosCallContent(viewModel, gate) { closes++ } }
                    onNodeWithTag("permissions_screen").assertIsDisplayed()

                    onNodeWithTag("permissions_not_now_button").performClick()
                    waitForIdle()
                }

                backend.awaitIdle()
                assertThat(closes).isEqualTo(1)
                assertThat(backend.requests).isEmpty()
                assertThat(native.engines.single().cameraOpenings).isEqualTo(0)
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun givenExplaining_whenAllowedAndDenied_thenTheScreenStaysAndNothingStarts() =
        rule.wrap {
            backend.wrap {
                val viewModel = viewModel()
                val permissions = FakePermissions(CallPermissionStatus.CanAsk)
                val gate = CallPermissionGate(permissions) { viewModel.onStart(CALL_MEDIA) }
                gate.check()
                runComposeUiTest {
                    setContent { IosCallContent(viewModel, gate) { closes++ } }

                    onNodeWithTag("permissions_allow_button").performClick()
                    waitForIdle()

                    assertThat(permissions.current).isEqualTo(CallPermissionStatus.Denied)
                    onNodeWithTag("permissions_screen").assertIsDisplayed()
                }

                backend.awaitIdle()
                assertThat(closes).isEqualTo(0)
                assertThat(backend.requests).isEmpty()
                viewModel.viewModelScope.cancel()
            }
        }
}
