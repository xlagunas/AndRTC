package cat.xlagunas.user

import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import io.ktor.client.HttpClient

@BindingContainer
class UserModule {
    @Provides
    fun provideRegisterApi(client: HttpClient): AuthenticationApi = AuthenticationApi(client)

    @Provides
    fun provideRegisterRepository(authenticationRepository: AuthenticationRepositoryImpl): AuthenticationRepository {
        return authenticationRepository
    }
}
