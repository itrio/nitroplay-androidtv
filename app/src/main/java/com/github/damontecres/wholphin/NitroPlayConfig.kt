package com.github.damontecres.wholphin

/**
 * Static configuration for the NitroPlay Android TV client.
 */
object NitroPlayConfig {
    const val APP_NAME = "NitroPlay"
    const val STATIC_SERVER_URL = "https://play.itrio.com.br"
    const val STATIC_SEERR_URL = "https://quero.itrio.com.br"
    const val UPDATE_URL = "https://api.github.com/repos/itrio/nitroplay-androidtv/releases/latest"
    const val RELEASE_TAG_URL_PREFIX = "https://api.github.com/repos/itrio/nitroplay-androidtv/releases/tags/"

    fun migrateServerUrl(url: String): String =
        if (url.contains("nitroplay.c-lot.co", ignoreCase = true)) {
            STATIC_SERVER_URL
        } else {
            url
        }
}
