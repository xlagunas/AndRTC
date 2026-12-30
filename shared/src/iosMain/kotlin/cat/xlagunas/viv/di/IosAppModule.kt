package cat.xlagunas.viv.di

import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.notification.NotificationAccess
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.UserDefaultsKeyValueStore
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.push.PushTokenProvider
import cat.xlagunas.push.PushTokenProviderImpl
import cat.xlagunas.push.PushTokenSource
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.social.SocialSignOut
import cat.xlagunas.viv.notification.IosNotificationAccess
import cat.xlagunas.viv.push.NoPushTokenSource
import cat.xlagunas.viv.social.NativeGoogle
import cat.xlagunas.viv.social.NativeSocialSignOut
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What only the iOS graph provides. */
@BindingContainer
class IosAppModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideKeyValueStore(): KeyValueStore = UserDefaultsKeyValueStore("cat.xlagunas.viv.preferences")

    /**
     * Not `Dispatchers.IO`: its idle threads (kotlinx.coroutines 1.9) keep what they last ran, such as a whole finished
     * call. On iOS, `Default` is a queue of the system, which adds threads when some are blocked.
     */
    @Provides
    fun provideCoroutineDispatchers(): CoroutineDispatchers =
        CoroutineDispatchers(io = Dispatchers.Default, main = Dispatchers.Main, default = Dispatchers.Default)

    @Provides
    @SingleIn(AppScope::class)
    fun provideHttpClient(
        authDataStore: AuthDataStore,
        @BaseUrl baseUrl: String,
    ): HttpClient = iosHttpClient(authDataStore, baseUrl)

    @Provides
    fun provideNotificationAccess(access: IosNotificationAccess): NotificationAccess = access

    @Provides
    fun providePushTokenProvider(provider: PushTokenProviderImpl): PushTokenProvider = provider

    @Provides
    fun providePushTokenSource(source: NoPushTokenSource): PushTokenSource = source

    @Provides
    fun provideSocialSignOut(
        google: NativeGoogle?,
        dispatchers: CoroutineDispatchers,
    ): SocialSignOut = NativeSocialSignOut(google, dispatchers)
}

/** Without a limit, iOS waits 60 s for a server that says nothing for [silence]. */
internal fun iosHttpClient(
    authDataStore: AuthDataStore,
    baseUrl: String,
    silence: Duration = 10.seconds,
): HttpClient =
    HttpClientFactory.ktorClient(Darwin.create(), baseUrl) {
        install(AuthHeaderPlugin(authDataStore))
        install(HttpTimeout) { socketTimeoutMillis = silence.inWholeMilliseconds }
    }
