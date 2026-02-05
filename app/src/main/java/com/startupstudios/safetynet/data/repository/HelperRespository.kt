package com.startupstudios.safetynet.data.repository

import android.util.Log
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.api.HelperApi
import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import com.startupstudios.safetynet.data.remote.websocket.LocationUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.SOSAlertEvent
import com.startupstudios.safetynet.data.remote.websocket.SOSStatusEvent
import com.startupstudios.safetynet.data.remote.websocket.SocketManager
import com.startupstudios.safetynet.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HelperRepository @Inject constructor(
    private val helperApi: HelperApi,
    private val preferenceManager: PreferenceManager,
    private val socketManager: SocketManager
) {
    companion object {
        private const val TAG = "HelperRepository"
    }

    // Real-time SOS alerts for helpers
    val sosAlerts: SharedFlow<SOSAlertEvent> = socketManager.sosAlerts
    val victimLocationUpdates: SharedFlow<LocationUpdateEvent> = socketManager.victimLocationUpdates
    val sosStatusUpdates: SharedFlow<SOSStatusEvent> = socketManager.sosStatusUpdates

    // Helper status
    val isHelper: Flow<Boolean> = preferenceManager.isHelper
    val isHelperActive: Flow<Boolean> = preferenceManager.isHelperActive

    // ==================== Register as Helper ====================

    fun registerAsHelper(
        skills: List<String>? = null,
        radiusKm: Int = 10
    ): Flow<Resource<HelperProfileData>> = flow {
        emit(Resource.Loading())
        try {
            val request = RegisterHelperRequest(
                skills = skills,
                availabilityRadiusKm = radiusKm
            )
            val response = helperApi.registerAsHelper(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    preferenceManager.setHelperStatus(true)
                    preferenceManager.setHelperRadius(radiusKm)
                    emit(Resource.Success(data.helper))
                    Log.d(TAG, "Registered as helper successfully")
                } else {
                    emit(Resource.Error("Failed to register as helper"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Registration failed"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Register helper error", e)
        }
    }

    // ==================== Get Helper Profile ====================

    fun getHelperProfile(): Flow<Resource<HelperProfileData>> = flow {
        emit(Resource.Loading())
        try {
            val response = helperApi.getHelperProfile()

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data.helper))
                } else {
                    emit(Resource.Error("Failed to get helper profile"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get profile"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Update Availability ====================

    fun updateAvailability(
        isAvailable: Boolean,
        latitude: Double? = null,
        longitude: Double? = null
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = AvailabilityRequest(
                isAvailable = isAvailable,
                latitude = latitude,
                longitude = longitude
            )
            val response = helperApi.updateAvailability(request)

            if (response.isSuccessful) {
                preferenceManager.setHelperActive(isAvailable)
                emit(Resource.Success(Unit))
                Log.d(TAG, "Availability updated: $isAvailable")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to update availability"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Update availability error", e)
        }
    }

    // ==================== Update Location ====================

    suspend fun updateHelperLocation(
        latitude: Double,
        longitude: Double,
        sosId: String? = null
    ): Boolean {
        return try {
            val request = LocationUpdateRequest(latitude = latitude, longitude = longitude)
            val response = helperApi.updateLocation(request)

            // Also update via WebSocket
            socketManager.updateHelperLocation(latitude, longitude, sosId)

            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "Update location error", e)
            // Still try WebSocket
            socketManager.updateHelperLocation(latitude, longitude, sosId)
            false
        }
    }

    // ==================== Get Nearby SOS ====================

    fun getNearbySOSAlerts(
        latitude: Double,
        longitude: Double,
        radiusKm: Int = 10
    ): Flow<Resource<List<NearbySOSData>>> = flow {
        emit(Resource.Loading())
        try {
            val response = helperApi.getNearbySOSAlerts(latitude, longitude, radiusKm)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data.sosAlerts))
                } else {
                    emit(Resource.Success(emptyList()))
                }
            } else {
                emit(Resource.Success(emptyList()))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Get nearby SOS error", e)
        }
    }

    // ==================== Accept SOS ====================

    fun acceptSOS(
        sosId: String,
        latitude: Double,
        longitude: Double
    ): Flow<Resource<AcceptSOSResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = LocationUpdateRequest(latitude = latitude, longitude = longitude)
            val response = helperApi.acceptSOS(sosId, request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Join SOS room for real-time updates
                    socketManager.joinSOSRoom(sosId)
                    socketManager.notifyHelperAccepted(sosId, latitude, longitude)

                    emit(Resource.Success(data))
                    Log.d(TAG, "SOS accepted: $sosId")
                } else {
                    emit(Resource.Error(data.message ?: "Failed to accept SOS"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to accept SOS"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Accept SOS error", e)
        }
    }

    // ==================== Decline SOS ====================

    fun declineSOS(sosId: String, reason: String? = null): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = reason?.let { DeclineSOSRequest(reason = it) }
            val response = helperApi.declineSOS(sosId, request)

            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
                Log.d(TAG, "SOS declined: $sosId")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to decline SOS"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Mark Arrived ====================

    fun markArrived(sosId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val response = helperApi.markArrived(sosId)

            if (response.isSuccessful) {
                socketManager.notifyHelperArrived(sosId)
                emit(Resource.Success(Unit))
                Log.d(TAG, "Marked arrived: $sosId")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to mark arrived"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Mark Completed ====================

    fun markCompleted(sosId: String, notes: String? = null): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = notes?.let { CompleteSOSRequest(notes = it) }
            val response = helperApi.markCompleted(sosId, request)

            if (response.isSuccessful) {
                socketManager.leaveSOSRoom(sosId)
                emit(Resource.Success(Unit))
                Log.d(TAG, "Marked completed: $sosId")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to mark completed"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Helper Stats ====================

    fun getHelperStats(): Flow<Resource<HelperStats>> = flow {
        emit(Resource.Loading())
        try {
            val response = helperApi.getHelperStats()

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data.stats))
                } else {
                    emit(Resource.Error("Failed to get stats"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get stats"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Helper History ====================

    fun getHelperHistory(page: Int = 1, limit: Int = 20): Flow<Resource<List<HelperHistoryItem>>> = flow {
        emit(Resource.Loading())
        try {
            val response = helperApi.getHelperHistory(page, limit)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data.history))
                } else {
                    emit(Resource.Error("Failed to get history"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get history"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== WebSocket Management ====================

    fun connectSocket() {
        socketManager.connect()
    }

    fun disconnectSocket() {
        socketManager.disconnect()
    }

    fun joinSOSRoom(sosId: String) {
        socketManager.joinSOSRoom(sosId)
    }

    fun leaveSOSRoom(sosId: String) {
        socketManager.leaveSOSRoom(sosId)
    }
}