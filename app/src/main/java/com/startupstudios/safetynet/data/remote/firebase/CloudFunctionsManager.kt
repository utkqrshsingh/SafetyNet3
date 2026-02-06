package com.startupstudios.safetynet.data.remote.firebase

import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import com.startupstudios.safetynet.domain.model.EmergencyType
import com.startupstudios.safetynet.utils.FirebaseConstants
import com.startupstudios.safetynet.utils.Resource
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudFunctionsManager @Inject constructor() {

    private val functions: FirebaseFunctions = Firebase.functions
    private val TAG = "CloudFunctionsManager"

    /**
     * Triggers SOS and notifies nearby helpers via Cloud Function
     */
    suspend fun triggerSOSAndNotifyHelpers(
        sosId: String,
        userId: String,
        userName: String,
        userPhone: String,
        latitude: Double,
        longitude: Double,
        address: String?,
        emergencyType: EmergencyType,
        message: String?,
        radiusKm: Double = 10.0
    ): Resource<NotifyHelpersResult> {
        return try {
            val data = hashMapOf(
                "sosId" to sosId,
                "userId" to userId,
                "userName" to userName,
                "userPhone" to userPhone,
                "latitude" to latitude,
                "longitude" to longitude,
                "address" to address,
                "emergencyType" to emergencyType.name,
                "message" to message,
                "radiusKm" to radiusKm
            )

            val result = functions
                .getHttpsCallable(FirebaseConstants.FUNCTION_NOTIFY_HELPERS)
                .call(data)
                .await()

            @Suppress("UNCHECKED_CAST")
            val resultData = result.data as? Map<String, Any>

            Resource.Success(
                NotifyHelpersResult(
                    success = resultData?.get("success") as? Boolean ?: false,
                    helpersNotified = (resultData?.get("helpersNotified") as? Long)?.toInt() ?: 0,
                    message = resultData?.get("message") as? String ?: ""
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error calling notifyNearbyHelpers function", e)
            Resource.Error(e.message ?: "Failed to notify helpers")
        }
    }

    /**
     * Sends SOS SMS to emergency contacts via Cloud Function
     */
    suspend fun sendSOSSMSToContacts(
        userName: String,
        userPhone: String,
        latitude: Double,
        longitude: Double,
        address: String?,
        emergencyType: EmergencyType,
        contactPhones: List<String>
    ): Resource<Boolean> {
        return try {
            val data = hashMapOf(
                "userName" to userName,
                "userPhone" to userPhone,
                "latitude" to latitude,
                "longitude" to longitude,
                "address" to address,
                "emergencyType" to emergencyType.name,
                "contactPhones" to contactPhones
            )

            val result = functions
                .getHttpsCallable(FirebaseConstants.FUNCTION_SEND_SOS_SMS)
                .call(data)
                .await()

            @Suppress("UNCHECKED_CAST")
            val resultData = result.data as? Map<String, Any>
            val success = resultData?.get("success") as? Boolean ?: false

            if (success) {
                Resource.Success(true)
            } else {
                Resource.Error(resultData?.get("message") as? String ?: "Failed to send SMS")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error calling sendSOSSMS function", e)
            Resource.Error(e.message ?: "Failed to send SMS to contacts")
        }
    }

    data class NotifyHelpersResult(
        val success: Boolean,
        val helpersNotified: Int,
        val message: String
    )
}