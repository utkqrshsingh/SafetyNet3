package com.startupstudios.safetynet.data.remote.api

import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import retrofit2.Response
import retrofit2.http.*

interface HelperApi {

    @POST("helper/register")
    suspend fun registerAsHelper(@Body request: RegisterHelperRequest): Response<HelperProfileResponse>

    @GET("helper/profile")
    suspend fun getHelperProfile(): Response<HelperProfileResponse>

    @PUT("helper/profile")
    suspend fun updateHelperProfile(@Body request: UpdateHelperProfileRequest): Response<HelperProfileResponse>

    @PUT("helper/availability")
    suspend fun updateAvailability(@Body request: AvailabilityRequest): Response<ApiResponse>

    @PUT("helper/location")
    suspend fun updateLocation(@Body request: LocationUpdateRequest): Response<ApiResponse>

    @GET("helper/nearby-sos")
    suspend fun getNearbySOSAlerts(
        @Query("lat") latitude: Double,
        @Query("lng") longitude: Double,
        @Query("radius") radiusKm: Int = 10
    ): Response<NearbySOSListResponse>

    @POST("helper/sos/{sosId}/accept")
    suspend fun acceptSOS(
        @Path("sosId") sosId: String,
        @Body request: LocationUpdateRequest
    ): Response<AcceptSOSResponse>

    @POST("helper/sos/{sosId}/decline")
    suspend fun declineSOS(
        @Path("sosId") sosId: String,
        @Body request: DeclineSOSRequest? = null
    ): Response<ApiResponse>

    @PUT("helper/sos/{sosId}/arrived")
    suspend fun markArrived(@Path("sosId") sosId: String): Response<ApiResponse>

    @PUT("helper/sos/{sosId}/completed")
    suspend fun markCompleted(
        @Path("sosId") sosId: String,
        @Body request: CompleteSOSRequest? = null
    ): Response<ApiResponse>

    @GET("helper/stats")
    suspend fun getHelperStats(): Response<HelperStatsResponse>

    @GET("helper/history")
    suspend fun getHelperHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): Response<HelperHistoryResponse>
}