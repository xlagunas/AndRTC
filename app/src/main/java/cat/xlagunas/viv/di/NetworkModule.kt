package cat.xlagunas.viv.di

import android.app.Application
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.viv.BuildConfig
import com.chuckerteam.chucker.api.ChuckerInterceptor
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

private val SOCIAL_PATHS = arrayOf("/auth/social", "/auth/social/register", "/auth/social/nonce", "/user/identities")

@BindingContainer
class NetworkModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideOkHttpClient(application: Application): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            // Chucker keeps bodies on the phone: the requests with an ID token or a nonce skip it.
            .addInterceptor(ChuckerInterceptor.Builder(application).skipPaths(*SOCIAL_PATHS).build())
            .build()

    // The OkHttpClient is shared with Socket.IO: never close this HttpClient, it would shut down the shared dispatcher.
    @Provides
    @SingleIn(AppScope::class)
    fun provideHttpClient(
        okHttpClient: OkHttpClient,
        authDataStore: AuthDataStore,
        @BaseUrl baseUrl: String,
    ): HttpClient =
        HttpClientFactory.ktorClient(OkHttp.create { preconfigured = okHttpClient }, baseUrl) {
            install(AuthHeaderPlugin(authDataStore))
        }

    @Provides
    fun provideConferenceSettings(): ConferenceSettings = ConferenceSettings(websocketUrl = BuildConfig.WEBSOCKET_URL)
}
