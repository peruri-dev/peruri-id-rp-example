//
//  SsoViewModel.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Combine
import Foundation
import UIKit

@MainActor
final class SsoViewModel: ObservableObject {
    @Published var isProcessing = false
    @Published var error: String?
    @Published var resultInit: InitSsoResponse?
    @Published var resultDetail: ResultSsoResponse?

    private let repo = SsoRepository()
    private let session = NetSessionManager.shared
    func reset() {
        isProcessing = false
        error = nil
        resultInit = nil
    }
    func initSso(mode: String) {
            Task {
                isProcessing = true
                error = nil
                let res = await repo.initSso(mode: mode)
                isProcessing = false

                switch res {
                case .success(let data):
                    session.state = data.state
                    // session.verifier = data.code_verifier ⬅️ Hapus baris ini
                    session.initToken = data.token
                    session.sessionId = data.session_id
                    resultInit = data
                    print("data \(data)")
                case .failure(let e):
                    print("error ini \(e)")
                    error = e.localizedDescription
                }
            }
        }

    func hitCallbackUrl(_ url: URL, onDeepLink: @escaping (URL) -> Void) {
        Task {
            let res = await repo.hitCallback(url)
            switch res {
            case .success(let maybeLocation):
                if let u = maybeLocation { onDeepLink(u) }
            case .failure(let e):
                self.error = e.localizedDescription
            }
        }
    }

    func fetchSsoResult() {
        Task {
            isProcessing = true
            error = nil
            guard let sid = session.sessionId, !sid.isEmpty else {
                isProcessing = false
                error = "Session ID belum tersedia"
                return
            }
            let res = await repo.getResult(sessionId: sid)
            isProcessing = false

            switch res {
            case .success(let data):
                self.resultDetail = data
                self.session.accessToken = data.access_token
            case .failure(let e):
                self.error = e.localizedDescription
            }
        }
    }
}
