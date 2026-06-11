//
//  Maskin.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import Foundation

func maskName(_ s: String?) -> String {
    guard let s, !s.isEmpty else { return "-" }
    return s.count <= 2 ? s : "\(s.first!)\(String(repeating: "*", count: s.count-2))\(s.last!)"
}

func maskEmail(_ s: String?) -> String {
    guard let s, let at = s.firstIndex(of: "@") else { return s ?? "-" }
    let user = String(s[..<at]); let domain = String(s[s.index(after: at)...])
    let masked = user.count <= 2 ? "\(user.prefix(1))*" : "\(user.prefix(1))\(String(repeating: "*", count: max(1, user.count-1)))"
    return "\(masked)@\(domain)"
}

func maskNik(_ s: String?) -> String {
    guard let s, !s.isEmpty else { return "-" }
    return s.count <= 8 ? s : "\(s.prefix(4))\(String(repeating: "*", count: s.count-8))\(s.suffix(4))"
}

func maskPhone(_ s: String?) -> String {
    guard let s, !s.isEmpty else { return "-" }
    return s.count <= 6 ? s : "\(s.prefix(3))\(String(repeating: "*", count: s.count-6))\(s.suffix(3))"
}

func maskShort(_ s: String?, keep: Int = 12) -> String {
    guard let s, !s.isEmpty else { return "-" }
    return s.count <= keep*2 ? s : "\(s.prefix(keep))...\(s.suffix(keep))"
}
