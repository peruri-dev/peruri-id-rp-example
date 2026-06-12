package id.peruri.client.peruriid




//
import android.R.attr.path
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import id.peruri.client.peruriid.core.SsoConfig
import id.peruri.client.peruriid.data.repository.SsoRepository
import id.peruri.client.peruriid.viewmodel.SsoViewModel
import kotlinx.coroutines.delay

// letakkan di file yang sama, tapi di luar fungsi
enum class UiState {
    Viewing,
    AwaitingCallback,
    Error
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeruriIdWebViewScreen(
    startUrl: String,
    onClose: () -> Unit,
    onDeepLink: (Uri) -> Unit,
) {

    val context = LocalContext.current
    val vm: SsoViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val repository = SsoRepository(context)
            return SsoViewModel(repository) as T
        }
    })

    // 🔒 cegah trigger ganda ketika callback datang berkali-kali
    var callbackConsumed by remember { mutableStateOf(false) }

   // val detail by vm.resultDetail.collectAsState()
    val error  by vm.error.collectAsState()

//    LaunchedEffect(detail) {
//        if (detail != null) {
//            Log.d("SSO", "Result OK → navigate result screen")
//            onNavigateResult()
//        }
//    }
    LaunchedEffect(error) {
        if (!error.isNullOrBlank()) {
            Log.e("SSO", "Error ambil result: $error")
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    // --- WebView & progress ---
    var mainWebView by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }

    // --- UI state machine ---
    //enum class UiState { Viewing, AwaitingCallback, Error }

    var uiState by remember { mutableStateOf(UiState.Viewing) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // --- Loader smoothing: debounce start & min show duration ---
    val showLoader by rememberLoaderSmoothing(
        isRequested = uiState == UiState.AwaitingCallback,
        startDebounceMs = 120,      // tunda sebentar sebelum tampil (anti kedip)
        minShowMs = 500             // minimal tampil agar transisi terasa mulus
    )

    Scaffold(
        topBar = { /* optional AppBar */ }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {

            // Host untuk WebView
            AndroidView(
                factory = { FrameLayout(it) },
                modifier = Modifier
                    .fillMaxSize()
                    // saat menunggu callback: block input + sedikit dim tanpa menambah "layer" baru
                    .then(
                        if (uiState == UiState.AwaitingCallback)
                            Modifier
                                .alpha(0.60f)
                                .pointerInput(Unit) { /* consume all events */ }
                        else Modifier
                    ),
                update = { host ->
                    if (mainWebView == null) {
                        val wv = WebView(host.context).apply {
                            settings.userAgentString = "peruri-id-rp"
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.setSupportMultipleWindows(true)
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)

                                    // Cara 1: ambil userAgent via callback (tanpa alert)
                                    view?.evaluateJavascript("navigator.userAgent") { uaJson ->
                                        // hasil dikirim sebagai string JSON-quoted, contoh: "\"Mozilla/5.0 ...\""
                                        Log.d("WebView", "UA = $uaJson")
                                    }
                                    canGoBack = this@apply.canGoBack()
                                }

                                override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                    val u = req?.url ?: return false
                                    return handleUrl(
                                        this@apply,
                                        u,
                                        onDeepLink = { uri ->
                                            uiState = UiState.Viewing
                                            onDeepLink(uri)
                                        },
                                        onAwaitingChange = { awaiting ->
                                            uiState = if (awaiting) UiState.AwaitingCallback else UiState.Viewing
                                        },
                                        onFailure = { msg ->
                                            errorText = msg
                                            uiState = UiState.Error
                                        },
                                        onClose = {
                                            uiState = UiState.Viewing
                                            onClose()
                                        },
                                        ssoVM = vm
                                    )
                                }

                                @Deprecated("String overload")
                                override fun shouldOverrideUrlLoading(v: WebView?, url: String?): Boolean {
                                    val u = url?.let(Uri::parse) ?: return false
                                    return handleUrl(
                                        this@apply,
                                        u,
                                        onDeepLink = { uri ->
                                            uiState = UiState.Viewing
                                            onDeepLink(uri)
                                        },
                                        onAwaitingChange = { awaiting ->
                                            uiState = if (awaiting) UiState.AwaitingCallback else UiState.Viewing
                                        },
                                        onFailure = { msg ->
                                            errorText = msg
                                            uiState = UiState.Error
                                        },
                                        onClose = {
                                            uiState = UiState.Viewing
                                            onClose()
                                        },
                                        ssoVM = vm
                                    )
                                }
                            }
                            loadUrl(startUrl)
                        }
                        host.addView(
                            wv,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                        mainWebView = wv
                    }
                }
            )

            // Progress tipis untuk load halaman biasa (jangan tampil saat menunggu callback)
            AnimatedVisibility(
                visible = (progress in 1..99) && uiState == UiState.Viewing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // Crossfade overlay loading vs error (satu layer saja → no stack feel)
            Crossfade(
                targetState = when {
                    uiState == UiState.Error -> "error"
                    showLoader -> "loader"
                    else -> "none"
                },
                label = "overlay"
            ) { state ->
                when (state) {
                    "loader" -> Box(
                        Modifier
                            .fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(10.dp))
                            Text("Memproses…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    "error" -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Terjadi kesalahan", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(errorText.orEmpty(), style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = {
                                errorText = null
                                uiState = UiState.Viewing
                                mainWebView?.reload()
                            }) { Text("Coba Lagi") }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    BackHandler(enabled = canGoBack && uiState == UiState.Viewing) {
        mainWebView?.let { if (it.canGoBack()) it.goBack() }
    }
}

/** Smoothing helper: nunggu sedikit sebelum show, dan tahan minimal X ms supaya halus */
@Composable
private fun rememberLoaderSmoothing(
    isRequested: Boolean,
    startDebounceMs: Long,
    minShowMs: Long
): State<Boolean> {
    val shown = remember { mutableStateOf(false) }
    var startTimestamp by remember { mutableStateOf(0L) }

    LaunchedEffect(isRequested) {
        if (isRequested) {
            // debounce sebelum tampil
            delay(startDebounceMs)
            if (isRequested) {
                shown.value = true
                startTimestamp = System.currentTimeMillis()
            }
        } else {
            // pastikan tampil minimal minShowMs
            val elapsed = System.currentTimeMillis() - startTimestamp
            val remain = minShowMs - elapsed
            if (shown.value && remain > 0) delay(remain)
            shown.value = false
            startTimestamp = 0L
        }
    }
    return shown
}

// =====================
// URL handler (halus + callback hooks)
// =====================
@OptIn(ExperimentalMaterial3Api::class)
private fun handleUrl(
    webView: WebView,
    uri: Uri,
    onDeepLink: (Uri) -> Unit,
    onAwaitingChange: (Boolean) -> Unit,
    onFailure: (String) -> Unit,
    onClose: () -> Unit,
    ssoVM : SsoViewModel,
): Boolean {
    val scheme = (uri.scheme ?: "").lowercase()
    val host = (uri.host ?: "").lowercase()
    Log.d("SSO", "URL = $scheme | $host")

    // Keluar ke app lain → mulai "awaiting"
    fun launch(extIntent: Intent): Boolean = try {
        onAwaitingChange(true)
        webView.context.startActivity(extIntent)
        true
    } catch (e: ActivityNotFoundException) {
        onAwaitingChange(false)
        onFailure("Aplikasi penangan tidak ditemukan.")
        true
    } catch (e: Exception) {
        onAwaitingChange(false)
        onFailure("Gagal membuka aplikasi (${e.message}).")
        true
    }

    if (scheme in SsoConfig.deepLinkSchemes) {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launch(intent)
    }

    val error = uri.getQueryParameter("error")
    if (error == "rejected_by_user") {
        val act = (webView.context as? Activity)
        act?.runOnUiThread {
            AlertDialog.Builder(act)
                .setTitle("Akses Dibatalkan")
                .setMessage("Persetujuan akses dibatalkan, silakan coba lagi untuk melanjutkan proses.")
                .setPositiveButton("Coba Lagi") { d, _ ->
                    d.dismiss()
                    onClose()
                }
                .setNegativeButton("Batal") { d, _ ->
                    d.dismiss()
                }
                .setCancelable(false)
                .show()
        }
        return true
    }

    if (scheme == "peruriid-client-rp" && host == "callback") {
        onAwaitingChange(false)

        // Baca error dari query
        val err  = uri.getQueryParameter("error")
        val desc = uri.getQueryParameter("error_description")

        if (err == "rejected_by_user") {
            val act = (webView.context as? Activity)
            act?.runOnUiThread {

                val dialog = AlertDialog.Builder(act)
                    .setTitle("Akses Dibatalkan")
                    .setMessage("Persetujuan akses dibatalkan, silakan coba lagi untuk melanjutkan proses.")
                    .setPositiveButton("Coba Lagi") { d, _ ->
                        d.dismiss()
                        onClose()
                    }
                    .create()
                dialog.setCanceledOnTouchOutside(false)
                dialog.setCancelable(false)
                dialog.show()

            }
            return true
        }

        onDeepLink(uri)
        return true
    }

    // ✅ NEW: Callback via HTTPS (server redirect) → treat as callback juga
    if ((scheme == "http" || scheme == "https")
        && host == SsoConfig.callbackHost
        && (uri.path ?: "").startsWith("/api/sso/callback")
    ) {
        onAwaitingChange(false)

        val err  = uri.getQueryParameter("error")
        val desc = uri.getQueryParameter("error_description")
        if (!err.isNullOrBlank()) {
            Log.e("SSO", "HTTPS callback error=$err")
        }

        Log.d("SSO", "HTTPS callback received")

        ssoVM.hitCallbackUrl(webView.context, uri) { deepUri ->
            onDeepLink(deepUri)
        }

        return true
    }


    if (scheme == "intent") {
        return try {
            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pm = webView.context.packageManager
            if (intent.resolveActivity(pm) != null) launch(intent)
            else {
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (!fallback.isNullOrBlank()) {
                    webView.loadUrl(fallback); true
                } else true
            }
        } catch (e: Exception) {
            Log.e("SSO", "intent:// failed: ${e.message}")
            onFailure("intent:// gagal (${e.message})"); true
        }
    }

    if (scheme == "http" || scheme == "https") return false

    // custom scheme lain
    return try {
        val i = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launch(i)
    } catch (e: Exception) {
        Log.e("SSO", "custom scheme failed: ${e.message}")
        onFailure("Custom scheme gagal (${e.message})"); true
    }
}

private fun processSsoCallback(
    context: Context,
    uri: Uri,
    ssoVm: SsoViewModel
) {
    Log.d("SSO", "processSsoCallback: received callback")

    ssoVm.fetchSsoResult(context)

}

//
//@OptIn(ExperimentalMaterial3Api::class)
//@Composable
//fun PeruriIdWebViewScreen(
//    startUrl: String,
//    onClose: () -> Unit,
//    onDeepLink: (Uri) -> Unit
//) {
//    var mainWebView by remember { mutableStateOf<WebView?>(null) }
//    var progress by remember { mutableIntStateOf(0) }
//    var canGoBack by remember { mutableStateOf(false) }
//
//    // NEW: state untuk loading menunggu callback
//    var awaitingCallback by remember { mutableStateOf(false) }
//    var timeoutSeconds by remember { mutableIntStateOf(60) } // opsional: hitung mundur
//
//    // NEW: timeout otomatis saat menunggu callback
//    LaunchedEffect(awaitingCallback) {
//        if (awaitingCallback) {
//            timeoutSeconds = 60
//            while (timeoutSeconds > 0 && awaitingCallback) {
//                delay(1000)
//                timeoutSeconds--
//            }
//            // timeout habis & masih menunggu → hentikan menunggu
//            if (awaitingCallback) awaitingCallback = false
//        }
//    }
//
//    Scaffold(
//        topBar = {
////            TopAppBar(
////                title = { Text("Peruri ID") },
////                navigationIcon = {
////                    IconButton(onClick = onClose) {
////                        Icon(Icons.Default.Close, contentDescription = "Close")
////                    }
////                }
////            )
//        }
//    ) { padding ->
//
//        Box(Modifier.fillMaxSize().padding(padding)) {
//
//            // container untuk child window (target=_blank)
//            AndroidView(factory = { FrameLayout(it) }, modifier = Modifier.fillMaxSize()) { host ->
//
//                // tambahkan WebView utama
//                if (mainWebView == null) {
//                    val ctx = host.context
//                    val wv = WebView(ctx).apply {
//                        settings.javaScriptEnabled = true
//                        settings.domStorageEnabled = true
//                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
//
//                        // penting untuk window.open / target="_blank"
//                        settings.setSupportMultipleWindows(true)
//                        settings.javaScriptCanOpenWindowsAutomatically = true
//
//                        CookieManager.getInstance().setAcceptCookie(true)
//                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
//
//                        webChromeClient = object : WebChromeClient() {
//                            override fun onCreateWindow(
//                                view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?
//                            ): Boolean {
//                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
//                                transport.webView = this@apply    // arahkan window baru ke WebView ini
//                                resultMsg.sendToTarget()
//                                return true
//                            }
//
//                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
//                                progress = newProgress
//                            }
//                        }
//
//                        webViewClient = object : WebViewClient() {
//                            override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
//                                val u = req?.url ?: return false
//                                return handleUrl(
//                                    this@apply,
//                                    u,
//                                    onDeepLink = onDeepLink,
//                                    onAwaitingChange = { awaitingCallback = it }
//                                )
//                            }
//                            @Deprecated("String overload")
//                            override fun shouldOverrideUrlLoading(v: WebView?, url: String?): Boolean {
//                                val u = url?.let(Uri::parse) ?: return false
//                                return handleUrl(
//                                    this@apply,
//                                    u,
//                                    onDeepLink = onDeepLink,
//                                    onAwaitingChange = { awaitingCallback = it }
//                                )
//                            }
//
//                            override fun onPageFinished(view: WebView?, url: String?) {
//                                canGoBack = this@apply.canGoBack()
//                            }
//                        }
//
//                        loadUrl(startUrl)
//                    }
//
//                    host.addView(
//                        wv,
//                        FrameLayout.LayoutParams(
//                            FrameLayout.LayoutParams.MATCH_PARENT,
//                            FrameLayout.LayoutParams.MATCH_PARENT
//                        )
//                    )
//                    mainWebView = wv
//                }
//            }
//
//            // progress tipis saat load halaman normal
//            if (progress in 1..99 && !awaitingCallback) {
//                LinearProgressIndicator(
//                progress = { progress / 100f },
//                modifier = Modifier.fillMaxWidth(),
//                color = ProgressIndicatorDefaults.linearColor,
//                trackColor = ProgressIndicatorDefaults.linearTrackColor,
//                strokeCap = ProgressIndicatorDefaults.LinearStrokeCap,
//                )
//            }
//
//            // NEW: overlay loading saat menunggu callback
//            if (awaitingCallback) {
//                Surface(
//                    Modifier.fillMaxSize(),
//                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
//                ) {}
//                Box(
//                    Modifier.fillMaxSize(),
//                    contentAlignment = Alignment.Center
//                ) {
//                    Column(
//                        horizontalAlignment = Alignment.CenterHorizontally
//                    ) {
//                        CircularProgressIndicator()
//                        Spacer(Modifier.height(12.dp))
//                        Text("Menunggu konfirmasi dari Peruri ID…")
//                        Spacer(Modifier.height(6.dp))
//                        Text(
//                            "Timeout otomatis dalam ${timeoutSeconds}s",
//                            style = MaterialTheme.typography.bodySmall
//                        )
//                        Spacer(Modifier.height(12.dp))
//                        TextButton(
//                            onClick = { awaitingCallback = false } // user batal, kembali ke WebView
//                        ) { Text("Batal") }
//                    }
//                }
//            }
//        }
//    }
//
//    // Back handling untuk goBack di WebView (non-aktif saat menunggu callback)
//    BackHandler(enabled = canGoBack && !awaitingCallback) {
//        mainWebView?.let { if (it.canGoBack()) it.goBack() }
//    }
//}
//
//// =====================
//// URL handler (diubah)
//// =====================
//private fun handleUrl(
//    webView: WebView,
//    uri: Uri,
//    onDeepLink: (Uri) -> Unit,
//    onAwaitingChange: (Boolean) -> Unit
//): Boolean {
//    val scheme = (uri.scheme ?: "").lowercase()
//    val host = (uri.host ?: "").lowercase()
//    Log.d("WV-NAV", "URL = $uri")
//
//    // 1) Deep link ke Peruri ID → mulai menunggu callback
//    if (scheme == "peruriid-dev") {
//        Log.d("WV-NAV", "→ Deep link terdeteksi: $uri")
//        return try {
//            onAwaitingChange(true)           // <--- mulai loading
//            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
//                addCategory(Intent.CATEGORY_BROWSABLE)
//                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
//            }
//            webView.context.startActivity(intent)
//            true
//        } catch (e: ActivityNotFoundException) {
//            onAwaitingChange(false)
//            Log.w("WV-NAV", "Handler tidak ditemukan untuk $uri")
//            Toast.makeText(webView.context, "Aplikasi Peruri ID tidak terinstall.", Toast.LENGTH_LONG).show()
//            true
//        } catch (e: Exception) {
//            onAwaitingChange(false)
//            Log.e("WV-NAV", "Gagal membuka deep link: ${e.message}")
//            Toast.makeText(webView.context, "Terjadi kesalahan saat membuka aplikasi.", Toast.LENGTH_SHORT).show()
//            true
//        }
//    }
//
//    // 2) Callback kembali ke app client → hentikan loading & teruskan ke handler
//    if (scheme == "peruriid-client-rp" && host == "callback") {
//        Log.d("WV-NAV", "→ callback ke app client")
//        onAwaitingChange(false)              // <--- stop loading
//        onDeepLink(uri)
//        return true
//    }
//
//    // 3) intent:// juga bisa memicu keluar → anggap menunggu
//    if (scheme == "intent") {
//        return try {
//            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
//                addCategory(Intent.CATEGORY_BROWSABLE)
//                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
//            }
//            val pm = webView.context.packageManager
//            if (intent.resolveActivity(pm) != null) {
//                onAwaitingChange(true)       // <--- mulai loading
//                webView.context.startActivity(intent)
//                true
//            } else {
//                val fallback = intent.getStringExtra("browser_fallback_url")
//                if (!fallback.isNullOrBlank()) {
//                    webView.loadUrl(fallback); true
//                } else true
//            }
//        } catch (e: Exception) {
//            onAwaitingChange(false)
//            Log.w("WV-NAV", "intent:// failed: ${e.message}"); true
//        }
//    }
//
//    if (scheme == "http" || scheme == "https") return false
//
//    // 4) custom scheme lain
//    return try {
//        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
//            addCategory(Intent.CATEGORY_BROWSABLE)
//            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
//        }
//        onAwaitingChange(true)               // <--- mulai loading (keluar app)
//        webView.context.startActivity(intent)
//        true
//    } catch (e: ActivityNotFoundException) {
//        onAwaitingChange(false)
//        Log.w("WV-NAV", "No handler for $uri"); true
//    } catch (e: Exception) {
//        onAwaitingChange(false)
//        Log.w("WV-NAV", "custom scheme failed: ${e.message}"); true
//    }
//}