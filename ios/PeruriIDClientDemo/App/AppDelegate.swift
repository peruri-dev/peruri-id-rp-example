//
//  AppDelegate.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import SwiftUI

final class AppDelegate: NSObject, UIApplicationDelegate {
    // Custom scheme: peruriid-client-rp://callback?code=...&state=...
    func application(_ app: UIApplication,
                     open url: URL,
                     options: [UIApplication.OpenURLOptionsKey : Any] = [:]) -> Bool {
        NotificationCenter.default.post(name: .peruriIDDeepLink, object: url)
        return true
    }
}

extension Notification.Name {
    static let peruriIDDeepLink = Notification.Name("peruriIDDeepLink")
}
