package cat.xlagunas.core.network

import com.google.gson.Gson
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Builds the HTTP stack used by the app, so production and tests share one configuration.
 */
object HttpClientFactory {
    fun okHttpClient(interceptors: List<Interceptor>): OkHttpClient =
        OkHttpClient.Builder()
            .apply { interceptors.forEach { addInterceptor(it) } }
            .build()

    fun retrofit(
        baseUrl: String,
        client: OkHttpClient,
        gson: Gson,
    ): Retrofit =
        Retrofit.Builder()
            .addConverterFactory(GsonConverterFactory.create(gson))
            .client(client)
            .baseUrl(baseUrl)
            .build()

    /**
     * The shared JSON configuration of every Ktor client.
     *
     * The settings mirror Gson: unknown keys are ignored, nulls are omitted on encode, missing
     * nullable fields decode to null and defaults are encoded.
     *
     * One known difference: a missing non-null field without a default, or an explicit `null`
     * for a non-null field, throws `SerializationException` (Gson silently set null). DTOs
     * migrated from Gson must therefore declare such fields nullable or give them defaults.
     */
    val json: Json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
        }

    /**
     * Ktor client on [engine]; [baseUrl] gets a trailing slash so relative paths are appended
     * to it, while paths starting with `/` resolve against the host root.
     */
    fun ktorClient(
        engine: HttpClientEngine,
        baseUrl: String,
        configure: HttpClientConfig<*>.() -> Unit = {},
    ): HttpClient =
        HttpClient(engine) {
            expectSuccess = true
            install(ContentNegotiation) { json(json) }
            defaultRequest { url(withTrailingSlash(baseUrl)) }
            configure()
        }

    private fun withTrailingSlash(url: String): String = if (url.endsWith("/")) url else "$url/"
}
