package id.peruri.client.peruriid.core.network


import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class NetSessionManager(context: Context) {

    companion object {
        private const val PREF_NAME = "network_session_prefs"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_STATE = "oidc_state"
        private const val KEY_VERIFIER = "oidc_code_verifier"
    }

    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            PREF_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun saveDeviceId(deviceId: String) {
        prefs.edit { putString(KEY_DEVICE_ID, deviceId) }
    }

    fun getDeviceId(): String? = prefs.getString(KEY_DEVICE_ID, null)

    fun saveSessionId(sessionId: String) {
        prefs.edit { putString(KEY_SESSION_ID, sessionId) }
    }

    fun getSessionId(): String? = prefs.getString(KEY_SESSION_ID, null)

    fun saveToken(token: String) {
        prefs.edit { putString(KEY_ACCESS_TOKEN, token) }
    }

    fun getToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    fun saveState(state: String) {
        prefs.edit { putString(KEY_STATE, state) }
    }

    fun getState(): String? = prefs.getString(KEY_STATE, null)

    fun saveVerifier(verifier: String) {
        prefs.edit { putString(KEY_VERIFIER, verifier) }
    }

    fun getVerifier(): String? = prefs.getString(KEY_VERIFIER, null)

    fun clear() {
        prefs.edit { clear() }
    }
}
