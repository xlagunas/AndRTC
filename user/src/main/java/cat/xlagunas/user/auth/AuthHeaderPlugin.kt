package cat.xlagunas.user.auth

import cat.xlagunas.core.persistence.AuthDataStore
import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders

const val AUTH_HEADER = HttpHeaders.Authorization

/** Adds the stored token unless the request already has an `Authorization` header. */
@Suppress("FunctionName")
fun AuthHeaderPlugin(authDataStore: AuthDataStore): ClientPlugin<Unit> =
    createClientPlugin("AuthHeader") {
        onRequest { request, _ ->
            val name = AUTH_HEADER
            if (request.headers[name].isNullOrEmpty() && authDataStore.isAuthTokenAvailable()) {
                request.header(name, authDataStore.authToken()!!)
            }
        }
    }
