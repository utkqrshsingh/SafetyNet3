package com.startupstudios.safetynet.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class SendOTPResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("message")
    val message: String,
    @SerializedName("is_new_user")
    val isNewUser: Boolean,
    @SerializedName("otp_expiry_seconds")
    val otpExpirySeconds: Int = 300
)

data class AuthResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("token")
    val token: String,
    @SerializedName("refresh_token")
    val refreshToken: String? = null,
    @SerializedName("user")
    val user: UserData
)

data class UserData(
    @SerializedName("id")
    val id: String,
    @SerializedName("name")
    val name: String,
    @SerializedName("phone")
    val phone: String,
    @SerializedName("email")
    val email: String? = null,
    @SerializedName("profile_photo_url")
    val profilePhotoUrl: String? = null,
    @SerializedName("is_aadhaar_verified")
    val isAadhaarVerified: Boolean = false,
    @SerializedName("is_helper")
    val isHelper: Boolean = false,
    @SerializedName("is_helper_active")
    val isHelperActive: Boolean = false,
    @SerializedName("trust_score")
    val trustScore: Float = 0f,
    @SerializedName("total_helps_provided")
    val totalHelpsProvided: Int = 0,
    @SerializedName("created_at")
    val createdAt: String? = null
)

data class ProfileResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("user")
    val user: UserData
)

data class AadhaarInitResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("transaction_id")
    val transactionId: String,
    @SerializedName("message")
    val message: String,
    @SerializedName("otp_expiry_seconds")
    val otpExpirySeconds: Int = 300
)

data class AadhaarVerifyResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("verified")
    val verified: Boolean,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("message")
    val message: String
)