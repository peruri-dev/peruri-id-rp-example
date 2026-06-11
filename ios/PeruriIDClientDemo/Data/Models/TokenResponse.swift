//
//  TokenResponse.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation

struct TokenResponse: Decodable {
    let access_token: String?
    let refresh_token: String?
    let id_token: String?
    let token_type: String?
    let expires_in: Int?
    let enc: Bool?
}
