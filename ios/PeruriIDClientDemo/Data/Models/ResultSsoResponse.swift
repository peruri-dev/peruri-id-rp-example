//
//  ResultSsoResponse.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation

struct ResultSsoResponse: Decodable {
    let nik: String
    let peruri_id: String
    let name: String
    let phone: String
    let email: String
    let dob: String
    let aal: Int
    let access_token: String
    let refresh_token: String
}
