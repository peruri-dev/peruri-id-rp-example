//
//  API.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//
import Foundation
import Alamofire
let deviceId = UIDevice.current.identifierForVendor?.uuidString ?? "unknown-device"
enum SsoApi {
    
    static func initSso(mode: String) async -> Result<InitSsoResponse, Error> {
        // ⬇️ COBA TAMBAHKAN ref_link DI PARAMETER URL INI
        let encodedRefLink = SsoConfig.callbackApp.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        
        let url = "\(SsoConfig.issoBase)sso/auth?mode=\(mode)&ref_link=\(encodedRefLink)"
        print("url ssss \(url)")
        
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
            print("error API: \(error)")
            return .failure(error)
        }
    }

    // GET /sso/result/{sessionId}
    static func getResult(sessionId: String) async -> Result<ResultSsoResponse, Error> {
        let url = SsoConfig.issoBase.appendingPathComponent("sso/result/\(sessionId)")
        let ses = NetSessionManager.shared

        var headers: HTTPHeaders = [
            "X-Session-ID": sessionId,
            "X-Device-ID": ses.deviceId
        ]
        if let tok = ses.accessToken ?? ses.initToken, !tok.isEmpty {
            headers.add(name: "Authorization", value: tok.lowercased().hasPrefix("bearer ") ? tok : "Bearer \(tok)")
        }

        do {
            let resp = try await AF.request(url, method: .get, headers: headers)
                .validate(statusCode: 200..<300)
                .serializingDecodable(ResultSsoResponse.self).value
            print("hasilnya result \(resp)")
            return .success(resp)
        } catch {
            return .failure(error)
        }
    }

    // Only if you need to hit HTTPS callback manually and follow 302
    static func hitCallback(_ url: URL) async -> Result<URL?, Error> {
        print("url callback: \(url)")

        let redirector = Redirector(behavior: .doNotFollow)
        let task = Network.session.request(url, method: .get)
            .redirect(using: redirector)
            .validate(statusCode: 200..<400)
            .serializingData()

        let response = await task.response
        print("Isi lengkap response callback: \(response.error)")

        // Jika errornya hanya karena body kosong, lanjut cek header
        if let err = response.error {
            if case .responseSerializationFailed(let reason) = err,
               case .inputDataNilOrZeroLength = reason {
                // ignore, lanjut cek header Location
            } else {
                return .failure(err)
            }
        }
        print("htto status code \(response.response?.statusCode)")
        if let http = response.response, (300...399).contains(http.statusCode),
           let loc = http.value(forHTTPHeaderField: "Location"),
           let u = URL(string: loc) {
            print("loc  nya  \(loc)")
            return .success(u)
        }

        return .success(nil)
    }

}

