package cat.xlagunas.viv.dagger

import android.app.Application
import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthHeaderPlugin
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dagger.Module
import dagger.Provides
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
class NetworkModule {
    @Provides
    fun provideGson(): Gson {
        return GsonBuilder().create()
    }

    @Provides
    fun provideRetrofit(
        gson: Gson,
        client: OkHttpClient,
        @BaseUrl baseUrl: String,
    ): Retrofit {
        return HttpClientFactory.retrofit(baseUrl, client, gson)
    }

    @Provides
    fun provideOkiHttpClient(
        application: Application,
        authInterceptor: AuthHeaderInterceptor,
    ): OkHttpClient {
        val interceptor = HttpLoggingInterceptor()
        interceptor.level = HttpLoggingInterceptor.Level.BASIC

        return HttpClientFactory.okHttpClient(
            listOf(
                interceptor,
                ChuckerInterceptor.Builder(application).build(),
                authInterceptor,
            ),
        )
    }

    @Provides
    @Singleton
    fun provideHttpClient(
        application: Application,
        authDataStore: AuthDataStore,
        @BaseUrl baseUrl: String,
    ): HttpClient {
        val interceptor = HttpLoggingInterceptor()
        interceptor.level = HttpLoggingInterceptor.Level.BASIC

        val engine =
            OkHttp.create {
                preconfigured =
                    HttpClientFactory.okHttpClient(
                        listOf(
                            interceptor,
                            ChuckerInterceptor.Builder(application).build(),
                        ),
                    )
            }
        return HttpClientFactory.ktorClient(engine, baseUrl) {
            install(AuthHeaderPlugin(authDataStore))
        }
    }
}
