//
//  SsoRepository.swift
//  PeruriIDClientDemo
//
//  Created by Eka Himawanto on 08/09/25.
//

import Foundation
import Foundation

final class SsoRepository {
    func initSso(mode: String) async -> Result<InitSsoResponse, Error> {
            await SsoApi.initSso(mode: mode)
        }

    func getResult(sessionId: String) async -> Result<ResultSsoResponse, Error> {
        await SsoApi.getResult(sessionId: sessionId)
    }

    func hitCallback(_ url: URL) async -> Result<URL?, Error> {
        await SsoApi.hitCallback(url)
    }
}
