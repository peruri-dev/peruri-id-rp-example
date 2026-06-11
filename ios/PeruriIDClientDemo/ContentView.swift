//
//  ContentView.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 27/08/25.
//

import SwiftUI

public struct ContentView: View {
    public init() {}
    public var body: some View {
        TabView {
            if #available(iOS 16.0, *) {
                PeruriIdScreen()
                    .tabItem { Label("Login", systemImage: "person.crop.circle") }
            } else {
                // Fallback on earlier versions
            }
           
        }
    }
}

#Preview {
    ContentView()
}

