package cat.xlagunas.push

import cat.xlagunas.core.push.ChannelId
import dagger.Module
import dagger.Provides
import io.ktor.client.HttpClient

@Module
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
