package com.startupstudios.safetynet.domain.model

data class EmergencyContact(
    val id: String,
    val name: String,
    val phone: String,
    val countryCode: String = "+91",
    val relationship: String,
    val priority: Int = 1
) {
    val fullPhoneNumber: String
        get() = "$countryCode$phone"

    val formattedPhone: String
        get() = "$countryCode ${phone.take(5)} ${phone.takeLast(5)}"
}

enum class Relationship(val value: String, val displayName: String) {
    PARENT("parent", "Parent"),
    SPOUSE("spouse", "Spouse"),
    SIBLING("sibling", "Sibling"),
    CHILD("child", "Child"),
    FRIEND("friend", "Friend"),
    RELATIVE("relative", "Relative"),
    COLLEAGUE("colleague", "Colleague"),
    NEIGHBOR("neighbor", "Neighbor"),
    OTHER("other", "Other");

    companion object {
        fun fromValue(value: String): Relationship {
            return values().find { it.value.equals(value, ignoreCase = true) } ?: OTHER
        }

        fun getAllOptions(): List<Relationship> = values().toList()
    }
}