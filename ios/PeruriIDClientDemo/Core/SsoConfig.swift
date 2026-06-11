//
//  SsoConfig.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//


import Foundation

enum SsoMode { case `default`, secure, easy }

enum SsoConfig {

    private static func buildSetting(_ key: String) -> String {
        Bundle.main.object(forInfoDictionaryKey: key) as? String
            ?? ProcessInfo.processInfo.environment[key]
            ?? ""
    }

    static let baseUrl         = URL(string: buildSetting("ISSO_API_BASE_URL"))!
    static let issoBase        = URL(string: buildSetting("ISSO_BASE_URL"))!
    static let rpClientId      = buildSetting("RP_CLIENT_ID")
    static let authUrl         = URL(string: "\(baseUrl)/sso/oauth2/auth")!
    static let tokenUrl        = URL(string: "sso/oauth2/token", relativeTo: issoBase)!
    static let callbackHttps   = URL(string: buildSetting("ISSO_CALLBACK_URL"))!
    static let callbackApp     = "\(buildSetting("RP_CALLBACK_SCHEME"))://callback"

    static func scope(for mode: SsoMode) -> String {
        switch mode {
        case .secure: return "openid offline_access act:secure_verify nik name dob email phone peruri_id"
        case .easy:   return "openid offline_access act:easy_verify nik name dob email phone peruri_id"
        default:      return "openid offline_access act:identify nik name dob email phone peruri_id"
        }
    }
}
