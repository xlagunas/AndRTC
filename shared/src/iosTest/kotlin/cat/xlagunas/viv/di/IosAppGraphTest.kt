package cat.xlagunas.viv.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.iosSqlDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.notifications.NotificationsViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialRegisterViewModel
import cat.xlagunas.viv.home.MainViewModel
import cat.xlagunas.viv.notification.IosNotificationAccess
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.reflect.KClass
import kotlin.test.Test

class IosAppGraphTest {
    private val rule = CoreTestRule()
    private val navigator = RecordingNavigator()
    private val store = ViewModelStore()
    private lateinit var graph: IosAppGraph

    private fun graphTest(test: () -> Unit) =
        rule.wrap {
            val driver = iosSqlDriver(null)
            graph =
                createGraphFactory<IosAppGraph.Factory>()
                    .create(navigator, IosNotificationAccess(), driver, "http://localhost:1")
            graph.keyValueStore.clear()
            try {
                test()
            } finally {
                store.clear()
                graph.keyValueStore.clear()
                driver.close()
            }
        }

    private fun <T : ViewModel> viewModel(type: KClass<T>): T = ViewModelProvider.create(store, graph.viewModelFactory)[type]

    @Test
    fun givenGraph_whenEveryViewModelRequested_thenCreated() =
        graphTest {
            listOf(
                MainViewModel::class,
                LoginViewModel::class,
                RegisterViewModel::class,
                NotificationsViewModel::class,
                ContactViewModel::class,
                AddContactViewModel::class,
                ProfileViewModel::class,
                SocialLoginViewModel::class,
                SocialRegisterViewModel::class,
            ).forEach { type -> assertThat(viewModel(type)).isInstanceOf(type) }
        }

    @Test
    fun givenMessagePosted_whenContactsReadsIt_thenItIsTheSame() =
        graphTest {
            runTest {
                graph.appMessages.post(AppMessage.CallsUnavailable)

                viewModel(ContactViewModel::class).message.test {
                    assertThat(awaitItem()).isEqualTo(AppMessage.CallsUnavailable)
                }
            }
            assertThat(graph.appMessages).isSameInstanceAs(graph.appMessages)
        }

    // The iPhone has no push token yet, and that must not keep anybody logged in.
    @Test
    fun givenNoPushToken_whenLogout_thenSessionEnds() =
        graphTest {
            runBlocking { graph.userDao.insert(UserEntity(3, "anna", "Anna", "Puig", "anna@example.com", null)) }
            graph.authDataStore.insertAuthToken("token-123")

            viewModel(ProfileViewModel::class).logout()

            assertThat(navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            assertThat(graph.authDataStore.isAuthTokenAvailable()).isFalse()
            assertThat(runBlocking { graph.userDao.findUser() }).isNull()
        }
}
