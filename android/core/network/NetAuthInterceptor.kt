package id.peruri.client.peruriid.core.network

import android.content.Context
import android.provider.Settings
import okhttp3.Interceptor
import okhttp3.Response


class NetAuthInterceptor(
    private val context: Context,
    private val sessionManager: NetSessionManager,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()

        val deviceId = sessionManager.getDeviceId().orEmpty().ifBlank {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN_DEVICE"
        }
        val sessionId = sessionManager.getSessionId().orEmpty()
        val token = sessionManager.getToken().orEmpty()

        builder.header("X-Device-ID", deviceId)
        if (sessionId.isNotBlank()) builder.header("X-Session-ID", sessionId)
        if (token.isNotBlank()) builder.header("Authorization", "Bearer $token")

        val request = builder.build()

        val t0 = System.nanoTime()
        val response = chain.proceed(request)
        val t1 = System.nanoTime()

        val tookMs = (t1 - t0) / 1_000_000
        val tokenPreview = if (token.length > 8) "${token.take(4)}...${token.takeLast(4)}" else "****"
        android.util.Log.d("HTTP",
            "--> ${request.method} ${request.url} (${tookMs}ms) token=$tokenPreview"
        )

        return response
    }
}