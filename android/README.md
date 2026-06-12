Berikut README yang lebih profesional untuk repository GitHub RP Client Android.

PERURI ID RP Client Android

RP Client Android merupakan aplikasi contoh (Reference Party Client) yang digunakan untuk mengintegrasikan Single Sign-On (SSO) dengan ekosistem PERURI ID pada platform Android menggunakan Jetpack Compose.

Aplikasi ini mendemonstrasikan proses autentikasi pengguna melalui PERURI ID menggunakan beberapa skema verifikasi yang tersedia, yaitu:

* Identify
* Secure Verify
* Easy Verify

⸻

Konfigurasi

Salin file konfigurasi contoh dan isi dengan nilai yang sesuai:

cp secrets.properties.sample secrets.properties

File secrets.properties:

ISSO_BASE_URL=https://isso-server.example.com/api/
ISSO_CALLBACK_HOST=portalku-id-be.peruri.dev
ISSO_DEEP_LINK_SCHEMES=peruriid-dev,peruriid-stg

Tambahkan ke build.gradle.kts (app module) untuk membaca secrets:

android {
    val secrets = java.util.Properties().apply {
        val file = rootProject.file("secrets.properties")
        if (file.exists()) load(file.inputStream())
    }

    buildTypes {
        debug {
            buildConfigField("String", "BASE_URL_AUTH", "\"${secrets["ISSO_BASE_URL"]}\"")
            buildConfigField("String", "CALLBACK_HOST", "\"${secrets["ISSO_CALLBACK_HOST"]}\"")
            buildConfigField("String", "DEEP_LINK_SCHEMES", "\"${secrets["ISSO_DEEP_LINK_SCHEMES"]}\"")
        }
    }
}

Inisialisasi di Application.onCreate():

SsoManager.init(
    context = this,
    baseUrlAuth = BuildConfig.BASE_URL_AUTH,
    callbackHost = BuildConfig.CALLBACK_HOST,
    deepLinkSchemes = BuildConfig.DEEP_LINK_SCHEMES.split(",").toSet()
)

⸻

Arsitektur Autentikasi

RP Client Android
        │
        ▼
  Auth Init API
        │
        ▼
   Auth URL
        │
        ▼
   WebView Login
        │
        ▼
 QR Code Authentication
        │
        ▼
 PERURI ID Mobile App
        │
        ▼
 User Verification
        │
        ▼
 Deep Link Callback
        │
        ▼
 RP Client Android
        │
        ▼
 Result API
        │
        ▼
 User Information

⸻

Fitur

* Login menggunakan PERURI ID
* Login menggunakan PERURI ID Secure Verify
* Login menggunakan PERURI ID Easy Verify
* QR Authentication
* Deep Link Integration
* Session Management
* Access Token & Refresh Token Retrieval
* User Profile Retrieval
* Jetpack Compose UI

⸻

Pilihan Metode Login

Pada halaman awal aplikasi tersedia tiga metode autentikasi.

1. Identify

Metode autentikasi standar menggunakan PERURI ID.

PeruriIdActionButton(
    label = "Masuk dengan Peruri ID"
)

Mode yang dikirim:

identify

⸻

2. Secure Verify

Metode autentikasi dengan tingkat keamanan yang lebih tinggi.

PeruriIdActionButton(
    label = "Masuk dengan Peruri ID Secure Verify"
)

Mode yang dikirim:

secure

⸻

3. Easy Verify

Metode autentikasi yang lebih sederhana dengan pengalaman pengguna yang lebih cepat.

PeruriIdActionButton(
    label = "Masuk dengan Peruri ID Easy Verify"
)

Mode yang dikirim:

easy

⸻

Inisialisasi SSO

Ketika pengguna memilih salah satu metode login, aplikasi akan memanggil API inisialisasi autentikasi.

Request

POST /sso/auth

Parameter:

Parameter	Keterangan
mode	identify / secure / easy

⸻

Response

{
  "sessionId": "SESSION_ID",
  "state": "STATE",
  "token": "TOKEN",
  "authUrl": "https://..."
}

⸻

Penyimpanan Session

Data autentikasi yang diterima akan disimpan menggunakan NetSessionManager.

session.saveState(it.state)
session.saveToken(it.token)
session.saveSessionId(it.sessionId)

Data yang disimpan:

* Session ID
* State
* Token

⸻

Redirect ke Halaman Login

Setelah inisialisasi berhasil, aplikasi akan membuka halaman autentikasi menggunakan URL yang diberikan oleh server.

onLogin(it.authUrl.toUri())

Navigasi:

nav.navigate(
    "sso_login?url=${Uri.encode(uri.toString())}"
)

⸻

QR Authentication

Halaman login ditampilkan menggunakan WebView.

PeruriIdWebViewScreen(
    startUrl = url
)

Pada halaman tersebut pengguna akan melihat QR Code autentikasi.

⸻

Deep Link ke PERURI ID

Ketika QR Code dipilih, aplikasi PERURI ID yang telah terinstal akan dibuka melalui Deep Link.

RP Client
      ↓
WebView QR
      ↓
PERURI ID App

Pengguna kemudian melakukan proses verifikasi sesuai metode autentikasi yang dipilih.

⸻

Callback ke RP Client

Setelah proses autentikasi berhasil, aplikasi PERURI ID akan mengembalikan pengguna ke RP Client Android melalui Deep Link Callback.

onDeepLink = { deepUri ->
    nav.navigate("sso_result")
}

⸻

Pengambilan Hasil Autentikasi

Pada halaman hasil autentikasi, aplikasi akan mengambil data pengguna berdasarkan Session ID yang telah disimpan sebelumnya.

Endpoint:

GET /sso/result/{sessionId}

Implementasi:

@GET("sso/result/{sessionId}")
suspend fun getResultSSO(
    @Path("sessionId") sessionId: String,
): Response<ResultSsoResponse>

⸻

Response Result

Contoh data yang diterima:

{
  "access_token": "ACCESS_TOKEN",
  "refresh_token": "REFRESH_TOKEN",
  "fullname": "Nama Pengguna",
  "email": "user@email.com",
  "phone": "08123456789"
}

⸻

Token yang Diperoleh

Setelah autentikasi berhasil, aplikasi akan memperoleh:

* Access Token
* Refresh Token

val accessToken = detail?.access_token
val refreshToken = detail?.refresh_token

Token tersebut dapat digunakan untuk mengakses API yang memerlukan autentikasi.

⸻

Teknologi

* Kotlin
* Jetpack Compose
* Android Navigation Compose
* Retrofit
* Coroutines
* StateFlow
* Deep Link
* WebView
* PERURI ID SSO

⸻

Alur Lengkap

User
 │
 ▼
Pilih Metode Login
 │
 ▼
Auth API
 │
 ▼
Auth URL
 │
 ▼
WebView
 │
 ▼
QR Code
 │
 ▼
PERURI ID App
 │
 ▼
Verifikasi Pengguna
 │
 ▼
Deep Link Callback
 │
 ▼
Result API
 │
 ▼
Access Token
Refresh Token
User Information

⸻

Catatan

Aplikasi ini merupakan RP Client Sample Android untuk kebutuhan integrasi dan pengujian implementasi Single Sign-On PERURI ID pada aplikasi pihak ketiga.

README ini sudah cukup layak untuk repository internal maupun publik sebagai dokumentasi integrasi PERURI ID Android Client.