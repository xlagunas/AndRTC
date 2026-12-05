package cat.xlagunas.user.auth

import cat.xlagunas.core.persistence.AuthDataStore
import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.header

/** Ktor twin of [AuthHeaderInterceptor]: adds the stored token unless the request already has one. */
@Suppress("FunctionName")
fun AuthHeaderPlugin(authDataStore: AuthDataStore): ClientPlugin<Unit> =
    createClientPlugin("AuthHeader") {
        onRequest { request, _ ->
            val name = AuthHeaderInterceptor.AUTH_HEADER
            if (request.headers[name].isNullOrEmpty() && authDataStore.isAuthTokenAvailable()) {
                request.header(name, authDataStore.authToken()!!)
            }
        }
    }
