package com.startupstudios.safetynet.domain.model

data class Helper(
    val id: String,
    val name: String,
    val phone: String,
    val profilePhotoUrl: String? = null,
    val trustScore: Float = 0f,
    val distanceKm: Double,
    val etaMinutes: Int? = null,
    val status: HelperResponseStatus,
    val latitude: Double? = null,
    val longitude: Double? = null
)

enum class HelperResponseStatus(val value: String, val displayName: String) {
    NOTIFIED("notified", "Notified"),
    ACCEPTED("accepted", "On the Way"),
    DECLINED("declined", "Declined"),
    ARRIVED("arrived", "Arrived"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromValue(value: String): HelperResponseStatus {
            return values().find { it.value == value } ?: NOTIFIED
        }
    }
}