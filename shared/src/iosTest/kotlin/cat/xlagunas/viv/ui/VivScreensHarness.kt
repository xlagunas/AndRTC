package cat.xlagunas.viv.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import cat.xlagunas.contact.data.ContactCacheImpl
import cat.xlagunas.contact.data.ContactRepositoryImpl
import cat.xlagunas.contact.data.ContactsApi
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.LocalContactDataSource
import cat.xlagunas.contact.data.RemoteContactDataSource
import cat.xlagunas.contact.data.SystemTimeProvider
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.di.ViewModelFactory
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.HomeEntry
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.db.inMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakeNotificationAccess
import cat.xlagunas.test.utils.FakeNotificationPermission
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import cat.xlagunas.user.login.LoginCompletion
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.notifications.NotificationsViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import cat.xlagunas.user.social.PendingSocialLogin
import cat.xlagunas.user.social.SocialApi
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialRegisterViewModel
import cat.xlagunas.user.social.SocialRepositoryImpl
import cat.xlagunas.user.social.SocialSignOut
import cat.xlagunas.viv.home.MainViewModel
import cat.xlagunas.viv.navigation.CommandNavigator
import kotlinx.coroutines.runBlocking
import kotlin.reflect.KClass

/** Everything under the screens, wired by hand. Only HTTP and the notification permission are fakes. */
class VivScreensHarness(
    private val backend: FakeBackend,
    rule: CoreTestRule,
) {
    val notificationAccess = FakeNotificationAccess()
    val permission = FakeNotificationPermission()

    /** Who was called, in order. */
    val calledNames = mutableListOf<String>()

    private val settings = InMemoryKeyValueStore()
    private val dataStore = AuthPreferenceDataStore(settings)
    private val driver = inMemoryDriver()
    private val database = createVivDatabase(driver)
    private val userDao = UserDao(database, rule.dispatchers)
    private val client = HttpClientFactory.ktorClient(backend.engine, backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val appMessages = AppMessages()
    val navigator = CommandNavigator { _, name, _, _ -> calledNames += name }
    private val homeEntry = HomeEntry(navigator, notificationAccess, settings)
    private val authentication =
        AuthenticationRepositoryImpl(AuthenticationApi(client), userDao, UserConverter(), rule.dispatchers, dataStore, settings)
    private val pushTokens = PushTokenRepositoryImpl(FakePushTokenProvider(), PushTokenApi(client), rule.dispatchers)
    private val social = SocialRepositoryImpl(SocialApi(client), authentication)
    val pendingSocialLogin = PendingSocialLogin()
    private val loginCompletion = LoginCompletion(authentication, pushTokens, homeEntry, appMessages)
    private val contacts =
        FriendConverter().let { converter ->
            ContactRepositoryImpl(
                LocalContactDataSource(FriendDao(database, rule.dispatchers), dataStore, converter),
                RemoteContactDataSource(ContactsApi(client), converter),
                ContactCacheImpl(settings, SystemTimeProvider()),
                rule.dispatchers,
            )
        }

    /** Of every screen: created and not cleared yet. */
    val aliveViewModels = mutableListOf<KClass<out ViewModel>>()

    private val factory =
        ViewModelFactory(
            mapOf(
                MainViewModel::class to { MainViewModel(authentication, navigator, homeEntry) },
                LoginViewModel::class to { LoginViewModel(authentication, loginCompletion, navigator, social, pendingSocialLogin) },
                SocialLoginViewModel::class to { SocialLoginViewModel(social, pendingSocialLogin, loginCompletion, navigator) },
                SocialRegisterViewModel::class to { SocialRegisterViewModel(social, pendingSocialLogin, loginCompletion, navigator) },
                RegisterViewModel::class to { RegisterViewModel(authentication, navigator) },
                NotificationsViewModel::class to { NotificationsViewModel(homeEntry) },
                ContactViewModel::class to { ContactViewModel(contacts, dataStore, userDao, navigator, appMessages) },
                AddContactViewModel::class to { AddContactViewModel(contacts) },
                ProfileViewModel::class to {
                    ProfileViewModel(authentication, pushTokens, navigator, notificationAccess, social, SocialSignOut { }, rule.testScope)
                },
            ),
        )

    val viewModelFactory =
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(
                modelClass: KClass<T>,
                extras: CreationExtras,
            ): T {
                aliveViewModels += modelClass
                return factory.create(modelClass, extras).apply { addCloseable(AutoCloseable { aliveViewModels -= modelClass }) }
            }
        }

    fun givenLoggedInUser(id: Long = 3) {
        runBlocking { userDao.insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null)) }
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
    }

    fun close() {
        try {
            backend.awaitIdle()
        } finally {
            client.close()
            driver.close()
        }
    }
}
