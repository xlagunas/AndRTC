package cat.xlagunas.viv.di

import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.push.PushTokenProvider
import cat.xlagunas.user.social.SocialSignInFactory
import cat.xlagunas.user.social.SocialSignOut
import cat.xlagunas.viv.BuildConfig
import cat.xlagunas.viv.e2e.E2ePushTokenProvider
import cat.xlagunas.viv.e2e.E2eSocialSignIn
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
class VariantModule {
    @Provides
    @BaseUrl
    fun provideBaseUrl(): String = BuildConfig.E2E_BACKEND_URL

    @Provides
    fun providePushTokenProvider(pushTokenProvider: E2ePushTokenProvider): PushTokenProvider {
        return pushTokenProvider
    }

    @Provides
    fun provideSocialSignInFactory(): SocialSignInFactory = E2eSocialSignIn()

    /** The fake Google keeps no account to forget. */
    @Provides
    fun provideSocialSignOut(): SocialSignOut = SocialSignOut { }
}
