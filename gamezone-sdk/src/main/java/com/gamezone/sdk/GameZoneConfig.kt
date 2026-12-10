package com.gamezone.sdk

/**
 * Configuration options for the GameZone Android SDK.
 */
data class GameZoneConfig(
    /** Unique application ID provided by GameZone (e.g. `ow_your_app_id_here`). */
    val appId: String,
    /** Optional custom app name displayed in the Offerwall header. */
    val appName: String? = null,
    /** Base URL of the GameZone server (defaults to production). */
    val baseUrl: String = DEFAULT_BASE_URL,
) {
    val cleanBaseUrl: String
        get() = baseUrl.trimEnd('/')

    companion object {
        const val DEFAULT_BASE_URL = "https://game-zone.faridsapadiya21.workers.dev"
    }
}
