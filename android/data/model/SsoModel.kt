package id.peruri.client.peruriid.data.model

import android.net.Uri
import com.nimbusds.jose.shaded.gson.annotations.SerializedName
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

data class TokenResponse(
    val access_token: String? = null,
    val refresh_token: String? = null,
    val id_token: String? = null,
    val token_type: String? = null,
    val expires_in: Long? = null,
    val enc: Boolean? = null    // kalau server ikut kirim flag ini
)

data class OAuthError(
    val error: String? = null,
    val error_description: String? = null
)

data class SsoResult(
    val accessToken: String?,
    val refreshToken: String?,
    val name: String?,
    val email: String?,
    val nik: String?,
    val phone: String?,
    val peruriId: String?
)

data class InitSsoResponse(
    val session_id: String,
    val state: String,
    //val code_verifier: String,
    val token: String
)

// --- Result Response ---
data class ResultSsoResponse(
    val nik: String,
    val peruri_id: String,
    val name: String,
    val phone: String,
    val email: String,
    val dob: String,
    val aal: Int,
    val access_token: String,
    val refresh_token: String
)

data class SsoApiError(
    val code: Int,
    val status: String,
    override val message: String
) : Exception(message)



// ========================================
// AUTH RESPONSE
// ========================================

@JsonClass(generateAdapter = true)

data class AuthResponse(
    @Json(name = "\$schema")
    val schema: String? = null,
    @Json(name = "auth_url")
    val authUrl: String,
    @Json(name = "session_id")
    val sessionId: String,
    @Json(name = "state")
    val state: String,
    @Json(name = "token")
    val token: String
)

data class AuthRequest(
    val uri: Uri,
    val token: String,
    val sessionId: String,
    val state: String
)