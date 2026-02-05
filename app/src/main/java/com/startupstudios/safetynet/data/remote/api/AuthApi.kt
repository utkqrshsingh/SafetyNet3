package com.startupstudios.safetynet.data.remote.api

import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import retrofit2.Response
import retrofit2.http.*

interface AuthApi {

    @POST("auth/send-otp")
    suspend fun sendOTP(@Body request: SendOTPRequest): Response<SendOTPResponse>

    @POST("auth/verify-otp")
    suspend fun verifyOTP(@Body request: VerifyOTPRequest): Response<AuthResponse>

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("auth/aadhaar/initiate")
    suspend fun initiateAadhaarVerification(
        @Body request: AadhaarInitRequest
    ): Response<AadhaarInitResponse>

    @POST("auth/aadhaar/verify")
    suspend fun verifyAadhaarOTP(
        @Body request: AadhaarVerifyRequest
    ): Response<AadhaarVerifyResponse>

    @GET("auth/profile")
    suspend fun getProfile(): Response<ProfileResponse>

    @PUT("auth/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): Response<ProfileResponse>

    @POST("auth/fcm-token")
    suspend fun updateFcmToken(@Body request: FcmTokenRequest): Response<ApiResponse>

    @POST("auth/refresh-token")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<ApiResponse>

    @DELETE("auth/account")
    suspend fun deleteAccount(): Response<ApiResponse>
}