package com.startupstudios.safetynet.data.remote.dto.request

import com.google.gson.annotations.SerializedName

data class AddContactRequest(
    @SerializedName("name")
    val name: String,
    @SerializedName("phone")
    val phone: String,
    @SerializedName("country_code")
    val countryCode: String = "+91",
    @SerializedName("relationship")
    val relationship: String
)

data class UpdateContactRequest(
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("phone")
    val phone: String? = null,
    @SerializedName("relationship")
    val relationship: String? = null,
    @SerializedName("priority")
    val priority: Int? = null
)

data class ReorderContactsRequest(
    @SerializedName("contact_ids")
    val contactIds: List<String>
)