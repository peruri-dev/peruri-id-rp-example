//
//  PeruriIdWebViewScreen.swift.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import SwiftUI
import WebKit

struct PeruriIdWebViewScreen: View {
    let startUrl: URL
    let onDeepLink: (URL) -> Void
    let onCancelled: (String) -> Void

    @State private var showOverlay = false
    @State private var errorText: String?

    var body: some View {
        ZStack {
            WebViewRepresentable(startUrl: startUrl,
                                 onAwaiting: { showOverlay = $0 },
                                 onError: { errorText = $0 },
                                 onDeepLink: onDeepLink,
                                 onCancelled: onCancelled)
            if showOverlay {
                Color.black.opacity(0.4).ignoresSafeArea()
                VStack(spacing: 10) {
                    ProgressView()
                    Text("Memproses…")
                }
            }
        }
        .navigationTitle("Peruri ID")
        .navigationBarTitleDisplayMode(.inline)
        .alert("Terjadi kesalahan", isPresented: .constant(errorText != nil), actions: {
            Button("OK") { errorText = nil }
        }, message: { Text(errorText ?? "") })
    }
}

private final class NavDelegate: NSObject, WKNavigationDelegate {
    let onAwaiting: (Bool) -> Void
    let onError: (String) -> Void
    let onDeepLink: (URL) -> Void
    let onCancelled: (String) -> Void
    let vm = SsoViewModel()

    init(onAwaiting: @escaping (Bool)->Void, onError: @escaping (String)->Void, onDeepLink: @escaping (URL)->Void, onCancelled: @escaping (String)->Void) {
        self.onAwaiting = onAwaiting; self.onError = onError; self.onDeepLink = onDeepLink;  self.onCancelled = onCancelled
    }

    func webView(_ webView: WKWebView, decidePolicyFor nav: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {

        guard let url = nav.request.url else { decisionHandler(.allow); return }
        let scheme = url.scheme?.lowercased() ?? ""
        let host = url.host?.lowercased() ?? ""

        // custom scheme app Peruri ID (contoh: peruriid-dev://)
        if scheme == "peruriid-dev" {
            onAwaiting(true)
            UIApplication.shared.open(url, options: [:]) { ok in
                if !ok { self.onError("Aplikasi tidak ditemukan.") ; self.onAwaiting(false) }
            }
            decisionHandler(.cancel); return
        }
        func q(_ name: String) -> String? {
                    URLComponents(url: url, resolvingAgainstBaseURL: false)?
                        .queryItems?.first(where: { $0.name == name })?.value
                }
        // callback ke app client
        if scheme == "peruriid-client-rp", host == "callback" {
            if let err = q("error") {            // ⬅️ NEW: deteksi error
                onAwaiting(false)
                let msg = q("error_description")?.removingPercentEncoding
                ?? err.replacingOccurrences(of: "_", with: " ")
                onCancelled(msg)                 // ⬅️ BALIK ke parent
                decisionHandler(.cancel); return
            }
            onAwaiting(false)
            onDeepLink(url)
            decisionHandler(.cancel); return
        }

        // HTTPS callback: GET lalu cek 302 Location → deep link
        if (scheme == "http" || scheme == "https"),
           host == "portalku-id-be.peruri.dev",
           url.path.hasPrefix("/api/sso/callback") {
            
            // ⬇️ NEW: deteksi error di query sebelum coba follow 302
            if let err = q("error") {
                onAwaiting(false)
                let msg = q("error_description")?.removingPercentEncoding
                ?? err.replacingOccurrences(of: "_", with: " ")
                onCancelled(msg)                 // ⬅️ BALIK ke parent
                decisionHandler(.cancel); return
            }
            
            // (lama) bila tidak ada error → cek 302 → deep link
            onAwaiting(false)
            Task {
                await vm.hitCallbackUrl(url) { deep in
                    self.onDeepLink(deep)
                }
            }
            decisionHandler(.cancel); return
        }

        if scheme == "intent" {
            // iOS tidak pakai intent:// — anggap cancel
            onError("Skema intent:// tidak didukung di iOS.")
            decisionHandler(.cancel); return
        }

        // http/https normal
        decisionHandler(.allow)
    }
}

private struct WebViewRepresentable: UIViewRepresentable {
    let startUrl: URL
    let onAwaiting: (Bool) -> Void
    let onError: (String) -> Void
    let onDeepLink: (URL) -> Void
    let onCancelled: (String) -> Void

    func makeCoordinator() -> NavDelegate {
        NavDelegate(onAwaiting: onAwaiting, onError: onError, onDeepLink: onDeepLink, onCancelled: onCancelled)
    }

    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.allowsInlineMediaPlayback = true
        let wv = WKWebView(frame: .zero, configuration: cfg)
        wv.customUserAgent = "peruri-id-rp"
        wv.navigationDelegate = context.coordinator
        wv.load(URLRequest(url: startUrl))
        return wv
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}
}
