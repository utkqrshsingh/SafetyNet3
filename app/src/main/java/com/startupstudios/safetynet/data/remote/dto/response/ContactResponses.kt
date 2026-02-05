package com.startupstudios.safetynet.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class ContactsListResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("contacts")
    val contacts: List<ContactData>
)

data class ContactResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("contact")
    val contact: ContactData
)

data class ContactData(
    @SerializedName("id")
    val id: String,
    @SerializedName("name")
    val name: String,
    @SerializedName("phone")
    val phone: String,
    @SerializedName("country_code")
    val countryCode: String = "+91",
    @SerializedName("relationship")
    val relationship: String,
    @SerializedName("priority")
    val priority: Int = 1,
    @SerializedName("created_at")
    val createdAt: String? = null
)