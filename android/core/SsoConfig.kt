package id.peruri.client.peruriid.core

object SsoConfig {

    var baseUrlAuth: String = ""
        private set

    var callbackHost: String = ""
        private set

    var deepLinkSchemes: Set<String> = emptySet()
        private set

    fun init(
        baseUrlAuth: String,
        callbackHost: String,
        deepLinkSchemes: Set<String>
    ) {
        SsoConfig.baseUrlAuth = baseUrlAuth
        SsoConfig.callbackHost = callbackHost
        SsoConfig.deepLinkSchemes = deepLinkSchemes
    }
}