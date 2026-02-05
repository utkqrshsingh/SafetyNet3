package com.startupstudios.safetynet.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class HelperProfileResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("helper")
    val helper: HelperProfileData
)

data class HelperProfileData(
    @SerializedName("id")
    val id: String,
    @SerializedName("user_id")
    val userId: String,
    @SerializedName("skills")
    val skills: List<String>? = null,
    @SerializedName("availability_status")
    val availabilityStatus: String,
    @SerializedName("availability_radius_km")
    val availabilityRadiusKm: Int = 10,
    @SerializedName("verification_level")
    val verificationLevel: String = "basic",
    @SerializedName("total_helps_provided")
    val totalHelpsProvided: Int = 0,
    @SerializedName("average_rating")
    val averageRating: Float = 0f,
    @SerializedName("total_ratings")
    val totalRatings: Int = 0,
    @SerializedName("created_at")
    val createdAt: String? = null
)

data class NearbySOSListResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("sos_alerts")
    val sosAlerts: List<NearbySOSData>
)

data class NearbySOSData(
    @SerializedName("id")
    val id: String,
    @SerializedName("sos_type")
    val sosType: String,
    @SerializedName("latitude")
    val latitude: Double,
    @SerializedName("longitude")
    val longitude: Double,
    @SerializedName("address")
    val address: String? = null,
    @SerializedName("user_name")
    val userName: String,
    @SerializedName("user_photo")
    val userPhoto: String? = null,
    @SerializedName("distance_km")
    val distanceKm: Double,
    @SerializedName("status")
    val status: String,
    @SerializedName("created_at")
    val createdAt: String
)

data class AcceptSOSResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("sos")
    val sos: SOSData,
    @SerializedName("victim_phone")
    val victimPhone: String
)

data class HelperStatsResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("stats")
    val stats: HelperStats
)

data class HelperStats(
    @SerializedName("total_helps")
    val totalHelps: Int = 0,
    @SerializedName("this_month_helps")
    val thisMonthHelps: Int = 0,
    @SerializedName("average_rating")
    val averageRating: Float = 0f,
    @SerializedName("total_ratings")
    val totalRatings: Int = 0,
    @SerializedName("average_response_time_minutes")
    val averageResponseTimeMinutes: Int? = null,
    @SerializedName("verification_level")
    val verificationLevel: String = "basic"
)

data class HelperHistoryResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("history")
    val history: List<HelperHistoryItem>,
    @SerializedName("total")
    val total: Int,
    @SerializedName("page")
    val page: Int
)

data class HelperHistoryItem(
    @SerializedName("sos_id")
    val sosId: String,
    @SerializedName("sos_type")
    val sosType: String,
    @SerializedName("victim_name")
    val victimName: String,
    @SerializedName("status")
    val status: String,
    @SerializedName("rating")
    val rating: Int? = null,
    @SerializedName("review")
    val review: String? = null,
    @SerializedName("responded_at")
    val respondedAt: String,
    @SerializedName("completed_at")
    val completedAt: String? = null
)