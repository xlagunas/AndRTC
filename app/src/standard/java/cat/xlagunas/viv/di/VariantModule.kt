package cat.xlagunas.viv.di

import android.content.Context
import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.push.FirebasePushTokenSource
import cat.xlagunas.push.PushTokenProvider
import cat.xlagunas.push.PushTokenProviderImpl
import cat.xlagunas.push.PushTokenSource
import cat.xlagunas.user.social.CredentialManagerSignInFactory
import cat.xlagunas.user.social.CredentialManagerSignOut
import cat.xlagunas.user.social.SocialSignInFactory
import cat.xlagunas.user.social.SocialSignOut
import cat.xlagunas.viv.BuildConfig
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
class VariantModule {
    @Provides
    @BaseUrl
    fun provideBaseUrl(): String = BuildConfig.ENDPOINT

    @Provides
    fun providePushTokenProvider(pushTokenProvider: PushTokenProviderImpl): PushTokenProvider {
        return pushTokenProvider
    }

    @Provides
    fun providePushTokenSource(source: FirebasePushTokenSource): PushTokenSource = source

    @Provides
    fun provideSocialSignInFactory(): SocialSignInFactory = CredentialManagerSignInFactory(BuildConfig.GOOGLE_WEB_CLIENT_ID)

    @Provides
    fun provideSocialSignOut(context: Context): SocialSignOut = CredentialManagerSignOut(context)
}
