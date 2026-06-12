package id.peruri.client.peruriid.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.peruri.client.peruriid.core.network.NetSessionManager
import id.peruri.client.peruriid.data.model.InitSsoResponse
import id.peruri.client.peruriid.data.model.ResultSsoResponse
import id.peruri.client.peruriid.data.model.SsoApiError
import id.peruri.client.peruriid.data.model.SsoResult
import id.peruri.client.peruriid.data.repository.SsoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import androidx.core.net.toUri
import id.peruri.clarity.core.auth.tokenBearer
import id.peruri.client.peruriid.data.model.AuthResponse

class SsoViewModel (
    private val repository: SsoRepository
): ViewModel() {

    val isProcessing = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    private val _authResult = MutableStateFlow<AuthResponse?>(null)
    val authResult: StateFlow<AuthResponse?> = _authResult

    private val _resultInit = MutableStateFlow<InitSsoResponse?>(null)
    val resultInit: StateFlow<InitSsoResponse?> = _resultInit

    private val _resultDetail = MutableStateFlow<ResultSsoResponse?>(null)
    val resultDetail: StateFlow<ResultSsoResponse?> = _resultDetail

    fun authSsoViewModel(context: Context, mode: String) {
        viewModelScope.launch {
            Log.d("SSO", "authSsoViewModel: mode=$mode")
            isProcessing.value = true
            error.value = null

            val response = repository.authRepo(mode)

            if (response.isSuccess) {
                val data = response.getOrNull()

                _authResult.value = data?.let {

                    val session = NetSessionManager(context)
                    session.saveState(it.state)
                    session.saveToken(it.token)
                    session.saveSessionId(it.sessionId)

                    AuthResponse(
                        schema = mode,
                        sessionId = it.sessionId,
                        state = it.state,
                        token = it.token,
                        authUrl = it.authUrl
                    )
                }
            } else {
                val ex = response.exceptionOrNull()
                val msg = ex?.message ?: "Unknown error"
                error.value = msg
                Log.e("SSO", "authSsoViewModel: failed → $msg", ex)
            }

            isProcessing.value = false
        }
    }

//    fun initSsoViewModel(context: Context) {
//        viewModelScope.launch {
//            Log.d("SSO", "initSsoViewModel: mulai init...")
//            isProcessing.value = true
//            error.value = null
//
//            val response = repository.initSsoRepo()
//            Log.d("SSO", "initSsoViewModel: response = $response")
//
//            if (response.isSuccess) {
//                val data = response.getOrNull()
//                Log.d("SSO", "initSsoViewModel: success, data = $data")
//
//                _resultInit.value = data?.let {
//                    Log.d("SSO", "initSsoViewModel: save state=${it.state}, verifier=${it.code_verifier}")
//
//                    val session = NetSessionManager(context)
//                    session.saveState(it.state)
//                    session.saveVerifier(it.code_verifier)
//                    session.saveToken(it.token)
//                    session.saveSessionId(it.session_id)
//
//                    InitSsoResponse(
//                        session_id = it.session_id,
//                        state = it.state,
//                        code_verifier = it.code_verifier,
//                        token = it.token
//                    )
//                }
//            } else {
//                val ex = response.exceptionOrNull()
//                val msg = ex?.message ?: "Unknown error"
//                error.value = msg
//                Log.e("SSO", "initSsoViewModel: gagal init → $msg", ex)
//            }
//
//            isProcessing.value = false
//            Log.d("SSO", "initSsoViewModel: selesai")
//        }
//    }

    fun hitCallbackUrl(
        context: Context,
        uri: Uri,
        onDeepLink: (Uri) -> Unit
    ) {
        val client = OkHttpClient()

        val request = Request.Builder()
            .url(uri.toString())
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e("SSO", "callback request failed: ${e.message}", e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    when (it.code) {
                        302 -> {
                            val location = it.header("Location")
                            Log.d("SSO", "callback redirect → Location=$location")

                            location?.let { loc ->
                                try {
                                    val deepUri = loc.toUri()
                                    (context as? Activity)?.runOnUiThread {
                                        onDeepLink(deepUri)
                                    }
                                } catch (e: Exception) {
                                    Log.e("SSO", "failed to parse redirect uri: $loc", e)
                                }
                            }
                        }
                        in 200..299 -> {
                            Log.d("SSO", "callback succeeded (HTTP ${it.code})")
                        }
                        else -> {
                            Log.e("SSO", "callback failed: HTTP ${it.code}")
                        }
                    }
                }
            }
        })
    }

    fun fetchSsoResult(context: Context) {
        viewModelScope.launch {

            isProcessing.value = true
            error.value = null

            val session = NetSessionManager(context)
            val sessionId = session.getSessionId()

            if (sessionId.isNullOrBlank()) {
                error.value = "Session ID belum tersedia"
                isProcessing.value = false
                return@launch
            }

            try {
                val res = repository.getSsoResultRepo(sessionId)

                res.fold(
                    onSuccess = { data ->
                        _resultDetail.value = data
                    },
                    onFailure = { t ->
                        val ex = t as? SsoApiError
                        val msg = ex?.message ?: t.message ?: "Unknown error"
                        Log.e("SSO", "fetchSsoResult: failed → $msg", t)
                        error.value = msg
                    }
                )
            } catch (e: Exception) {
                Log.e("SSO", "fetchSsoResult: exception", e)
                error.value = e.message ?: "Unknown error"
            }

            isProcessing.value = false
        }
    }

}