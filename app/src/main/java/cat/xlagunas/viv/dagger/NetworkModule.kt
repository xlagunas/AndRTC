package cat.xlagunas.viv.dagger

import android.app.Application
import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.user.auth.AuthHeaderPlugin
import com.chuckerteam.chucker.api.ChuckerInterceptor
import dagger.Module
import dagger.Provides
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import javax.inject.Singleton

@Module
class NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(application: Application): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .addInterceptor(ChuckerInterceptor.Builder(application).build())
            .build()

    // The OkHttpClient is shared with Socket.IO: never close this HttpClient, it would shut down the shared dispatcher.
    @Provides
    @Singleton
    fun provideHttpClient(
        okHttpClient: OkHttpClient,
        authDataStore: AuthDataStore,
        @BaseUrl baseUrl: String,
    ): HttpClient =
        HttpClientFactory.ktorClient(OkHttp.create { preconfigured = okHttpClient }, baseUrl) {
            install(AuthHeaderPlugin(authDataStore))
        }
}
