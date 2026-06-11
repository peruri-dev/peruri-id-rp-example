//
//  PeruriIdResultScreen.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import SwiftUI

struct PeruriIdResultScreen: View {
    @StateObject private var vm = SsoViewModel()
    @State private var showToast = false
    @State private var toastText = ""
    @State private var toastTask: Task<Void, Never>? = nil

    var body: some View {
        ScrollView {
            if vm.isProcessing {
                ProgressView().padding()
            } else if let e = vm.error {
                Text("Gagal: \(e)").foregroundStyle(.red).padding()
            } else if let d = vm.resultDetail {
                // Alert sukses
                HStack(spacing: 12) {
                    Image(systemName: "checkmark.circle.fill").foregroundColor(.green)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Berhasil Masuk").font(.headline)
                        Text("Autentikasi SSO selesai. Berikut ringkasan sesi Anda.").font(.subheadline).foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                .padding()
                .background(Color.green.opacity(0.1))
                .cornerRadius(12)
                .padding(.horizontal, 20)
                .padding(.top, 16)
             
                SectionCard(title: "Informasi Akun") {
                    
                    ClaimRow(title: "Nama", value: maskName(d.name), systemImage: "person")
                    ClaimRow(title: "Email", value: maskEmail(d.email), systemImage: "envelope")
                    ClaimRow(title: "NIK", value: maskNik(d.nik), systemImage: "person.text.rectangle")
                    ClaimRow(title: "No. HP", value: maskPhone(d.phone), systemImage: "phone")
                    ClaimRow(title: "Peruri ID", value: d.peruri_id, systemImage: "lock")
                }

                SectionCard(title: "Token Sesi") {
                    TokenRow(label: "Access Token", value: d.access_token) {
                        UIPasteboard.general.string = d.access_token
                        showToast("Access token berhasil disalin")
                    }
                    TokenRow(label: "Refresh Token", value: d.refresh_token) {
                        UIPasteboard.general.string = d.refresh_token
                        showToast("Refresh token berhasil disalin")
                    }
                }
            }
            
        }
        .overlay(alignment: .bottom) {
            if showToast {
                ToastView(text: toastText)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .padding(.bottom, 24)
                    .padding(.horizontal, 16)
            }
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("Hasil Masuk")
        .navigationBarTitleDisplayMode(.inline)
        .preferredColorScheme(.light)
        .onAppear { vm.fetchSsoResult() }
    }
    private func showToast(_ message: String) {
            // haptic
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            // cancel kalau ada timer sebelumnya
            toastTask?.cancel()
            toastText = message
            withAnimation(.spring(response: 0.3, dampingFraction: 0.9)) {
                showToast = true
            }
            // auto hide 1.5s
            toastTask = Task { @MainActor in
                try? await Task.sleep(nanoseconds: 1_500_000_000)
                withAnimation(.easeInOut(duration: 0.25)) {
                    showToast = false
                }
            }
        }
}
struct ToastView: View {
    let text: String
    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(.white)
            Text(text)
                .foregroundStyle(.white)
                .font(.subheadline)
                .lineLimit(2)
        }
        .padding(.vertical, 12)
        .padding(.horizontal, 14)
        .background(.black.opacity(0.85))
        .clipShape(Capsule())
        .shadow(radius: 6, y: 2)
        .accessibilityLabel(Text(text))
    }
}
