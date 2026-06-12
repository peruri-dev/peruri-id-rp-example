package id.peruri.client.peruriid.data.repository

import android.content.Context
import android.util.Log
import com.squareup.moshi.Moshi
import id.peruri.client.peruriid.core.SsoConfig
import id.peruri.client.peruriid.core.network.Net
import id.peruri.client.peruriid.data.api.SsoApi
import id.peruri.client.peruriid.data.model.AuthResponse
import id.peruri.client.peruriid.data.model.InitSsoResponse
import id.peruri.client.peruriid.data.model.ResultSsoResponse
import id.peruri.client.peruriid.data.model.SsoApiError
import id.peruri.client.peruriid.data.model.TokenResponse
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit

class SsoRepository(context: Context) {

    private val api: SsoApi by lazy {
        Net.init(context)
        Net.mainService(SsoApi::class.java)
    }

    suspend fun getSsoResultRepo(
        sessionId: String
    ): Result<ResultSsoResponse> {
        return try {

            Log.d("SSO-REPO", "getSsoResultRepo: fetching result")

            val response = api.getResultSSO(
                sessionId = sessionId,
            )

            val fullUrl = response.raw().request.url.toString()
            Log.d("SSO-REPO", "HTTP ${response.code()} ${response.message()} url=$fullUrl")

            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    Result.success(body)
                } else {
                    Log.e("SSO-REPO", "EMPTY_BODY, code=${response.code()}")
                    Result.failure(
                        SsoApiError(
                            response.code(),
                            "EMPTY_BODY",
                            "Response body kosong"
                        )
                    )
                }
            } else {
                val errorStr = response.errorBody()?.string()
                Log.e("SSO-REPO", "HTTP ${response.code()} errorBody=$errorStr")

                val obj = try { JSONObject(errorStr ?: "{}") } catch (_: Exception) { JSONObject() }
                val status  = obj.optString("status")
                val message = obj.optString("message", "HTTP ${response.code()}")

                Result.failure(SsoApiError(response.code(), status, message))
            }
        } catch (e: Exception) {
            Log.e("SSO-REPO", "EXCEPTION: ${e.message}", e)
            Result.failure(SsoApiError(-1, "EXCEPTION", e.message ?: "Unknown error"))
        }
    }
    suspend fun authRepo(
        mode: String
    ): Result<AuthResponse> {
        return try {
            Log.d("SSO", "authRepo: mode=$mode")

            val response = api.getAuth(mode = mode)

            if (response.isSuccessful) {
                response.body()?.let {
                    Result.success(it)
                } ?: Result.failure(
                    SsoApiError(
                        response.code(),
                        "EMPTY_BODY",
                        "Response body kosong"
                    )
                )
            }
            else {
                val errorJson = response.errorBody()?.string()
                Log.e("SSO-AUTH","ERROR = $errorJson")
                val obj = JSONObject(errorJson ?: "{}")
                val status = obj.optString("status")

                val message =
                    obj.optString(
                        "message",
                        "HTTP ${response.code()}"
                    )

                Result.failure(

                    SsoApiError(

                        response.code(),

                        status,

                        message

                    )

                )

            }

        } catch (e: Exception) {

            Log.e(

                "SSO-AUTH",

                "EXCEPTION = ${e.message}",

                e

            )

            Result.failure(

                SsoApiError(

                    -1,

                    "EXCEPTION",

                    e.message ?: "Unknown error"

                )

            )

        }

    }


}