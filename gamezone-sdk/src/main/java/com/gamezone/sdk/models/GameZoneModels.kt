package com.gamezone.sdk.models

import org.json.JSONArray
import org.json.JSONObject

data class GameZoneMilestone(
    val id: String,
    val type: String,
    val target: String,
    val rewardCoins: Int,
    val headline: String,
    val description: String,
    val isCompleted: Boolean = false,
    val currentValue: Int? = null,
    val targetValue: Int? = null,
) {
    val effectiveTarget: Int?
        get() = targetValue ?: target.trim().toIntOrNull()

    val progressFraction: Float
        get() {
            if (isCompleted) return 1f
            val t = effectiveTarget ?: return 0f
            val c = currentValue ?: return 0f
            if (t <= 0 || c <= 0) return 0f
            return (c.toFloat() / t.toFloat()).coerceIn(0f, 1f)
        }

    val currentProgressLabel: String?
        get() {
            val c = currentValue ?: return null
            if (c <= 0) return null
            val t = effectiveTarget
            return when (type) {
                "complete_level" -> if (t != null) "Level $c / $t" else "Level $c"
                "reach_score" -> if (t != null) "Score $c / $t" else "Score $c"
                "play_minutes" -> if (t != null) "$c / $t min" else "$c min"
                else -> if (t != null) "$c / $t" else "$c"
            }
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type)
        put("target", target)
        put("reward_coins", rewardCoins)
        put("headline", headline)
        put("description", description)
        put("is_completed", isCompleted)
        if (currentValue != null) put("current_value", currentValue)
        if (targetValue != null) put("target_value", targetValue)
    }

    companion object {
        fun fromJson(json: JSONObject): GameZoneMilestone = GameZoneMilestone(
            id = json.optString("id", ""),
            type = json.optString("type", ""),
            target = json.opt("target")?.toString() ?: "",
            rewardCoins = json.optInt("reward_coins", 0),
            headline = json.optString("headline", ""),
            description = json.optString("description", ""),
            isCompleted = json.optBoolean("is_completed", false),
            currentValue = if (json.has("current_value") && !json.isNull("current_value")) json.optInt("current_value") else null,
            targetValue = if (json.has("target_value") && !json.isNull("target_value")) json.optInt("target_value") else null,
        )
    }
}

data class GameZoneActiveProgress(
    val totalMilestones: Int,
    val completedMilestones: Int,
    val totalRewardCoins: Int,
    val earnedRewardCoins: Int,
    val status: String?,
    val currentLevel: Int? = null,
    val currentScore: Int? = null,
    val currentPlayMinutes: Int? = null,
    val milestones: List<GameZoneMilestone>,
    val nextMilestone: GameZoneMilestone?,
) {
    val progressFraction: Float
        get() = if (totalMilestones <= 0) 0f else (completedMilestones.toFloat() / totalMilestones.toFloat()).coerceIn(0f, 1f)

    val currentActivityLabel: String?
        get() = when {
            currentLevel != null && currentLevel > 0 -> "Level $currentLevel Reached"
            currentScore != null && currentScore > 0 -> "Score $currentScore"
            currentPlayMinutes != null && currentPlayMinutes > 0 -> "$currentPlayMinutes min played"
            status == "installed" -> "Installed"
            status == "clicked" -> "Started"
            else -> null
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("total_milestones", totalMilestones)
        put("completed_milestones", completedMilestones)
        put("total_reward_coins", totalRewardCoins)
        put("earned_reward_coins", earnedRewardCoins)
        put("status", status)
        if (currentLevel != null) put("current_level", currentLevel)
        if (currentScore != null) put("current_score", currentScore)
        if (currentPlayMinutes != null) put("current_play_minutes", currentPlayMinutes)
        put("milestones", JSONArray(milestones.map { it.toJson() }))
        if (nextMilestone != null) put("next_milestone", nextMilestone.toJson())
    }

    companion object {
        fun fromJson(json: JSONObject): GameZoneActiveProgress {
            val rawMilestones = json.optJSONArray("milestones") ?: JSONArray()
            val milestones = List(rawMilestones.length()) { i ->
                GameZoneMilestone.fromJson(rawMilestones.getJSONObject(i))
            }
            val nextObj = json.optJSONObject("next_milestone")
            return GameZoneActiveProgress(
                totalMilestones = json.optInt("total_milestones", 0),
                completedMilestones = json.optInt("completed_milestones", 0),
                totalRewardCoins = json.optInt("total_reward_coins", 0),
                earnedRewardCoins = json.optInt("earned_reward_coins", 0),
                status = if (json.isNull("status")) null else json.optString("status"),
                currentLevel = if (json.has("current_level") && !json.isNull("current_level")) json.optInt("current_level") else null,
                currentScore = if (json.has("current_score") && !json.isNull("current_score")) json.optInt("current_score") else null,
                currentPlayMinutes = if (json.has("current_play_minutes") && !json.isNull("current_play_minutes")) json.optInt("current_play_minutes") else null,
                milestones = milestones,
                nextMilestone = if (nextObj != null) GameZoneMilestone.fromJson(nextObj) else null,
            )
        }
    }
}

data class GameZoneOffer(
    val id: String,
    val title: String,
    val description: String?,
    val packageName: String,
    val iconUrl: String?,
    val totalRewardCoins: Int,
    val milestones: List<GameZoneMilestone>,
    val progress: GameZoneActiveProgress? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("description", description)
        put("package_name", packageName)
        put("icon_url", iconUrl)
        put("total_reward_coins", totalRewardCoins)
        put("milestones", JSONArray(milestones.map { it.toJson() }))
        if (progress != null) put("progress", progress.toJson())
    }

    companion object {
        fun fromJson(json: JSONObject): GameZoneOffer {
            val rawMilestones = json.optJSONArray("milestones") ?: JSONArray()
            val milestones = List(rawMilestones.length()) { i ->
                GameZoneMilestone.fromJson(rawMilestones.getJSONObject(i))
            }
            val progObj = json.optJSONObject("progress")
            return GameZoneOffer(
                id = json.optString("id", ""),
                title = json.optString("title", "Untitled Offer"),
                description = if (json.isNull("description")) null else json.optString("description"),
                packageName = json.optString("package_name", ""),
                iconUrl = if (json.isNull("icon_url")) null else json.optString("icon_url"),
                totalRewardCoins = json.optInt("total_reward_coins", 0),
                milestones = milestones,
                progress = if (progObj != null) GameZoneActiveProgress.fromJson(progObj) else null,
            )
        }
    }
}

data class GameZoneOffersResponse(
    val ok: Boolean,
    val notModified: Boolean = false,
    val catalogHash: String? = null,
    val offers: List<GameZoneOffer>,
    val activeOffers: List<GameZoneOffer> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ok", ok)
        put("not_modified", notModified)
        if (catalogHash != null) put("catalog_hash", catalogHash)
        put("offers", JSONArray(offers.map { it.toJson() }))
        put("active_offers", JSONArray(activeOffers.map { it.toJson() }))
    }

    companion object {
        fun fromJson(json: JSONObject): GameZoneOffersResponse {
            val rawOffers = json.optJSONArray("offers") ?: JSONArray()
            val rawActive = json.optJSONArray("active_offers") ?: JSONArray()
            return GameZoneOffersResponse(
                ok = json.optBoolean("ok", false),
                notModified = json.optBoolean("not_modified", false),
                catalogHash = if (json.isNull("catalog_hash")) null else json.optString("catalog_hash"),
                offers = List(rawOffers.length()) { i -> GameZoneOffer.fromJson(rawOffers.getJSONObject(i)) },
                activeOffers = List(rawActive.length()) { i -> GameZoneOffer.fromJson(rawActive.getJSONObject(i)) },
            )
        }
    }
}

data class GameZoneLaunchResponse(
    val ok: Boolean,
    val trackingId: String,
    val packageName: String,
    val playStoreUrl: String,
) {
    companion object {
        fun fromJson(json: JSONObject): GameZoneLaunchResponse = GameZoneLaunchResponse(
            ok = json.optBoolean("ok", false),
            trackingId = json.optString("tracking_id", ""),
            packageName = json.optString("package_name", ""),
            playStoreUrl = json.optString("play_store_url", ""),
        )
    }
}
