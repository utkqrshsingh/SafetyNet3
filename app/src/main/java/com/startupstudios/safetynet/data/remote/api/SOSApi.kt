package com.startupstudios.safetynet.data.remote.api

import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import retrofit2.Response
import retrofit2.http.*

interface SOSApi {

    @POST("sos/trigger")
    suspend fun triggerSOS(@Body request: TriggerSOSRequest): Response<SOSResponse>

    @GET("sos/{sosId}")
    suspend fun getSOSDetails(@Path("sosId") sosId: String): Response<SOSDetailsResponse>

    @PUT("sos/{sosId}/location")
    suspend fun updateSOSLocation(
        @Path("sosId") sosId: String,
        @Body request: LocationUpdateRequest
    ): Response<ApiResponse>

    @PUT("sos/{sosId}/cancel")
    suspend fun cancelSOS(
        @Path("sosId") sosId: String,
        @Body request: CancelSOSRequest? = null
    ): Response<ApiResponse>

    @PUT("sos/{sosId}/resolve")
    suspend fun resolveSOS(
        @Path("sosId") sosId: String,
        @Body request: ResolveSOSRequest? = null
    ): Response<ApiResponse>

    @GET("sos/{sosId}/helpers")
    suspend fun getSOSHelpers(@Path("sosId") sosId: String): Response<HelpersListResponse>

    @POST("sos/{sosId}/rate")
    suspend fun rateHelper(
        @Path("sosId") sosId: String,
        @Body request: RateHelperRequest
    ): Response<ApiResponse>

    @GET("sos/history")
    suspend fun getSOSHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): Response<SOSHistoryResponse>

    @GET("sos/active")
    suspend fun getActiveSOSAlerts(): Response<ActiveSOSResponse>
}