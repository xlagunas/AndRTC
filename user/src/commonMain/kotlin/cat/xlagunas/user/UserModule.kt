package cat.xlagunas.user

import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import cat.xlagunas.user.social.SocialApi
import cat.xlagunas.user.social.SocialRepository
import cat.xlagunas.user.social.SocialRepositoryImpl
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

    @Provides
    fun provideSocialApi(client: HttpClient): SocialApi = SocialApi(client)

    @Provides
    fun provideSocialRepository(socialRepository: SocialRepositoryImpl): SocialRepository = socialRepository
}
