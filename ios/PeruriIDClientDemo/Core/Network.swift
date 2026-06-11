//
//  Network.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import Foundation
import Alamofire

final class AuthHeaderAdapter: RequestInterceptor {
    let session = NetSessionManager.shared

    func adapt(_ urlRequest: URLRequest, for session: Session, completion: @escaping (Result<URLRequest, Error>) -> Void) {
        var req = urlRequest
        req.setValue(self.session.deviceId, forHTTPHeaderField: "X-Device-ID")
        if let sid = self.session.sessionId, !sid.isEmpty {
            req.setValue(sid, forHTTPHeaderField: "X-Session-ID")
        }
        if let tok = self.session.accessToken, !tok.isEmpty {
            req.setValue("Bearer \(tok)", forHTTPHeaderField: "Authorization")
        }
        completion(.success(req))
    }
}

enum Network {
    static let session: Session = {
        let adapter = AuthHeaderAdapter()
        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 60
        cfg.timeoutIntervalForResource = 60
        return Session(configuration: cfg, interceptor: adapter)
    }()
}
