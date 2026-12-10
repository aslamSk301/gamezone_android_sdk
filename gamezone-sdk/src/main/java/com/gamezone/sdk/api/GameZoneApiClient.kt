package com.gamezone.sdk.api

import android.content.Context
import com.gamezone.sdk.GameZoneConfig
import com.gamezone.sdk.models.GameZoneLaunchResponse
import com.gamezone.sdk.models.GameZoneOffer
import com.gamezone.sdk.models.GameZoneOffersResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class GameZoneApiClient(
    private val context: Context,
    val config: GameZoneConfig,
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val cacheFile: File
        get() = File(context.cacheDir, "gamezone_offers_cache.json")

    private val termsFlagFile: File
        get() = File(context.cacheDir, "gamezone_terms_accepted.flag")

    @Volatile
    private var memoryCache: GameZoneOffersResponse? = null

    fun getCachedOffers(): GameZoneOffersResponse? {
        memoryCache?.let { return it }
        return try {
            if (cacheFile.exists()) {
                val json = JSONObject(cacheFile.readText())
                GameZoneOffersResponse.fromJson(json).also { memoryCache = it }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun saveToCache(response: GameZoneOffersResponse) {
        memoryCache = response
        try {
            cacheFile.writeText(response.toJson().toString())
        } catch (_: Exception) {
        }
    }

    fun hasAcceptedTerms(): Boolean = try {
        termsFlagFile.exists()
    } catch (_: Exception) {
        false
    }

    fun setAcceptedTerms() {
        try {
            termsFlagFile.writeText("accepted")
        } catch (_: Exception) {
        }
    }

    private fun buildRequestBuilder(
        url: String,
        userId: String,
        userTier: Int,
        clientHash: String? = null,
    ): Request.Builder {
        return Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json")
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer ${config.appId.trim()}")
            .addHeader("x-external-user-id", userId)
            .addHeader("x-user-tier", userTier.toString())
            .apply {
                if (!clientHash.isNullOrEmpty()) {
                    addHeader("If-None-Match", clientHash)
                }
            }
    }

    suspend fun fetchOffers(
        userId: String,
        userTier: Int = 1,
        limit: Int = 50,
        offset: Int = 0,
        forceRefresh: Boolean = false,
    ): GameZoneOffersResponse = withContext(Dispatchers.IO) {
        val cached = getCachedOffers()
        val clientHash = if (forceRefresh) null else cached?.catalogHash

        val httpUrl = "${config.cleanBaseUrl}/api/v1/publisher/offers".toHttpUrl().newBuilder()
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("offset", offset.toString())
            .addQueryParameter("external_user_id", userId)
            .addQueryParameter("user_tier", userTier.toString())
            .apply {
                if (!clientHash.isNullOrEmpty()) {
                    addQueryParameter("catalog_hash", clientHash)
                }
            }
            .build()

        val request = buildRequestBuilder(httpUrl.toString(), userId, userTier, clientHash).get().build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (!forceRefresh && cached != null) return@withContext cached
                val message = try {
                    JSONObject(body).optString("message", "Failed to load offers (${response.code})")
                } catch (_: Exception) {
                    "Failed to load offers (${response.code})"
                }
                throw IllegalStateException(message)
            }

            val parsed = GameZoneOffersResponse.fromJson(JSONObject(body))
            if (parsed.notModified && cached != null) {
                if (parsed.activeOffers.isNotEmpty()) {
                    val activeMap = parsed.activeOffers.associateBy { it.id }
                    val mergedOffers = cached.offers.map { offer ->
                        val active = activeMap[offer.id] ?: return@map offer
                        offer.copy(
                            milestones = active.progress?.milestones?.takeIf { it.isNotEmpty() } ?: offer.milestones,
                            progress = active.progress,
                        )
                    }
                    val merged = cached.copy(
                        notModified = true,
                        offers = mergedOffers,
                        activeOffers = parsed.activeOffers,
                    )
                    saveToCache(merged)
                    return@withContext merged
                }
                return@withContext cached
            }

            saveToCache(parsed)
            parsed
        }
    }

    suspend fun fetchActiveOffers(
        userId: String,
        userTier: Int = 1,
    ): List<GameZoneOffer> = withContext(Dispatchers.IO) {
        val httpUrl = "${config.cleanBaseUrl}/api/v1/publisher/offers/active".toHttpUrl().newBuilder()
            .addQueryParameter("external_user_id", userId)
            .addQueryParameter("user_tier", userTier.toString())
            .build()

        val request = buildRequestBuilder(httpUrl.toString(), userId, userTier).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to load active offers (${response.code})")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val arr = json.optJSONArray("offers") ?: return@withContext emptyList()
            List(arr.length()) { i -> GameZoneOffer.fromJson(arr.getJSONObject(i)) }
        }
    }

    suspend fun launchOffer(
        offerId: String,
        userId: String,
        userTier: Int = 1,
    ): GameZoneLaunchResponse = withContext(Dispatchers.IO) {
        val url = "${config.cleanBaseUrl}/api/v1/publisher/offers/$offerId/launch"
        val emptyBody = "{}".toRequestBody("application/json".toMediaType())
        val request = buildRequestBuilder(url, userId, userTier).post(emptyBody).build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = try {
                    JSONObject(body).optString("message", "Failed to launch offer (${response.code})")
                } catch (_: Exception) {
                    "Failed to launch offer (${response.code})"
                }
                throw IllegalStateException(message)
            }
            GameZoneLaunchResponse.fromJson(JSONObject(body))
        }
    }
}
