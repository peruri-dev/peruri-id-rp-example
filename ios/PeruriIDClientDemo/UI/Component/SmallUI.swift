//
//  SmallUI.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import SwiftUI

struct SectionCard<Content: View>: View {
    let title: String
    @ViewBuilder let content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(.subheadline).bold()
            content
        }
        .padding(16)
        .background(.white)
        .cornerRadius(16)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(.systemGray5)))
        .padding(.horizontal, 20).padding(.vertical, 8)
    }
}

struct TokenRow: View {
    let label: String
    let value: String?
    let onCopy: () -> Void
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            HStack {
                Text(maskShort(value)).lineLimit(1)
                Spacer()
                Button("Salin", action: onCopy)
            }
            .padding(10)
            .background(Color(.systemGray6))
            .cornerRadius(12)
        }
    }
}

struct ClaimRow: View {
    let title: String
    let value: String
    let systemImage: String
    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage).foregroundStyle(.secondary)
            VStack(alignment: .leading) {
                Text(title).font(.caption).foregroundStyle(.secondary)
                Text(value)
            }
            Spacer()
        }.padding(.vertical, 6)
    }
}
