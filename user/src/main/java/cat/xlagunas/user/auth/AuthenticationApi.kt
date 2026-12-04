package cat.xlagunas.user.auth

import cat.xlagunas.user.UserDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

interface AuthenticationApi {
    @PUT("/user/")
    suspend fun registerUser(
        @Body userDto: UserDto,
    )

    @GET("/user/")
    suspend fun getUser(): UserDto

    @POST("/auth/")
    suspend fun loginUser(
        @Body authCredentials: AuthDto,
    ): AuthTokenDto

    @GET("/refresh/")
    suspend fun refreshUserToken(): AuthTokenDto
}
