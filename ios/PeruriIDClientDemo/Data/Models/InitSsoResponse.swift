//
//  InitSsoResponse.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation

struct InitSsoResponse: Decodable, Equatable {
    let auth_url: String
    let session_id: String
    let state: String
    let token: String
}
