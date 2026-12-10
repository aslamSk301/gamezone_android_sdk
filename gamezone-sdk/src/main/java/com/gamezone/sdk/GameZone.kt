package com.gamezone.sdk

import android.content.Context
import android.content.Intent
import com.gamezone.sdk.api.GameZoneApiClient
import com.gamezone.sdk.ui.GameZoneOfferwallActivity

/**
 * Main entry point for the GameZone Android Kotlin SDK.
 */
object GameZone {
    private var client: GameZoneApiClient? = null

    /**
     * Initializes the SDK once (e.g. in `Application.onCreate()` or `MainActivity.onCreate()`).
     * Only [GameZoneConfig.appId] is required — no baseUrl needed!
     */
    fun initialize(context: Context, config: GameZoneConfig) {
        client = GameZoneApiClient(context.applicationContext, config)
    }

    internal fun requireClient(): GameZoneApiClient {
        return client ?: error(
            "GameZone SDK is not initialized. Call GameZone.initialize(context, GameZoneConfig(appId = \"...\")) first."
        )
    }

    /**
     * Opens the native Jetpack Compose GameZone Offerwall in portrait mode.
     */
    fun showOfferwall(
        context: Context,
        userId: String,
        userTier: Int = 1,
    ) {
        requireClient()
        val intent = Intent(context, GameZoneOfferwallActivity::class.java).apply {
            putExtra(GameZoneOfferwallActivity.EXTRA_USER_ID, userId)
            putExtra(GameZoneOfferwallActivity.EXTRA_USER_TIER, userTier)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }
}
