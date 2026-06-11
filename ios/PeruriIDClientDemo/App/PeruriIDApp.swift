//
//  PeruriIDApp.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import SwiftUI

@main
struct PeruriIDApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    init() {
        // init network singletons if needed
    }

    var body: some Scene {
        WindowGroup {
            if #available(iOS 16.0, *) {
                PeruriIdScreen()
            } else {
                // Fallback on earlier versions
            }
        }
    }
}
