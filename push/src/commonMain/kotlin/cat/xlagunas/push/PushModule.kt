package cat.xlagunas.push

import cat.xlagunas.core.push.ChannelId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import io.ktor.client.HttpClient

@BindingContainer
class PushModule {
    @Provides
    fun providePushTokenRepository(pushTokenRepository: PushTokenRepositoryImpl): PushTokenRepository {
        return pushTokenRepository
    }

    @Provides
    fun providePushTokenApi(client: HttpClient): PushTokenApi {
        return PushTokenApi(client)
    }

    @Provides
    @ChannelId
    fun provideNotificationChannelId(): String {
        return "CALL_CHANNEL_ID"
    }
}
