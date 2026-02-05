package com.startupstudios.safetynet.data.remote.dto.request

import com.google.gson.annotations.SerializedName

data class RegisterHelperRequest(
    @SerializedName("skills")
    val skills: List<String>? = null,
    @SerializedName("availability_radius_km")
    val availabilityRadiusKm: Int = 10
)

data class UpdateHelperProfileRequest(
    @SerializedName("skills")
    val skills: List<String>? = null,
    @SerializedName("availability_radius_km")
    val availabilityRadiusKm: Int? = null
)

data class AvailabilityRequest(
    @SerializedName("is_available")
    val isAvailable: Boolean,
    @SerializedName("latitude")
    val latitude: Double? = null,
    @SerializedName("longitude")
    val longitude: Double? = null
)

data class DeclineSOSRequest(
    @SerializedName("reason")
    val reason: String? = null
)

data class CompleteSOSRequest(
    @SerializedName("notes")
    val notes: String? = null
)