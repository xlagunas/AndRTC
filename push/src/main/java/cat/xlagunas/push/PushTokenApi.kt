package cat.xlagunas.push

import retrofit2.http.Body
import retrofit2.http.PUT

interface PushTokenApi {
    @PUT("/token/")
    suspend fun addPushToken(
        @Body token: PushTokenDto,
    )
}
