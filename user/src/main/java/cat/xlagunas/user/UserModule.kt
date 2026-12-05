package cat.xlagunas.user

import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import dagger.Module
import dagger.Provides
import io.ktor.client.HttpClient

@Module
class UserModule {
    @Provides
    fun provideRegisterApi(client: HttpClient): AuthenticationApi = AuthenticationApi(client)

    @Provides
    fun provideRegisterRepository(authenticationRepository: AuthenticationRepositoryImpl): AuthenticationRepository {
        return authenticationRepository
    }
}
