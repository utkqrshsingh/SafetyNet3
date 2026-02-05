package com.startupstudios.safetynet.domain.model

data class User(
    val id: String,
    val name: String,
    val phone: String,
    val email: String? = null,
    val profilePhotoUrl: String? = null,
    val isAadhaarVerified: Boolean = false,
    val isHelper: Boolean = false,
    val isHelperActive: Boolean = false,
    val trustScore: Float = 0f,
    val totalHelpsProvided: Int = 0
)