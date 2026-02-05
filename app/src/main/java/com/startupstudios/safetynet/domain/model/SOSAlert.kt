package com.startupstudios.safetynet.domain.model

import java.util.Date

data class SOSAlert(
    val id: String,
    val userId: String,
    val userName: String,
    val userPhone: String,
    val userPhoto: String? = null,
    val sosType: SOSType,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val description: String? = null,
    val status: SOSStatus,
    val createdAt: Date,
    val resolvedAt: Date? = null,
    val helpers: List<Helper> = emptyList()
)

enum class SOSType(val value: String, val displayName: String, val emoji: String) {
    MEDICAL("medical", "Medical Emergency", "🏥"),
    ACCIDENT("accident", "Accident", "🚗"),
    HARASSMENT("harassment", "Harassment", "🚨"),
    FIRE("fire", "Fire", "🔥"),
    THEFT("theft", "Theft", "🦹"),
    VIOLENCE("violence", "Violence", "⚠️"),
    NATURAL_DISASTER("natural_disaster", "Natural Disaster", "🌊"),
    OTHER("other", "Other Emergency", "❗");

    companion object {
        fun fromValue(value: String): SOSType {
            return values().find { it.value == value } ?: OTHER
        }
    }
}

enum class SOSStatus(val value: String, val displayName: String) {
    ACTIVE("active", "Active"),
    HELP_COMING("help_coming", "Help is Coming"),
    RESOLVED("resolved", "Resolved"),
    CANCELLED("cancelled", "Cancelled"),
    FALSE_ALARM("false_alarm", "False Alarm");

    companion object {
        fun fromValue(value: String): SOSStatus {
            return values().find { it.value == value } ?: ACTIVE
        }
    }
}