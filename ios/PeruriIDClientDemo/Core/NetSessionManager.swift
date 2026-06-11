//
//  NetSessionManager.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import Foundation
import UIKit

final class NetSessionManager {
    static let shared = NetSessionManager()
    private let ud = UserDefaults.standard

    private enum Key: String {
        case deviceId, sessionId, accessToken, state, verifier, initToken
    }

    var deviceId: String {
        if let v = ud.string(forKey: Key.deviceId.rawValue) { return v }
        let v = UIDevice.current.identifierForVendor?.uuidString ?? "UNKNOWN_DEVICE"
        ud.set(v, forKey: Key.deviceId.rawValue)
        return v
    }

    var sessionId: String? {
        get { ud.string(forKey: Key.sessionId.rawValue) }
        set { ud.set(newValue, forKey: Key.sessionId.rawValue) }
    }

    var accessToken: String? {
        get { ud.string(forKey: Key.accessToken.rawValue) }
        set { ud.set(newValue, forKey: Key.accessToken.rawValue) }
    }

    var state: String? {
        get { ud.string(forKey: Key.state.rawValue) }
        set { ud.set(newValue, forKey: Key.state.rawValue) }
    }

    var initToken: String? {
        get { ud.string(forKey: Key.initToken.rawValue) }
        set { ud.set(newValue, forKey: Key.initToken.rawValue) }
    }

    func clear() {
        [Key.sessionId, .accessToken, .state, .verifier, .initToken].forEach { ud.removeObject(forKey: $0.rawValue) }
    }
}
