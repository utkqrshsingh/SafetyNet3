package com.startupstudios.safetynet.data.remote.dto.request

import com.google.gson.annotations.SerializedName

data class SendOTPRequest(
    @SerializedName("phone")
    val phone: String,
    @SerializedName("country_code")
    val countryCode: String = "+91"
)

data class VerifyOTPRequest(
    @SerializedName("phone")
    val phone: String,
    @SerializedName("otp")
    val otp: String,
    @SerializedName("country_code")
    val countryCode: String = "+91",
    @SerializedName("fcm_token")
    val fcmToken: String? = null,
    @SerializedName("device_info")
    val deviceInfo: DeviceInfo? = null
)

data class DeviceInfo(
    @SerializedName("device_id")
    val deviceId: String,
    @SerializedName("device_name")
    val deviceName: String,
    @SerializedName("os_version")
    val osVersion: String,
    @SerializedName("app_version")
    val appVersion: String
)

data class RegisterRequest(
    @SerializedName("phone")
    val phone: String,
    @SerializedName("name")
    val name: String,
    @SerializedName("email")
    val email: String? = null,
    @SerializedName("country_code")
    val countryCode: String = "+91",
    @SerializedName("fcm_token")
    val fcmToken: String? = null
)

data class AadhaarInitRequest(
    @SerializedName("aadhaar_number")
    val aadhaarNumber: String
)

data class AadhaarVerifyRequest(
    @SerializedName("transaction_id")
    val transactionId: String,
    @SerializedName("otp")
    val otp: String
)

data class UpdateProfileRequest(
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("email")
    val email: String? = null,
    @SerializedName("profile_photo")
    val profilePhoto: String? = null
)

data class FcmTokenRequest(
    @SerializedName("fcm_token")
    val fcmToken: String
)

data class RefreshTokenRequest(
    @SerializedName("refresh_token")
    val refreshToken: String
)