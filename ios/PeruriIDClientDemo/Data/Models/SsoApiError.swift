//
//  SsoApiError.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation

struct SsoApiError: Error, Decodable {
    let code: Int
    let status: String
    let message: String
}
