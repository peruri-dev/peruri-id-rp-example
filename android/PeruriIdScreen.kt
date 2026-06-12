package id.peruri.client.peruriid

import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import id.peruri.clarity.ui.helper.LogHelper
import id.peruri.client.peruriid.core.SsoManager
import id.peruri.client.peruriid.core.SsoMode
import id.peruri.client.peruriid.core.network.NetSessionManager
import id.peruri.client.peruriid.core.openInCustomTab
import id.peruri.client.peruriid.data.repository.SsoRepository
import id.peruri.client.peruriid.viewmodel.SsoViewModel

private val PeruriPrimary = Color(0xFF1C3CE6)
private val CardBorder = Color(0xFFE5E7EB)


@Composable
fun PeruriIdScreen(
    modifierPadding: PaddingValues = PaddingValues(0.dp),
    onLogin: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val vm: SsoViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val repository = SsoRepository(context)
            return SsoViewModel(repository) as T
        }
    })

    val resultInit by vm.resultInit.collectAsState()
    var currentMode by remember { mutableStateOf<SsoMode?>(null) }

    var isButtonLoading by remember { mutableStateOf(false) }

    val authResult by vm.authResult.collectAsState()
    LaunchedEffect(authResult) {
        authResult?.let {
            isButtonLoading = false
            onLogin(it.authUrl.toUri())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(modifierPadding)
            .systemBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 420.dp)
        ) {
            Text(
                text = "PERURI ID",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111827),
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // DEFAULT
                    PeruriIdActionButton(
                        label = "Masuk dengan Peruri ID",
                        loading = isButtonLoading && currentMode == SsoMode.DEFAULT,
                        onClick = {
                            val session = NetSessionManager(context)
                            session.clear()
                            currentMode = SsoMode.DEFAULT
                            isButtonLoading = true
                            vm.authSsoViewModel(context, mode = "identify")
                        }
                    )

                    PeruriIdActionButton(
                        label = "Masuk dengan Peruri ID Secure Verify",
                        loading = isButtonLoading && currentMode == SsoMode.SECURE,
                        onClick = {
                            val session = NetSessionManager(context)
                            session.clear()
                            currentMode = SsoMode.SECURE
                            isButtonLoading = true
                            vm.authSsoViewModel(context, mode = "secure")
                        }
                    )

                    PeruriIdActionButton(
                        label = "Masuk dengan Peruri ID Easy Verify",
                        loading = isButtonLoading && currentMode == SsoMode.EASY,
                        onClick = {
                            val session = NetSessionManager(context)
                            session.clear()
                            currentMode = SsoMode.EASY
                            isButtonLoading = true
                            vm.authSsoViewModel(context, mode = "easy")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PeruriIdActionButton(
    label: String,
    loading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !loading,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PeruriPrimary,
            contentColor = Color.White,
            disabledContainerColor = PeruriPrimary.copy(alpha = 0.6f),
            disabledContentColor = Color.White.copy(alpha = 0.9f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(42.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}


//
//@Composable
//fun PeruriIdScreen(
//    modifierPadding: PaddingValues = PaddingValues(0.dp),
//    onLogin: (Uri) -> Unit = {},
//    onLoginForm: () -> Unit = {},
//    onSecureVerify: () -> Unit = {},
//    onEasyVerify: () -> Unit = {},
//    onOnboardingForm: () -> Unit = {}
//) {
//
//    val context = LocalContext.current
//    val vm: SsoViewModel = viewModel(factory = object : ViewModelProvider.Factory {
//        override fun <T : ViewModel> create(modelClass: Class<T>): T {
//            val repository = SsoRepository(context)
//            return SsoViewModel(repository) as T
//        }
//    })
//
//    val isProcessing by vm.isProcessing.collectAsState()
//    val resultInit by vm.resultInit.collectAsState()
//
//    Log.d("SSO_SSSS", "sdsdsd")
//
//    LaunchedEffect(resultInit) {
//
//        resultInit?.let {
//            val auth = SsoManager.build(SsoMode.DEFAULT, isForm = false)
//            Log.d("SSO_SSSSI", "Init URI: ${auth.uri}")
//            onLogin(auth.uri)
//        }
//    }
//
//
//    Box(
//        modifier = Modifier
//            .fillMaxSize()
//            .padding(modifierPadding)
//            .systemBarsPadding()
//            .imePadding(),
//        contentAlignment = Alignment.Center
//    ) {
//        Column(
//            horizontalAlignment = Alignment.CenterHorizontally,
//            modifier = Modifier
//                .padding(16.dp)
//                .widthIn(max = 420.dp) // biar enak di tablet/desktop
//        ) {
//            // ------ Logo Peruri ID ------
//            // Ganti resource sesuai file logo kamu
//            // Image(
//            //     painter = painterResource(R.drawable.peruri_id_logo),
//            //     contentDescription = "Peruri ID",
//            //     modifier = Modifier
//            //         .height(42.dp)
//            // )
//
//            Text(
//                text = "PERURI ID",
//                fontSize = 22.sp,
//                fontWeight = FontWeight.Bold,
//                color = Color(0xFF111827),
//                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
//            )
//
//            // ------ Card dengan tombol aksi ------
//            Surface(
//                shape = RoundedCornerShape(16.dp),
//                color = Color.White,
//                tonalElevation = 1.dp,
//                border = BorderStroke(1.dp, CardBorder),
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(horizontal = 8.dp)
//            ) {
//                val ctx = LocalContext.current
//
//                Column(
//                    modifier = Modifier
//                        .fillMaxSize()
//                        .padding(modifierPadding)
//                        .systemBarsPadding()
//                        .padding(horizontal = 20.dp, vertical = 24.dp),
//                    horizontalAlignment = Alignment.CenterHorizontally
//                ) {
//                    // … logo & judul …
//
//                    PeruriIdActionButton("Masuk dengan Peruri ID") {
//                        val session = NetSessionManager(context)
//                        session.clear()
//
//                        vm.initSsoViewModel(context)
//                    }
//                    PeruriIdActionButton("Masuk dengan Peruri ID Secure Verify") {
//
//                        val auth = SsoManager.build(SsoMode.SECURE, isForm = false) // -> uri, pkce, state
//                        //SsoPrefs.saveState(ctx, auth.state)
//                        //SsoPrefs.saveVerifier(ctx, auth.pkce.verifier)
//
//                        //onLogin(auth.uri)
//                        //openInCustomTab(ctx, auth.uri)
////
////                        val (uri, pkce) = SsoManager.build(SsoMode.SECURE)
////                        // simpan pkce.verifier + state
////                        openInCustomTab(ctx, uri)
//                    }
//                    PeruriIdActionButton("Masuk dengan Peruri ID Easy Verify") {
//
//                        val auth = SsoManager.build(SsoMode.EASY, isForm = false) // -> uri, pkce, state
//                        //SsoPrefs.saveState(ctx, auth.state)
//                        //SsoPrefs.saveVerifier(ctx, auth.pkce.verifier)
//
//                        //onLogin(auth.uri)
//                        openInCustomTab(ctx, auth.uri)
////
////
////                        val (uri, pkce) = SsoManager.build(SsoMode.EASY)
////                        // simpan pkce.verifier + state
////                        openInCustomTab(ctx, uri)
//                    }
//                }
//            }
//
//            Spacer(Modifier.height(20.dp))
//
//            Text(
//                text = "Pilih metode yang ingin diuji. Semua opsi aman dan terintegrasi.",
//                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF6B7280)),
//                textAlign = TextAlign.Center
//            )
//        }
//    }
//}
//
//@Composable
//private fun PeruriIdActionButton(
//    label: String,
//    onClick: () -> Unit
//) {
//    Button(
//        onClick = onClick,
//        shape = RoundedCornerShape(10.dp),
//        colors = ButtonDefaults.buttonColors(
//            containerColor = PeruriPrimary,
//            contentColor = Color.White
//        ),
//        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
//        modifier = Modifier
//            .fillMaxWidth()
//            .padding(vertical = 6.dp)
//            .height(42.dp)
//    ) {
//        Text(
//            text = label,
//            fontSize = 14.sp,
//            fontWeight = FontWeight.SemiBold,
//            maxLines = 1
//        )
//    }
//}