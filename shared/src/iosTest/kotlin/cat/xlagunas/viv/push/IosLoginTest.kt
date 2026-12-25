package cat.xlagunas.viv.push

import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.HomeEntry
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenProviderImpl
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.db.inMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakeNotificationAccess
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import cat.xlagunas.user.login.LoginCompletion
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

class IosLoginTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    @Test
    fun givenNoPushToken_whenLogin_thenContactsOpensAndNoTokenIsSent() =
        rule.wrap {
            backend.wrap {
                val driver = inMemoryDriver()
                val client = HttpClientFactory.ktorClient(backend.engine, backend.url)
                val settings = InMemoryKeyValueStore()
                val navigator = RecordingNavigator()
                val authentication =
                    AuthenticationRepositoryImpl(
                        AuthenticationApi(client),
                        UserDao(createVivDatabase(driver), rule.dispatchers),
                        UserConverter(),
                        rule.dispatchers,
                        AuthPreferenceDataStore(settings),
                        settings,
                    )
                val pushTokens =
                    PushTokenRepositoryImpl(PushTokenProviderImpl(settings, NoPushTokenSource()), PushTokenApi(client), rule.dispatchers)
                val completion =
                    LoginCompletion(authentication, pushTokens, HomeEntry(navigator, FakeNotificationAccess(), settings), AppMessages())

                runBlocking { completion.complete() }

                assertThat(navigator.calls.values).containsExactly(NavigationCall.ToContacts)
                assertThat(backend.requests).containsExactly()
                client.close()
                driver.close()
            }
        }
}
