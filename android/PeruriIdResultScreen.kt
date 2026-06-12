package id.peruri.client.peruriid

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import id.peruri.clarity.ui.theme.AppColors
import id.peruri.client.peruriid.data.repository.SsoRepository
import id.peruri.client.peruriid.viewmodel.SsoViewModel

private fun maskTokenShort(s: String?, keep: Int = 10): String {
    if (s.isNullOrBlank()) return "-"
    if (s.length <= keep * 2) return s
    return s.take(keep) + "..." + s.takeLast(keep)
}

private fun copyToClipboard(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeruriIdResultScreen(
    onCloseClick: () -> Unit = {},
    onFinish: () -> Unit = {},
    onLogout: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val scroll = rememberScrollState()

    val activity = ctx as androidx.activity.ComponentActivity
    val vm: SsoViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = SsoRepository(ctx)
                return SsoViewModel(repo) as T
            }
        }
    )

    val detail by vm.resultDetail.collectAsState()
    val error by vm.error.collectAsState()
    val isProcessing by vm.isProcessing.collectAsState()

    val accessToken  = detail?.access_token
    val refreshToken = detail?.refresh_token

    LaunchedEffect(Unit) {
        vm.fetchSsoResult(ctx)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Hasil Masuk") },
                navigationIcon = {
                    IconButton(onClick = onCloseClick) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = AppColors.bgWhite,
                    titleContentColor = AppColors.textBlack
                )
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onLogout,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Keluar")
                }
                Button(
                    onClick = onFinish,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Selesai")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF7F8FA))
                .padding(padding)
                .verticalScroll(scroll)
        ) {
            when {
                isProcessing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
                error != null -> {
                    Text(
                        text = "Gagal: $error",
                        color = Color.Red,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
                detail != null -> {

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFEFFBF4)) // hijau lembut
                            .border(1.dp, Color(0xFFD3F2E0), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF12B76A).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF12B76A)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Berhasil Masuk",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF0B3B2E)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Autentikasi SSO selesai. Berikut ringkasan sesi Anda.",
                                    fontSize = 13.sp,
                                    color = Color(0xFF3D665B)
                                )
                            }
                        }
                    }

                    SectionCard(title = "Informasi Akun") {
                        ClaimRow("Nama",     maskName(detail?.name), Icons.Outlined.Person)
                        ClaimRow("Email",    maskEmail(detail?.email), Icons.Outlined.Email)
                        ClaimRow("NIK",      maskNik(detail?.nik), Icons.Outlined.AccountBox)
                        ClaimRow("No. HP",   maskPhone(detail?.phone), Icons.Outlined.Phone)
                        ClaimRow("Peruri ID", maskPeruriId(detail?.peruri_id), Icons.Outlined.Lock)
                    }

                    Spacer(Modifier.height(8.dp))

                    SectionCard(title = "Token Sesi") {
                        TokenRow(
                            label = "Access Token",
                            value = accessToken,
                            onCopy = {
                                copyToClipboard(ctx, "access_token", accessToken ?: "")
                                clip.setText(AnnotatedString(accessToken ?: ""))
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        TokenRow(
                            label = "Refresh Token",
                            value = refreshToken,
                            onCopy = {
                                copyToClipboard(ctx, "refresh_token", refreshToken ?: "")
                                clip.setText(AnnotatedString(refreshToken ?: ""))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF111827)
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun TokenRow(
    label: String,
    value: String?,
    onCopy: () -> Unit
) {
    Column {
        Text(label, fontSize = 12.sp, color = Color(0xFF6B7280))
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF9FAFB))
                .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = maskTokenShort(value, keep = 12),
                fontSize = 13.sp,
                color = Color(0xFF111827),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = onCopy,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Outlined.Create, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Salin")
            }
        }
    }
}

@Composable
fun ClaimRow(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = title, tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = tint)
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

fun maskName(name: String?): String {
    if (name.isNullOrBlank()) return "-"
    return if (name.length <= 2) name else name.first() + "*".repeat(name.length - 2) + name.last()
}

fun maskEmail(email: String?): String {
    if (email.isNullOrBlank()) return "-"
    val parts = email.split("@")
    if (parts.size != 2) return email
    val user = parts[0]
    val domain = parts[1]
    val maskedUser = if (user.length <= 2) user.first() + "*" else user.first() + "*".repeat(user.length - 1)
    return "$maskedUser@$domain"
}

fun maskNik(nik: String?): String {
    if (nik.isNullOrBlank()) return "-"
    return if (nik.length <= 8) nik else nik.take(4) + "*".repeat(nik.length - 8) + nik.takeLast(4)
}

fun maskPhone(phone: String?): String {
    if (phone.isNullOrBlank()) return "-"
    return if (phone.length <= 6) phone else phone.take(3) + "*".repeat(phone.length - 6) + phone.takeLast(3)
}

fun maskPeruriId(pid: String?): String {
    if (pid.isNullOrBlank()) return "-"
    return pid.take(4) + "*".repeat(pid.length - 8.coerceAtLeast(0)) + pid.takeLast(4)
}