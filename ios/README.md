# Dokumentasi Integrasi SSO Peruri ID (iOS)
*Berdasarkan Implementasi App-to-App Switch & Deep Link*

---

## 1. Alur Proses Integrasi (SSO Flow)

Integrasi Single Sign-On (SSO) Peruri ID pada platform iOS ini menggunakan metode *App-to-App Switch*, di mana aplikasi klien dan aplikasi Peruri ID berinteraksi melalui Custom URL Scheme (Deep Link). Berikut adalah siklus penuhnya:

1. **Inisialisasi**: Aplikasi iOS memanggil API Init SSO dengan menyertakan `ref_link` (misalnya `peruriid-client-rp://callback`). Respons API akan mengembalikan `auth_url` dan `session_id`.
2. **Menampilkan Web & QR**: Aplikasi merender `auth_url` menggunakan komponen `WKWebView`.
3. **App Switch (Pindah ke Peruri ID)**: Ketika pengguna memindai atau menekan QR code/tombol di `WKWebView`, web akan mencoba mengakses URL dengan skema `peruriid-dev://`. `WKWebView` akan mengintersep ini dan menyerahkan kontrol kepada sistem iOS (`UIApplication.shared.open`) untuk membuka aplikasi Peruri ID.
4. **Otentikasi**: Pengguna melakukan persetujuan (Accept) di dalam aplikasi Peruri ID.
5. **Callback / Deep Link**: Setelah sukses, aplikasi Peruri ID memanggil kembali aplikasi klien menggunakan `ref_link` yang dikirimkan di awal. Panggilan ini ditangkap oleh `AppDelegate`.
6. **Mengambil Hasil**: Aplikasi klien menangkap notifikasi Deep Link, menutup halaman WebView, dan melakukan panggilan API Get Result menggunakan `session_id` untuk mendapatkan data profil pengguna.

---

## 2. Prasyarat Konfigurasi (`Info.plist`)

Agar aplikasi dapat dipanggil kembali oleh aplikasi Peruri ID, Custom URL Scheme harus didaftarkan di dalam berkas `Info.plist`:

```xml
<key>CFBundleURLTypes</key>
<array>
    <dict>
        <key>CFBundleURLName</key>
        <string>com.yourcompany.app</string>
        <key>CFBundleURLSchemes</key>
        <array>
            <string>peruriid-client-rp</string> <!-- Ganti sesuai scheme aplikasi Anda -->
        </array>
    </dict>
</array>
```

---

## 3. Implementasi Kode

### A. Memanggil API Inisialisasi dan Menyertakan `ref_link`
Pada `API.swift`, fungsi `initSso` bertugas memanggil backend untuk memulai sesi SSO. Parameter `ref_link` yang sudah di-*encode* wajib disisipkan agar Peruri ID tahu ke mana harus mengembalikan pengguna.

```swift
static func initSso(mode: String) async -> Result<InitSsoResponse, Error> {
    // Menyisipkan ref_link (Custom URL Scheme aplikasi klien)
    let encodedRefLink = "peruriid-client-rp://callback".addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
    
    let url = "https://portalku-id-be.peruri.dev/api/sso/auth?mode=\(mode)&ref_link=\(encodedRefLink)"
    
    do {
        let response = try await AF.request(
            url,
            method: .get,
            headers: ["X-Device-ID": deviceId]
        )
        .validate(statusCode: 200..<300)
        .serializingDecodable(InitSsoResponse.self)
        .value

        return .success(response)
    } catch {
        return .failure(error)
    }
}
```

### B. Menangkap App Switch di `WKWebView`
Pada file `PeruriIdWebViewScreen.swift`, `WKNavigationDelegate` bertugas memantau pergerakan URL. Jika mendeteksi skema `peruriid-dev://`, WebView akan dihentikan dan sistem iOS diminta untuk membuka aplikasi Peruri ID.

```swift
func webView(_ webView: WKWebView, decidePolicyFor nav: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
    
    guard let url = nav.request.url else { decisionHandler(.allow); return }
    let scheme = url.scheme?.lowercased() ?? ""
    
    // Memicu perpindahan ke Aplikasi Peruri ID
    if scheme == "peruriid-dev" {
        onAwaiting(true)
        UIApplication.shared.open(url, options: [:]) { ok in
            if !ok { 
                self.onError("Aplikasi tidak ditemukan.")
                self.onAwaiting(false) 
            }
        }
        // Hentikan navigasi di dalam WebView
        decisionHandler(.cancel); return
    }
    
    // ... Penanganan callback internal atau HTTP/HTTPS lainnya ...
    decisionHandler(.allow)
}
```

### C. Menangkap Callback (Deep Link) di `AppDelegate`
Karena pengguna kembali dari aplikasi luar, pintu masuk utama berada pada `AppDelegate`. URL callback ditangkap dan disiarkan (broadcast) menggunakan `NotificationCenter`.

```swift
import UIKit

final class AppDelegate: NSObject, UIApplicationDelegate {
    
    // Menangkap custom scheme: peruriid-client-rp://callback?code=...
    func application(_ app: UIApplication,
                     open url: URL,
                     options: [UIApplication.OpenURLOptionsKey : Any] = [:]) -> Bool {
        
        // Menyiarkan notifikasi bahwa Deep Link telah diterima
        NotificationCenter.default.post(name: .peruriIDDeepLink, object: url)
        return true
    }
}

extension Notification.Name {
    static let peruriIDDeepLink = Notification.Name("peruriIDDeepLink")
}
```

### D. Menyelesaikan Alur dan Menampilkan Hasil
UI utama aplikasi mendengarkan notifikasi `.peruriIDDeepLink`. Saat ditangkap, antarmuka WebView ditutup, dan layar diarahkan ke halaman Hasil (`PeruriIdResultScreen.swift`) yang kemudian memanggil API *Get Result*.

```swift
// Implementasi pada NavigationStack (misal di PeruriIdScreen.swift)
.onReceive(NotificationCenter.default.publisher(for: .peruriIDDeepLink)) { notif in
    guard let url = notif.object as? URL else { return }
    
    // Hapus WebView dari NavigationStack
    navPath.removeLast()
    
    // Arahkan ke Layar Hasil (Result Screen)
    navPath.append(Route.result)
}
```
