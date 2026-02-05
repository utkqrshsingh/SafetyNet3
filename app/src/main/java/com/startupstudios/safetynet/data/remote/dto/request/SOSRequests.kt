package com.startupstudios.safetynet.data.remote.dto.request

import com.google.gson.annotations.SerializedName

data class TriggerSOSRequest(
    @SerializedName("latitude")
    val latitude: Double,
    @SerializedName("longitude")
    val longitude: Double,
    @SerializedName("sos_type")
    val sosType: String,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("address")
    val address: String? = null,
    @SerializedName("audio_url")
    val audioUrl: String? = null
)

data class LocationUpdateRequest(
    @SerializedName("latitude")
    val latitude: Double,
    @SerializedName("longitude")
    val longitude: Double,
    @SerializedName("accuracy")
    val accuracy: Float? = null,
    @SerializedName("speed")
    val speed: Float? = null,
    @SerializedName("bearing")
    val bearing: Float? = null
)

data class CancelSOSRequest(
    @SerializedName("reason")
    val reason: String? = null
)

data class ResolveSOSRequest(
    @SerializedName("resolution_notes")
    val resolutionNotes: String? = null
)

data class RateHelperRequest(
    @SerializedName("helper_id")
    val helperId: String,
    @SerializedName("rating")
    val rating: Int,
    @SerializedName("review")
    val review: String? = null
)