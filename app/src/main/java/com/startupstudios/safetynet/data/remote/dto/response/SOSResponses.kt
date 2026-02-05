package com.startupstudios.safetynet.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class SOSResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("sos_id")
    val sosId: String,
    @SerializedName("contacts_notified")
    val contactsNotified: Int = 0,
    @SerializedName("helpers_notified")
    val helpersNotified: Int = 0
)

data class SOSDetailsResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("sos")
    val sos: SOSData
)

data class SOSData(
    @SerializedName("id")
    val id: String,
    @SerializedName("user_id")
    val userId: String,
    @SerializedName("user_name")
    val userName: String,
    @SerializedName("user_phone")
    val userPhone: String,
    @SerializedName("user_photo")
    val userPhoto: String? = null,
    @SerializedName("sos_type")
    val sosType: String,
    @SerializedName("latitude")
    val latitude: Double,
    @SerializedName("longitude")
    val longitude: Double,
    @SerializedName("address")
    val address: String? = null,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("status")
    val status: String,
    @SerializedName("created_at")
    val createdAt: String,
    @SerializedName("resolved_at")
    val resolvedAt: String? = null,
    @SerializedName("helpers")
    val helpers: List<HelperData>? = null
)

data class HelperData(
    @SerializedName("id")
    val id: String,
    @SerializedName("name")
    val name: String,
    @SerializedName("phone")
    val phone: String,
    @SerializedName("profile_photo_url")
    val profilePhotoUrl: String? = null,
    @SerializedName("trust_score")
    val trustScore: Float = 0f,
    @SerializedName("distance_km")
    val distanceKm: Double,
    @SerializedName("eta_minutes")
    val etaMinutes: Int? = null,
    @SerializedName("status")
    val status: String,
    @SerializedName("latitude")
    val latitude: Double? = null,
    @SerializedName("longitude")
    val longitude: Double? = null
)

data class HelpersListResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("helpers")
    val helpers: List<HelperData>
)

data class SOSHistoryResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("history")
    val history: List<SOSHistoryItem>,
    @SerializedName("total")
    val total: Int,
    @SerializedName("page")
    val page: Int,
    @SerializedName("limit")
    val limit: Int
)

data class SOSHistoryItem(
    @SerializedName("id")
    val id: String,
    @SerializedName("sos_type")
    val sosType: String,
    @SerializedName("status")
    val status: String,
    @SerializedName("latitude")
    val latitude: Double,
    @SerializedName("longitude")
    val longitude: Double,
    @SerializedName("address")
    val address: String? = null,
    @SerializedName("helpers_count")
    val helpersCount: Int = 0,
    @SerializedName("created_at")
    val createdAt: String,
    @SerializedName("resolved_at")
    val resolvedAt: String? = null
)

data class ActiveSOSResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("active_sos")
    val activeSOS: SOSData? = null
)