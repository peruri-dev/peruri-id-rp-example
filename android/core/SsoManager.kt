package id.peruri.client.peruriid.core


import android.content.Context
import id.peruri.clarity.core.common.SdkContext
import id.peruri.client.peruriid.core.network.NetSessionManager

enum class SsoMode { DEFAULT, SECURE, EASY }

object SsoManager {

    private lateinit var appContext: Context

    fun init(
        context: Context,
        baseUrlAuth: String,
        callbackHost: String,
        deepLinkSchemes: Set<String> = emptySet()
    ) {
        appContext = context.applicationContext
        SsoConfig.init(baseUrlAuth, callbackHost, deepLinkSchemes)
    }
}