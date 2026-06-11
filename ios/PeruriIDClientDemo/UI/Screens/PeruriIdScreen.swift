//
//  PeruriIdScreen.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import SwiftUI

enum Route: Hashable {
    case web(URL)
    case result
}
@available(iOS 16.0, *)
struct PeruriIdScreen: View {
    @StateObject private var vm = SsoViewModel()
    @State private var currentMode: SsoMode = .default

    // Gunakan NavigationPath dan dorong URL sebagai value yang Hashable
    @State private var navPath = NavigationPath()

    var body: some View {
        NavigationStack(path: $navPath) {
            VStack(spacing: 14) {
                Text("PERURI ID").font(.title3).bold().padding(.bottom, 8)

                Button(action: { begin(.default) }) {
                    label(
                        "Masuk dengan Peruri ID",
                        loading: vm.isProcessing && currentMode == .default
                    )
                }
                Button(action: { begin(.secure) }) {
                    label(
                        "Masuk dengan Peruri ID Secure Verify",
                        loading: vm.isProcessing && currentMode == .secure
                    )
                }
                Button(action: { begin(.easy) }) {
                    label(
                        "Masuk dengan Peruri ID Easy Verify",
                        loading: vm.isProcessing && currentMode == .easy
                    )
                }

                if let err = vm.error {
                    Text(err).foregroundStyle(.red).font(.footnote)
                }
            }
            .padding()
            // ✅ DIUBAH: Gunakan satu navigationDestination untuk enum Route
            .navigationDestination(for: Route.self) { route in
                switch route {
                case .web(let url):
                    PeruriIdWebViewScreen(
                        startUrl: url,
                        onDeepLink: { _ in
                            navPath.removeLast()
                            // Tambahkan layar hasil ke tumpukan
                            navPath.append(Route.result)
                        },
                        onCancelled: { msg in  // ⬅️ NEW
                            // Pop layar web, tampilkan error di root
                            navPath.removeLast()
                            vm.error = "rejected by user"
                        }
                    )
                case .result:
                    PeruriIdResultScreen()
                }
            }
            .onReceive(
                NotificationCenter.default.publisher(for: .peruriIDDeepLink)
            ) { notif in
                _ = notif.object as? URL
            }
        }
        // ✅ Trigger nav begitu init selesai (tanpa Equatable & tanpa force-unwrap)
        .onChange(of: vm.resultInit != nil) { isReady in
            guard isReady, let initData = vm.resultInit else { return }

            // ⬅️ UBAH BAGIAN INI: Langsung gunakan auth_url dari respons API
            guard let url = URL(string: initData.auth_url) else {
                vm.error = "URL dari server tidak valid"
                return
            }

            print("yes url \(url)")
            navPath.append(Route.web(url))
        }
        .preferredColorScheme(.light)
    }

    private func begin(_ mode: SsoMode) {
            NetSessionManager.shared.clear()
            vm.reset()
            currentMode = mode
            
            // Ubah enum mode ke string sesuai kebutuhan API (seperti di Android)
            let modeString: String
            switch mode {
            case .default: modeString = "identify"
            case .secure:  modeString = "secure"
            case .easy:    modeString = "easy"
            }
            
            vm.initSso(mode: modeString)
        } 

    @ViewBuilder private func label(_ title: String, loading: Bool) -> some View
    {
        ZStack {
            Text(title).frame(maxWidth: .infinity).padding().foregroundStyle(
                .white
            )
            if loading { ProgressView().tint(.white) }
        }
        .frame(height: 44)
        .background(Color(red: 0.11, green: 0.24, blue: 0.90))
        .cornerRadius(10)
    }
}
