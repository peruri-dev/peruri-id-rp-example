package id.peruri.client.peruriid.data.api

import id.peruri.client.peruriid.data.model.AuthResponse
import id.peruri.client.peruriid.data.model.InitSsoResponse
import id.peruri.client.peruriid.data.model.ResultSsoResponse
import id.peruri.client.peruriid.data.model.TokenResponse
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SsoApi {

    @GET("sso/result/{sessionId}")
    suspend fun getResultSSO(
        @Path("sessionId") sessionId: String,
    ): Response<ResultSsoResponse>

    @GET("sso/auth")
    suspend fun getAuth(
        @Query("mode")
        mode: String
    ): Response<AuthResponse>

}